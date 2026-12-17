package com.smartsip.dailygk.data.local.seed

import android.content.Context
import android.util.Log
import com.smartsip.dailygk.data.local.AppDatabase
import com.smartsip.dailygk.data.local.entity.ContentVersionEntity
import kotlinx.serialization.json.Json
import java.io.IOException

/**
 * Populates Room from the bundled JSON content packs under assets/content the first time the app runs
 * (or after a version bump), and exposes [importPack] so Settings > Data management >
 * "Import content pack" can add validated JSON packs at runtime without wiping existing
 * user progress — this is the "Content Expansion" feature from spec section 14.
 *
 * Why seed-on-first-run instead of Room's `createFromAsset(dbFile)`: that API ties the
 * prepackaged .db file to Room's internal schema identity hash, which is brittle across
 * Room/Kotlin/AGP version bumps and awkward to produce without a device/emulator to export
 * from. Seeding plain JSON into Room on first launch is the officially-suggested fallback,
 * keeps the content human-reviewable/diffable in git, and is exactly what [importPack]
 * already needs to do at runtime anyway — one code path instead of two.
 */
class DatabaseSeeder(private val context: Context, private val db: AppDatabase) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    companion object {
        private const val TAG = "DatabaseSeeder"
        private const val BASE_PACK_KEY = "base_content"
        const val BASE_PACK_VERSION = 3
        private const val RETIRED_FILE = "retired.json"
    }

    suspend fun seedIfNeeded() {
        val current = db.contentVersionDao().get(BASE_PACK_KEY)
        if (current != null && current.version >= BASE_PACK_VERSION) {
            return
        }
        Log.i(TAG, "Seeding base content pack v$BASE_PACK_VERSION")
        // Bundled mock tests are regenerated per version; drop stale links so old and new questions never mix.
        // User progress (attempts, bookmarks, XP, streaks) lives in separate tables and is untouched.
        db.mockTestDao().clearCrossRefs()
        importFromAssetsDir("content")
        db.contentVersionDao().upsert(
            ContentVersionEntity(BASE_PACK_KEY, BASE_PACK_VERSION, System.currentTimeMillis())
        )
    }

    /** Reads every *.json file in an assets subdirectory and imports them. Used for the base pack. */
    private suspend fun importFromAssetsDir(assetDir: String) {
        val files = try {
            context.assets.list(assetDir).orEmpty()
        } catch (e: IOException) {
            Log.e(TAG, "Could not list assets/$assetDir", e)
            emptyArray()
        }
        for (name in files) {
            val text = try {
                context.assets.open("$assetDir/$name").bufferedReader().use { it.readText() }
            } catch (e: IOException) {
                Log.e(TAG, "Could not read assets/$assetDir/$name", e)
                continue
            }
            if (name == RETIRED_FILE) deleteRetired(text) else importJsonFile(name, text)
        }
    }

    /**
     * Removes bundled items that a newer pack dropped as duplicates (written by
     * scripts/build_content.py). Only ever read from the bundled assets, never from a user import.
     */
    private suspend fun deleteRetired(text: String) {
        val root = json.parseToJsonElement(text) as? kotlinx.serialization.json.JsonObject ?: return
        fun ids(key: String) = (root[key] as? kotlinx.serialization.json.JsonArray).orEmpty()
            .mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
        ids("questionIds").chunked(500).forEach { db.questionDao().deleteByIds(it) }
        ids("factIds").chunked(500).forEach { db.factDao().deleteByIds(it) }
    }

    /** Imports a single content-pack JSON file by name convention. Returns counts for UI feedback. */
    suspend fun importJsonFile(fileName: String, text: String): Int = try {
        when {
            fileName.startsWith("categories") -> {
                val items = json.decodeFromString<List<CategoryJson>>(text)
                db.categoryDao().insertAll(items.map { it.toEntity() })
                items.size
            }
            fileName.startsWith("facts") -> {
                val items = json.decodeFromString<List<FactJson>>(text)
                db.factDao().insertAll(items.map { it.toEntity() })
                items.size
            }
            fileName.startsWith("questions") -> {
                val items = json.decodeFromString<List<QuestionJson>>(text)
                db.questionDao().insertAll(items.map { it.toEntity() })
                items.size
            }
            fileName.startsWith("historical_events") -> {
                val items = json.decodeFromString<List<HistoricalEventJson>>(text)
                db.historicalEventDao().insertAll(items.map { it.toEntity() })
                items.size
            }
            fileName.startsWith("word_of_day") -> {
                val items = json.decodeFromString<List<WordOfDayJson>>(text)
                db.wordOfDayDao().insertAll(items.map { it.toEntity() })
                items.size
            }
            fileName.startsWith("mock_tests") -> {
                val items = json.decodeFromString<List<MockTestJson>>(text)
                db.mockTestDao().insertDefinitions(items.map { it.toDefinitionEntity() })
                items.forEach { db.mockTestDao().insertCrossRefs(it.toCrossRefs()) }
                items.size
            }
            else -> {
                Log.w(TAG, "Unrecognized content pack file name: $fileName (expected it to start with categories/facts/questions/historical_events/word_of_day/mock_tests)")
                0
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to import content pack $fileName", e)
        throw ContentPackImportException(fileName, e)
    }

    /** Public entry point for Settings > Import content pack (user-picked file, validated first). */
    suspend fun importPack(fileName: String, text: String): Int {
        val resolved = resolvePackName(fileName, text)
        ContentPackValidator.validateOrThrow(resolved, text, json)
        return importJsonFile(resolved, text)
    }

    /** Lets users name pack files anything: if the name has no known prefix, infer the type from the first item's fields. */
    private fun resolvePackName(fileName: String, text: String): String {
        val known = listOf("categories", "facts", "questions", "historical_events", "word_of_day", "mock_tests")
        if (known.any { fileName.startsWith(it) }) return fileName
        val first = runCatching {
            (json.parseToJsonElement(text) as kotlinx.serialization.json.JsonArray).firstOrNull() as? kotlinx.serialization.json.JsonObject
        }.getOrNull() ?: return fileName
        val keys = first.keys
        return when {
            "questionEn" in keys -> "questions_import.json"
            "wordEn" in keys -> "word_of_day_import.json"
            "monthDay" in keys -> "historical_events_import.json"
            "textEn" in keys -> "facts_import.json"
            "iconName" in keys && "nameEn" in keys -> "categories_import.json"
            "titleEn" in keys && "length" in keys -> "mock_tests_import.json"
            else -> fileName
        }
    }
}

class ContentPackImportException(fileName: String, cause: Throwable) :
    Exception("Failed to import content pack '$fileName': ${cause.message}", cause)
