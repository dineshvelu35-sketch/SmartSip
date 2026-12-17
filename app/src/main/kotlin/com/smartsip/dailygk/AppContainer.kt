package com.smartsip.dailygk

import android.content.Context
import com.smartsip.dailygk.data.datastore.UserPreferencesRepository
import com.smartsip.dailygk.data.local.AppDatabase
import com.smartsip.dailygk.data.local.seed.DatabaseSeeder
import com.smartsip.dailygk.data.repository.ContentRepository
import com.smartsip.dailygk.data.repository.ProgressRepository
import com.smartsip.dailygk.data.repository.QuizRepository
import com.smartsip.dailygk.data.repository.UserDataRepository
import com.smartsip.dailygk.domain.tts.TtsHelper

/**
 * Hand-rolled dependency container (no Hilt/Dagger/Koin dependency was introduced, keeping the
 * dependency surface — and therefore the offline/no-network guarantee's audit surface — minimal).
 * Everything is a cheap lazy singleton scoped to the process lifetime via [SmartSipApplication].
 */
class AppContainer(context: Context) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(context) }
    val databaseSeeder: DatabaseSeeder by lazy { DatabaseSeeder(context, database) }

    val userPreferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(context) }
    val contentRepository: ContentRepository by lazy { ContentRepository(database) }
    val progressRepository: ProgressRepository by lazy { ProgressRepository(database) }
    val quizRepository: QuizRepository by lazy { QuizRepository(database) }
    val userDataRepository: UserDataRepository by lazy { UserDataRepository(database) }
    val questionPicker: com.smartsip.dailygk.data.repository.QuestionPicker by lazy {
        com.smartsip.dailygk.data.repository.QuestionPicker(userPreferencesRepository)
    }

    val backupManager: com.smartsip.dailygk.data.backup.BackupManager by lazy {
        com.smartsip.dailygk.data.backup.BackupManager(database, userPreferencesRepository)
    }

    val ttsHelper: TtsHelper by lazy { TtsHelper(context) }
}
