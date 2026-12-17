package com.smartsip.dailygk.data.model

enum class AppThemeMode { LIGHT, DARK, SYSTEM }

enum class DifficultyLevel { EASY, MEDIUM, HARD }

enum class QuestionType { STANDARD_MCQ, TRUE_FALSE, PICTURE_MCQ, RAPID_FIRE }

enum class QuizMode {
    DAILY, QUICK, TOPIC, RAPID_FIRE, TRUE_FALSE, PICTURE, SURVIVAL,
    MIXED, MOCK_TEST, PRACTICE, TWO_PLAYER, WEEKLY_CHALLENGE, BRAIN_WORKOUT, HOME_DAILY
}

enum class FlashcardMark { UNSEEN, EASY, DIFFICULT, MASTERED }

enum class FontScale(val multiplier: Float) {
    SMALL(0.9f), DEFAULT(1.0f), LARGE(1.15f), EXTRA_LARGE(1.3f)
}

enum class ReadingSpeed(val ttsRate: Float) {
    SLOW(0.75f), NORMAL(1.0f), FAST(1.25f)
}
