package com.smartsip.dailygk.ui.screens.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.data.local.entity.BookmarkedContentType
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.domain.gamification.GamificationEngine
import com.smartsip.dailygk.domain.quiz.QuizEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class QuizPlayUiState(
    val isLoading: Boolean = true,
    val mode: String = "",
    val totalQuestions: Int = 0,
    val currentIndex: Int = 0,
    val rendered: QuizEngine.RenderedQuestion? = null,
    val selectedOptionIndex: Int? = null,
    val isAnswered: Boolean = false,
    val correctCount: Int = 0,
    val score: Int = 0,
    val livesRemaining: Int = 3,
    val isSurvivalOver: Boolean = false,
    val isFinished: Boolean = false,
    val attemptId: Long = 0,
    val currentPlayer: Int = 1,
    val player1Score: Int = 0,
    val isTwoPlayer: Boolean = false,
    val noQuestionsAvailable: Boolean = false,
)

class QuizPlayViewModel(
    private val container: AppContainer,
    private val mode: String,
    private val categoryId: String?,
    private val difficulty: String?,
    private val mockTestId: String?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizPlayUiState(mode = mode))
    val uiState: StateFlow<QuizPlayUiState> = _uiState

    private var questions: List<QuestionEntity> = emptyList()
    private var language: Language = Language.ENGLISH
    private val random = kotlin.random.Random(
        if (mode == "WEEKLY_CHALLENGE") java.time.LocalDate.now().get(java.time.temporal.WeekFields.ISO.weekOfWeekBasedYear()).toLong()
        else System.nanoTime()
    )
    private var startTimeMillis = 0L
    private var questionStartTimeMillis = 0L
    private val wrongQuestionIds = mutableListOf<String>()

    init {
        viewModelScope.launch {
            language = container.userPreferencesRepository.language.first()
            questions = buildQuestionList()
            if (questions.isEmpty()) {
                _uiState.value = _uiState.value.copy(isLoading = false, noQuestionsAvailable = true)
                return@launch
            }
            startTimeMillis = System.currentTimeMillis()
            val attemptId = container.quizRepository.startAttempt(mode, categoryId, difficulty, questions.size)
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                totalQuestions = questions.size,
                attemptId = attemptId,
                isTwoPlayer = mode == "TWO_PLAYER",
                livesRemaining = 3,
            )
            showQuestion(0)
        }
    }

    private suspend fun buildQuestionList(): List<QuestionEntity> {
        if (mode == "MOCK_TEST" && mockTestId != null) {
            return container.contentRepository.getMockTestQuestions(mockTestId)
        }
        val pool = container.contentRepository.getAllQuestionsAvailableIn(language)
        val count = when (mode) {
            "DAILY" -> 10
            "QUICK" -> 5
            "RAPID_FIRE" -> 10
            "SURVIVAL" -> 20
            "MIXED", "WEEKLY_CHALLENGE", "PRACTICE" -> 15
            "TOPIC" -> 10
            "TRUE_FALSE" -> 10
            "PICTURE" -> 10
            "TWO_PLAYER" -> 5
            else -> 10
        }
        val type = when (mode) {
            "RAPID_FIRE" -> "RAPID_FIRE"
            "TRUE_FALSE" -> "TRUE_FALSE"
            "PICTURE" -> "PICTURE_MCQ"
            else -> null
        }
        val effectiveCategory = if (mode == "TOPIC") categoryId else null
        return QuizEngine.selectQuestions(pool, count, effectiveCategory, difficulty, type, random)
    }

    private fun showQuestion(index: Int) {
        val q = questions.getOrNull(index) ?: return
        questionStartTimeMillis = System.currentTimeMillis()
        _uiState.value = _uiState.value.copy(
            currentIndex = index,
            rendered = QuizEngine.render(q, language, random),
            selectedOptionIndex = null,
            isAnswered = false,
        )
    }

    fun selectOption(optionIndex: Int) {
        if (_uiState.value.isAnswered) return
        val rendered = _uiState.value.rendered ?: return
        val isCorrect = optionIndex == rendered.correctDisplayIndex
        val timeSpent = ((System.currentTimeMillis() - questionStartTimeMillis) / 1000).toInt()
        val points = QuizEngine.scoreForAnswer(isCorrect, timeSpent, rendered.question.difficulty)

        viewModelScope.launch {
            container.quizRepository.recordAnswer(_uiState.value.attemptId, rendered.question.id, optionIndex, isCorrect, timeSpent)
            if (!isCorrect) {
                container.userDataRepository.recordMistake(rendered.question.id)
                wrongQuestionIds += rendered.question.id
            }
        }

        val newLives = if (!isCorrect && mode == "SURVIVAL") _uiState.value.livesRemaining - 1 else _uiState.value.livesRemaining
        _uiState.value = _uiState.value.copy(
            selectedOptionIndex = optionIndex,
            isAnswered = true,
            correctCount = _uiState.value.correctCount + if (isCorrect) 1 else 0,
            score = _uiState.value.score + points,
            livesRemaining = newLives,
            isSurvivalOver = mode == "SURVIVAL" && newLives <= 0,
        )
    }

    fun nextQuestion() {
        val state = _uiState.value
        if (state.isSurvivalOver) {
            finishQuiz()
            return
        }
        val nextIndex = state.currentIndex + 1
        if (nextIndex >= questions.size) {
            if (state.isTwoPlayer && state.currentPlayer == 1) {
                // Pass the phone: replay the same question set for player 2.
                _uiState.value = state.copy(
                    currentPlayer = 2,
                    player1Score = state.score,
                    score = 0,
                    correctCount = 0,
                )
                showQuestion(0)
            } else {
                finishQuiz()
            }
        } else {
            showQuestion(nextIndex)
        }
    }

    private fun finishQuiz() {
        viewModelScope.launch {
            val state = _uiState.value
            val timeTaken = ((System.currentTimeMillis() - startTimeMillis) / 1000).toInt()
            val finalScore = if (state.isTwoPlayer) state.player1Score + state.score else state.score
            val player2Score = if (state.isTwoPlayer) state.score else null

            container.quizRepository.completeAttempt(state.attemptId, state.correctCount, timeTaken, finalScore, player2Score)
            container.progressRepository.recordLearningActivityToday()
            container.progressRepository.markQuizCompletedToday(finalScore)
            container.progressRepository.awardXp(GamificationEngine.XP_QUIZ_COMPLETION_BONUS, GamificationEngine.REASON_QUIZ_COMPLETION, state.attemptId.toString())

            val isPerfect = state.correctCount == state.totalQuestions && state.totalQuestions > 0
            if (isPerfect) {
                container.progressRepository.awardXp(GamificationEngine.XP_PERFECT_SCORE_BONUS, GamificationEngine.REASON_PERFECT_SCORE, state.attemptId.toString())
            }

            if (categoryId != null) {
                container.progressRepository.earnPassportStamp(categoryId)
            }

            evaluateAchievements(isPerfect)

            _uiState.value = state.copy(isFinished = true)
        }
    }

    private suspend fun evaluateAchievements(isPerfect: Boolean) {
        val categories = container.contentRepository.observeCategories().first()
        val accuracy = container.quizRepository.categoryAccuracyRanking().associate { it.categoryId to it.accuracy }
        val stats = GamificationEngine.AchievementStats(
            totalXp = container.progressRepository.getTotalXp(),
            currentStreak = container.progressRepository.observeStreak().first()?.currentStreak ?: 0,
            totalQuestionsAnswered = container.quizRepository.totalAnswers(),
            categoriesAttempted = accuracy.keys,
            totalCategoryCount = categories.size,
            hasReadAnyFact = true,
            hasCompletedAnyQuiz = true,
            appOpenedAtHourOfDay = null,
            categoryAccuracy = accuracy,
            lastCompletedQuizWasPerfect = isPerfect,
            lastCompletedQuizWasRapidFirePerfect = isPerfect && mode == "RAPID_FIRE",
            alreadyUnlocked = container.progressRepository.getUnlockedAchievementIds(),
        )
        GamificationEngine.evaluateNewlyUnlocked(stats).forEach { id ->
            container.progressRepository.unlockAchievement(id)
            container.progressRepository.awardXp(GamificationEngine.XP_ACHIEVEMENT_UNLOCK_BONUS, GamificationEngine.REASON_ACHIEVEMENT_UNLOCK, id)
        }
    }

    fun toggleBookmarkCurrentQuestion() {
        val id = _uiState.value.rendered?.question?.id ?: return
        viewModelScope.launch { container.userDataRepository.toggleBookmark(BookmarkedContentType.QUESTION, id) }
    }

    companion object {
        fun factory(container: AppContainer, mode: String, categoryId: String?, difficulty: String?, mockTestId: String?) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
                    QuizPlayViewModel(container, mode, categoryId, difficulty, mockTestId) as T
            }
    }
}
