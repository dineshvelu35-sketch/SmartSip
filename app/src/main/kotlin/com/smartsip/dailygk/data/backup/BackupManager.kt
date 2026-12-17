package com.smartsip.dailygk.data.backup

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.smartsip.dailygk.data.datastore.UserPreferencesRepository
import com.smartsip.dailygk.data.local.AppDatabase
import com.smartsip.dailygk.data.model.DifficultyLevel
import org.json.JSONArray
import org.json.JSONObject

class InvalidBackupException(message: String) : Exception(message)

/**
 * Offline backup/restore of user progress (spec section 14). Only USER tables are ever read or
 * written - bundled content tables are never touched - and a restore is validated completely
 * (format marker, version, table whitelist, column whitelist) BEFORE the first row is deleted,
 * then applied in a single transaction so a malformed file cannot half-corrupt the database.
 */
class BackupManager(private val db: AppDatabase, private val prefs: UserPreferencesRepository) {

    companion object {
        const val FORMAT = "smartsip-backup"
        const val VERSION = 1

        /** Parents first (insert order); deleted in reverse order. */
        val USER_TABLES = listOf(
            "learning_streak", "xp_transactions", "daily_activity", "achievements_unlocked",
            "flashcard_progress", "knowledge_passport_stamps", "quiz_attempts", "quiz_attempt_answers",
            "bookmarks", "mistakes", "revision_schedule", "search_history", "notification_log",
        )
    }

    suspend fun export(): String {
        val sqlite = db.openHelper.readableDatabase
        val tables = JSONObject()
        for (t in USER_TABLES) {
            val rows = JSONArray()
            sqlite.query("SELECT * FROM $t").use { c ->
                while (c.moveToNext()) rows.put(rowToJson(c))
            }
            tables.put(t, rows)
        }
        val p = JSONObject()
        prefs.exportAll().forEach { (k, v) -> p.put(k, v) }
        return JSONObject()
            .put("format", FORMAT).put("version", VERSION)
            .put("createdAt", System.currentTimeMillis())
            .put("tables", tables).put("preferences", p)
            .toString()
    }

    /** Throws [InvalidBackupException] without modifying anything if the file is not a valid backup. */
    suspend fun restore(text: String) {
        val root = try { JSONObject(text) } catch (e: Exception) { throw InvalidBackupException("Not JSON") }
        if (root.optString("format") != FORMAT) throw InvalidBackupException("Wrong format marker")
        if (root.optInt("version", -1) !in 1..VERSION) throw InvalidBackupException("Unsupported version")
        val tables = root.optJSONObject("tables") ?: throw InvalidBackupException("No tables")

        val sqlite = db.openHelper.writableDatabase
        // ---- validate everything first ----
        val parsed = LinkedHashMap<String, List<ContentValues>>()
        for (t in USER_TABLES) {
            val arr = tables.optJSONArray(t) ?: continue
            val allowedCols = columnsOf(sqlite, t)
            val rows = ArrayList<ContentValues>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: throw InvalidBackupException("Bad row in $t")
                val cv = ContentValues()
                for (key in o.keys()) {
                    if (key !in allowedCols) throw InvalidBackupException("Unknown column $key in $t")
                    when (val v = o.get(key)) {
                        JSONObject.NULL -> cv.putNull(key)
                        is Int -> cv.put(key, v.toLong())
                        is Long -> cv.put(key, v)
                        is Double -> cv.put(key, v)
                        is Boolean -> cv.put(key, if (v) 1L else 0L)
                        is String -> cv.put(key, v)
                        else -> throw InvalidBackupException("Bad value in $t.$key")
                    }
                }
                rows.add(cv)
            }
            parsed[t] = rows
        }
        // ---- apply atomically ----
        db.runInTransaction {
            deleteAllUserRows(sqlite)
            for ((t, rows) in parsed) for (cv in rows) {
                sqlite.insert(t, SQLiteDatabase.CONFLICT_REPLACE, cv)
            }
        }
        val p = root.optJSONObject("preferences")
        if (p != null) prefs.restoreAll(p.keys().asSequence().associateWith { p.optString(it) })
    }

    /** Permanently deletes all learning progress (Settings > Reset learning progress). */
    suspend fun resetProgress() {
        db.runInTransaction { deleteAllUserRows(db.openHelper.writableDatabase) }
        // The per-difficulty "already seen" question pools (spec section 5) are learning
        // progress too, even though they live in DataStore rather than Room -- without this a
        // "reset" would still silently skip questions the user had already seen.
        for (d in DifficultyLevel.entries) prefs.clearSeenQuestions(d.name)
    }

    private fun deleteAllUserRows(sqlite: androidx.sqlite.db.SupportSQLiteDatabase) {
        for (t in USER_TABLES.reversed()) sqlite.execSQL("DELETE FROM $t")
    }

    private fun columnsOf(sqlite: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Set<String> {
        val cols = HashSet<String>()
        sqlite.query("PRAGMA table_info($table)").use { c ->
            val idx = c.getColumnIndexOrThrow("name")
            while (c.moveToNext()) cols.add(c.getString(idx))
        }
        return cols
    }

    private fun rowToJson(c: Cursor): JSONObject {
        val o = JSONObject()
        for (i in 0 until c.columnCount) {
            val name = c.getColumnName(i)
            when (c.getType(i)) {
                Cursor.FIELD_TYPE_NULL -> o.put(name, JSONObject.NULL)
                Cursor.FIELD_TYPE_INTEGER -> o.put(name, c.getLong(i))
                Cursor.FIELD_TYPE_FLOAT -> o.put(name, c.getDouble(i))
                else -> o.put(name, c.getString(i))
            }
        }
        return o
    }
}
