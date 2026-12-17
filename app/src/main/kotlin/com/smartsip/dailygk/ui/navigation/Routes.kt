package com.smartsip.dailygk.ui.navigation

/** Central registry of every navigation route string, to avoid typo-prone literals scattered across screens. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val LANGUAGE_SELECT = "language_select"

    const val HOME = "home"
    const val QUIZ_MODE_SELECT = "quiz_mode_select"
    const val EXPLORE = "explore"
    const val SAVED = "saved"
    const val PROFILE = "profile"

    const val QUIZ_PLAY = "quiz_play/{mode}?categoryId={categoryId}&difficulty={difficulty}&mockTestId={mockTestId}"
    fun quizPlay(mode: String, categoryId: String? = null, difficulty: String? = null, mockTestId: String? = null): String {
        val base = "quiz_play/$mode"
        val params = listOf(
            "categoryId=${categoryId.orEmpty()}",
            "difficulty=${difficulty.orEmpty()}",
            "mockTestId=${mockTestId.orEmpty()}",
        )
        return "$base?${params.joinToString("&")}"
    }

    const val DIFFICULTY_SELECT = "difficulty/{mode}?categoryId={categoryId}"
    fun difficultySelect(mode: String, categoryId: String? = null) = "difficulty/$mode?categoryId=${categoryId.orEmpty()}"

    const val QUIZ_REVIEW = "quiz_review/{attemptId}"
    fun quizReview(attemptId: Long) = "quiz_review/$attemptId"

    const val QUIZ_CATEGORY_PICKER = "quiz_category_picker"
    const val QUIZ_MOCK_TEST_PICKER = "quiz_mock_test_picker"

    const val QUIZ_RESULT = "quiz_result/{attemptId}?xp={xp}"
    fun quizResult(attemptId: Long, xpEarned: Int = 0) = "quiz_result/$attemptId?xp=$xpEarned"

    const val CATEGORY_DETAIL = "category_detail/{categoryId}"
    fun categoryDetail(categoryId: String) = "category_detail/$categoryId"

    const val FLASHCARDS = "flashcards/{categoryId}"
    fun flashcards(categoryId: String) = "flashcards/$categoryId"

    const val SETTINGS = "settings"
    const val SEARCH = "search"
    const val ACHIEVEMENTS = "achievements"
    const val ANALYTICS = "analytics"
    const val CALENDAR = "calendar"
    const val WORD_OF_DAY = "word_of_day"
    const val MISTAKES = "mistakes"
    const val PRIVACY_POLICY = "privacy_policy"
    const val EXPLORE_MORE_APPS = "explore_more_apps"
}
