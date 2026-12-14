package com.smartsip.dailygk.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.data.local.entity.CategoryEntity
import com.smartsip.dailygk.data.local.entity.FactEntity
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.domain.gamification.GamificationEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime

data class HomeUiState(
    val isLoading: Boolean = true,
    val dailyFact: FactEntity? = null,
    val language: Language = Language.ENGLISH,
    val currentStreak: Int = 0,
    val totalXp: Int = 0,
    val levelProgress: GamificationEngine.LevelProgress = GamificationEngine.levelProgress(0),
    val popularCategories: List<CategoryEntity> = emptyList(),
    val hasReadTodayFact: Boolean = false,
    val isDailyFactBookmarked: Boolean = false,
    val greetingHour: Int = LocalTime.now().hour,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState

    init {
        viewModelScope.launch {
            val fact = container.contentRepository.getTodaysDailyFact()
            val categories = container.contentRepository.observeCategories().first().take(6)
            val hasRead = fact?.id?.let {
                container.progressRepository.hasAlreadyAwardedForContent(GamificationEngine.REASON_DAILY_FACT_READ, it)
            } ?: false

            combine(
                container.userPreferencesRepository.language,
                container.progressRepository.observeStreak(),
                container.progressRepository.observeTotalXp(),
                container.userDataRepository.observeBookmarks(
                    com.smartsip.dailygk.data.local.entity.BookmarkedContentType.FACT
                ),
            ) { lang, streak, xp, bookmarks ->
                HomeUiState(
                    isLoading = false,
                    dailyFact = fact,
                    language = lang,
                    currentStreak = streak?.currentStreak ?: 0,
                    totalXp = xp,
                    levelProgress = GamificationEngine.levelProgress(xp),
                    popularCategories = categories,
                    hasReadTodayFact = hasRead || _uiState.value.hasReadTodayFact,
                    isDailyFactBookmarked = fact != null && bookmarks.any { it.contentId == fact.id },
                    greetingHour = LocalTime.now().hour,
                )
            }.collect { state -> _uiState.value = state }
        }
    }

    /** Marks today's fact as read: awards XP once per day, updates the streak, checks achievements. */
    fun markDailyFactRead() {
        val factId = _uiState.value.dailyFact?.id ?: return
        if (_uiState.value.hasReadTodayFact) return
        viewModelScope.launch {
            val alreadyToday = container.progressRepository.hasAlreadyAwardedToday(GamificationEngine.REASON_DAILY_FACT_READ)
            if (!alreadyToday) {
                container.progressRepository.awardXp(GamificationEngine.XP_DAILY_FACT_READ, GamificationEngine.REASON_DAILY_FACT_READ, factId)
                container.progressRepository.markFactReadToday()
                container.progressRepository.recordLearningActivityToday()
            }
            _uiState.value = _uiState.value.copy(hasReadTodayFact = true)
            checkAchievements()
        }
    }

    fun toggleBookmarkFact(factId: String) {
        viewModelScope.launch {
            container.userDataRepository.toggleBookmark(
                com.smartsip.dailygk.data.local.entity.BookmarkedContentType.FACT, factId
            )
        }
    }

    private suspend fun checkAchievements() {
        val categories = container.contentRepository.observeCategories().first()
        val accuracy = container.quizRepository.categoryAccuracyRanking().associate { it.categoryId to it.accuracy }
        val stats = GamificationEngine.AchievementStats(
            totalXp = container.progressRepository.getTotalXp(),
            currentStreak = container.progressRepository.observeStreak().first()?.currentStreak ?: 0,
            totalQuestionsAnswered = container.quizRepository.totalAnswers(),
            categoriesAttempted = accuracy.keys,
            totalCategoryCount = categories.size,
            hasReadAnyFact = true,
            hasCompletedAnyQuiz = container.quizRepository.totalAnswers() > 0,
            appOpenedAtHourOfDay = LocalTime.now().hour,
            categoryAccuracy = accuracy,
            lastCompletedQuizWasPerfect = false,
            lastCompletedQuizWasRapidFirePerfect = false,
            alreadyUnlocked = container.progressRepository.getUnlockedAchievementIds(),
        )
        val newlyUnlocked = GamificationEngine.evaluateNewlyUnlocked(stats)
        newlyUnlocked.forEach { id ->
            container.progressRepository.unlockAchievement(id)
            container.progressRepository.awardXp(GamificationEngine.XP_ACHIEVEMENT_UNLOCK_BONUS, GamificationEngine.REASON_ACHIEVEMENT_UNLOCK, id)
        }
    }
}
