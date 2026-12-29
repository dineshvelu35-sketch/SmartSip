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
import com.smartsip.dailygk.domain.quiz.QuestionAllocator.Slot
import com.smartsip.dailygk.domain.quiz.QuizEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.WeekFields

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
    val player1CorrectCount: Int = 0,
    val isTwoPlayer: Boolean = false,
    val noQuestionsAvailable: Boolean = false,
    /** Every question this quiz could ask has been asked; shows "Start again". Holds the pool size. */
    val allQuestionsSeen: Int? = null,
    val isPaused: Boolean = false,
    /** Seconds left for timed modes (Rapid Fire); null when the mode has no timer. */
    val timeLeftSeconds: Int? = null,
    /** Bumps on every answered question so the UI can trigger sound/vibration exactly once. */
    val answerEventId: Int = 0,
    val lastAnswerCorrect: Boolean = false,
    /** Real XP actually awarded so far this session (per-correct-answer XP, plus completion/
     *  perfect/achievement bonuses added in finishQuiz()) -- shown on the Result screen and in
     *  the "Share as Card" image. */
    val xpEarnedThisSession: Int = 0,
)

const val RAPID_FIRE_SECONDS_PER_QUESTION = 15
private const val REASONING_PREFIX = "q_reasoning"
private const val SCHEDULED_DAILY_COUNT = 10
private const val WEEKLY_COUNT = 15
/** Every free-play mode: 20 questions at the chosen difficulty. */
private const val SESSION_COUNT = 20
/** Both players answer the same 10 questions: 20 answers per session. */
private const val TWO_PLAYER_COUNT = 10

class QuizPlayViewModel(
    private val container: AppContainer,
    private val mode: String,
    private val categoryId: String?,
    private val difficulty: String?,
    /** For MOCK_TEST this is the mock test id; for RETRY_INCORRECT it carries the source attempt id. */
    private val mockTestId: String?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizPlayUiState(mode = mode))
    val uiState: StateFlow<QuizPlayUiState> = _uiState

    private var questions: List<QuestionEntity> = emptyList()
    private var language: Language = Language.ENGLISH
    private val today = LocalDate.now()
    private val random = kotlin.random.Random(System.nanoTime())
    /** Pools that had nothing left to ask, for "Start again". */
    private var usedUpPools: List<List<com.smartsip.dailygk.domain.quiz.QuestionRef>> = emptyList()
    private var startTimeMillis = 0L
    private var questionStartTimeMillis = 0L
    private var pausedAtMillis = 0L
    private var timerJob: Job? = null
    private val isTimed = mode == "RAPID_FIRE"
    /** Guards against finishQuiz() running twice for the same attempt (e.g. a double-tap on
     *  "Next"/timeout landing on the last question), which would otherwise double-award XP and
     *  re-evaluate achievements. */
    private var finishTriggered = false

    init {
        viewModelScope.launch { load() }
    }

    /** "Start again" after every question here has been asked: the person's choice, never automatic. */
    fun startOver() {
        val pools = usedUpPools
        _uiState.value = QuizPlayUiState(mode = mode)
        viewModelScope.launch {
            container.questionPicker.startOver(pools)
            load()
        }
    }

    private suspend fun load() {
        language = container.userPreferencesRepository.language.first()
        questions = buildQuestionList()
        if (questions.isEmpty()) {
            val seen = usedUpPools.sumOf { pool -> pool.distinctBy { it.id }.size }
            _uiState.value = if (seen > 0) {
                _uiState.value.copy(isLoading = false, allQuestionsSeen = seen)
            } else {
                _uiState.value.copy(isLoading = false, noQuestionsAvailable = true)
            }
            return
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

    private suspend fun buildQuestionList(): List<QuestionEntity> {
        val content = container.contentRepository
        if (mode == "MOCK_TEST" && mockTestId != null) {
            // A mock test is a fixed paper; its questions then count as asked everywhere else.
            return content.getMockTestQuestions(mockTestId).also { paper -> container.questionPicker.markAsked(paper.map { it.id }) }
        }
        if (mode == "RETRY_INCORRECT" && mockTestId != null) {
            val wrong = container.database.quizDao().getAnswers(mockTestId.toLongOrNull() ?: return emptyList())
                .filter { !it.isCorrect }.map { it.questionId }
            return content.getQuestionsByIds(wrong).shuffled(random)
        }
        // Choose from light references (id, topic, type, difficulty); only the questions
        // actually picked are loaded in full. The bank has tens of thousands of questions.
        val pool = content.getQuestionRefsAvailableIn(language)
        val picker = container.questionPicker
        // Reasoning questions belong only to the Brain Workout and picture questions only to the
        // Picture quiz, so no other mode can ever draw them.
        val reasoning = pool.filter { it.id.startsWith(REASONING_PREFIX) }
        val gk = pool.filter { !it.id.startsWith(REASONING_PREFIX) }
        val general = gk.filter { it.type != "PICTURE_MCQ" }
        val intermediate = general.filter { it.difficulty == "MEDIUM" }

        val (slot, parts) = when (mode) {
            "HOME_DAILY" -> Slot.HOME_DAILY to listOf(intermediate to SCHEDULED_DAILY_COUNT)
            "DAILY" -> Slot.DAILY to listOf(intermediate to SCHEDULED_DAILY_COUNT)
            // 5 Intermediate GK questions + 1 logical-reasoning question.
            "BRAIN_WORKOUT" -> Slot.BRAIN_WORKOUT to listOf(intermediate.filter { it.type == "STANDARD_MCQ" } to 5, reasoning to 1)
            "WEEKLY_CHALLENGE" -> Slot.WEEKLY to listOf(general.filter { it.difficulty != "EASY" } to WEEKLY_COUNT)
            else -> {
                val type = when (mode) {
                    "TRUE_FALSE", "FACT_OR_MYTH" -> "TRUE_FALSE"
                    "PICTURE" -> "PICTURE_MCQ"
                    else -> null
                }
                var eligible = if (type == null) general else gk.filter { it.type == type }
                if (mode == "TOPIC" && categoryId != null) eligible = eligible.filter { it.categoryId == categoryId }
                // Beginner, Intermediate and Advanced are separate pools: a short pool is never
                // topped up from another difficulty. "Mixed" (null) draws from all three.
                if (difficulty != null) eligible = eligible.filter { it.difficulty == difficulty }
                Slot.OPEN to listOf(eligible to if (mode == "TWO_PLAYER") TWO_PLAYER_COUNT else SESSION_COUNT)
            }
        }
        val result = picker.pick(slot, parts, random)
        usedUpPools = result.usedUp
        val picked = result.questions
        val full = content.getQuestionsByIds(picked.map { it.id }).associateBy { it.id }
        return picked.mapNotNull { full[it.id] }
    }

    private fun showQuestion(index: Int) {
        val q = questions.getOrNull(index) ?: return
        questionStartTimeMillis = System.currentTimeMillis()
        _uiState.value = _uiState.value.copy(
            currentIndex = index,
            rendered = QuizEngine.render(q, language, random),
            selectedOptionIndex = null,
            isAnswered = false,
            timeLeftSeconds = if (isTimed) RAPID_FIRE_SECONDS_PER_QUESTION else null,
        )
        if (isTimed) startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val s = _uiState.value
                if (s.isPaused || s.isAnswered) continue
                val left = (s.timeLeftSeconds ?: break) - 1
                if (left <= 0) {
                    _uiState.value = s.copy(timeLeftSeconds = 0)
                    selectOption(-1) // time ran out: counts as wrong
                    break
                }
                _uiState.value = s.copy(timeLeftSeconds = left)
            }
        }
    }

    fun pause() {
        if (_uiState.value.isPaused || _uiState.value.isFinished) return
        pausedAtMillis = System.currentTimeMillis()
        _uiState.value = _uiState.value.copy(isPaused = true)
    }

    fun resume() {
        if (!_uiState.value.isPaused) return
        // Paused time must not count towards time taken or per-question speed bonus.
        val pausedFor = System.currentTimeMillis() - pausedAtMillis
        startTimeMillis += pausedFor
        questionStartTimeMillis += pausedFor
        _uiState.value = _uiState.value.copy(isPaused = false)
    }

    fun selectOption(optionIndex: Int) {
        val before = _uiState.value
        if (before.isAnswered || before.isPaused) return
        val rendered = before.rendered ?: return
        val isCorrect = optionIndex >= 0 && optionIndex == rendered.correctDisplayIndex
        val timeSpent = ((System.currentTimeMillis() - questionStartTimeMillis) / 1000).toInt()
        val points = QuizEngine.scoreForAnswer(isCorrect, timeSpent, rendered.question.difficulty)
        // Stored answer is the ORIGINAL option index so Answer Review can rebuild it after shuffling.
        val originalIndex = rendered.originalIndices.getOrNull(optionIndex)

        viewModelScope.launch {
            container.quizRepository.recordAnswer(before.attemptId, rendered.question.id, originalIndex, isCorrect, timeSpent)
            if (!isCorrect) {
                container.userDataRepository.recordMistake(rendered.question.id)
            } else {
                // 10 XP per correct answer, but only once per question per day (no farming by replaying).
                val key = "${rendered.question.id}:$today"
                if (!container.progressRepository.hasAlreadyAwardedForContent(GamificationEngine.REASON_CORRECT_ANSWER, key)) {
                    container.progressRepository.awardXp(GamificationEngine.XP_PER_CORRECT_ANSWER, GamificationEngine.REASON_CORRECT_ANSWER, key)
                    // Tracked so the Result screen and "Share as Card" can show real XP earned
                    // this session instead of nothing -- quiz_result_xp_earned
                    // was defined but never actually wired up before this fix.
                    _uiState.value = _uiState.value.copy(xpEarnedThisSession = _uiState.value.xpEarnedThisSession + GamificationEngine.XP_PER_CORRECT_ANSWER)
                }
            }
        }

        val newLives = if (!isCorrect && mode == "SURVIVAL") before.livesRemaining - 1 else before.livesRemaining
        _uiState.value = before.copy(
            selectedOptionIndex = optionIndex,
            isAnswered = true,
            correctCount = before.correctCount + if (isCorrect) 1 else 0,
            score = before.score + points,
            livesRemaining = newLives,
            isSurvivalOver = mode == "SURVIVAL" && newLives <= 0,
            answerEventId = before.answerEventId + 1,
            lastAnswerCorrect = isCorrect,
        )
    }

    /**
     * Skip is allowed only in Practice mode. The question is recorded as an incorrect, unanswered
     * attempt (selectedOptionIndex = null) -- the same shape a Rapid Fire timeout uses -- so
     * Answer Review can show it was skipped rather than silently vanishing, and accuracy/analytics
     * counts it as one of the evaluated questions rather than shrinking the denominator.
     */
    fun skip() {
        val s = _uiState.value
        if (s.isAnswered || mode != "PRACTICE") return
        val rendered = s.rendered ?: return
        val timeSpent = ((System.currentTimeMillis() - questionStartTimeMillis) / 1000).toInt()
        viewModelScope.launch {
            container.quizRepository.recordAnswer(s.attemptId, rendered.question.id, null, isCorrect = false, timeSpentSeconds = timeSpent)
        }
        advance(s)
    }

    fun nextQuestion() {
        val state = _uiState.value
        if (state.isPaused) return
        if (state.isSurvivalOver) { finishQuiz(); return }
        advance(state)
    }

    private fun advance(state: QuizPlayUiState) {
        timerJob?.cancel()
        val nextIndex = state.currentIndex + 1
        if (nextIndex >= questions.size) {
            if (state.isTwoPlayer && state.currentPlayer == 1) {
                // Keep Player 1's correct count (not just their score) -- it used to be
                // discarded here, which made the Result screen's Correct/Incorrect/Accuracy
                // blocks silently describe Player 2 only, inconsistent with the combined score
                // shown above them.
                _uiState.value = state.copy(
                    currentPlayer = 2,
                    player1Score = state.score,
                    player1CorrectCount = state.correctCount,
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
        if (finishTriggered) return
        finishTriggered = true
        timerJob?.cancel()
        viewModelScope.launch {
            val state = _uiState.value
            val progress = container.progressRepository
            val timeTaken = ((System.currentTimeMillis() - startTimeMillis) / 1000).toInt()
            val finalScore = if (state.isTwoPlayer) state.player1Score + state.score else state.score
            val player2Score = if (state.isTwoPlayer) state.score else null
            // Two-Player Battle stores COMBINED correct-count/total across both players (matching
            // the 2x rows actually written to quiz_attempt_answers for this attemptId), so the
            // Result screen's accuracy is never silently "Player 2's accuracy" under a combined
            // score heading.
            val combinedCorrectCount = if (state.isTwoPlayer) state.player1CorrectCount + state.correctCount else state.correctCount
            val combinedTotalQuestions = if (state.isTwoPlayer) state.totalQuestions * 2 else null

            container.quizRepository.completeAttempt(
                attemptId = state.attemptId,
                correctCount = combinedCorrectCount,
                timeTakenSeconds = timeTaken,
                score = finalScore,
                player2Score = player2Score,
                totalQuestionsOverride = combinedTotalQuestions,
            )
            progress.recordLearningActivityToday()
            progress.markQuizCompletedToday(finalScore)

            // Bonuses actually awarded this run, added to the per-correct-answer XP already
            // tracked in xpEarnedThisSession, so the Result screen and Share-as-Card show the
            // real total -- never a guess, never silently omitted.
            var bonusXp = 0

            // Completion rewards and fire once per day/week, never on replay.
            when (mode) {
                "DAILY", "HOME_DAILY" -> if (!progress.hasAlreadyAwardedToday(GamificationEngine.REASON_QUIZ_COMPLETION)) {
                    progress.awardXp(GamificationEngine.XP_QUIZ_COMPLETION_BONUS, GamificationEngine.REASON_QUIZ_COMPLETION, state.attemptId.toString())
                    bonusXp += GamificationEngine.XP_QUIZ_COMPLETION_BONUS
                }
                "BRAIN_WORKOUT" -> if (!progress.hasAlreadyAwardedToday(GamificationEngine.REASON_BRAIN_WORKOUT)) {
                    progress.awardXp(GamificationEngine.XP_BRAIN_WORKOUT, GamificationEngine.REASON_BRAIN_WORKOUT, state.attemptId.toString())
                    bonusXp += GamificationEngine.XP_BRAIN_WORKOUT
                }
                "WEEKLY_CHALLENGE" -> {
                    val week = "${today.get(WeekFields.ISO.weekBasedYear())}-W${today.get(WeekFields.ISO.weekOfWeekBasedYear())}"
                    if (!progress.hasAlreadyAwardedForContent(GamificationEngine.REASON_WEEKLY_CHALLENGE, week)) {
                        progress.awardXp(GamificationEngine.XP_WEEKLY_CHALLENGE, GamificationEngine.REASON_WEEKLY_CHALLENGE, week)
                        bonusXp += GamificationEngine.XP_WEEKLY_CHALLENGE
                    }
                }
            }

            // "Perfect score" is a personal-mastery signal, not a 2-player match outcome, so
            // Two-Player Battle never counts towards it (previously this read only Player 2's
            // correctCount/totalQuestions, so a losing Player 2 who happened to answer every one
            // of their own questions right could trigger a "perfect score" achievement/bonus).
            val isPerfect = !state.isTwoPlayer && state.correctCount == state.totalQuestions && state.totalQuestions > 0
            if (isPerfect) {
                progress.awardXp(GamificationEngine.XP_PERFECT_SCORE_BONUS, GamificationEngine.REASON_PERFECT_SCORE, state.attemptId.toString())
                bonusXp += GamificationEngine.XP_PERFECT_SCORE_BONUS
            }
            if (categoryId != null && mode == "TOPIC" && isPerfect) progress.earnPassportStamp(categoryId)

            evaluateAchievements(isPerfect)
            _uiState.value = _uiState.value.copy(
                isFinished = true,
                xpEarnedThisSession = _uiState.value.xpEarnedThisSession + bonusXp,
            )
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
