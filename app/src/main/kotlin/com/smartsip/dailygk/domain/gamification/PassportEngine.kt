package com.smartsip.dailygk.domain.gamification

import kotlin.math.roundToInt

/**
 * Knowledge Passport: one stamp per topic, in three levels. Eligibility depends on how many
 * questions the topic has: a level needs a share of the topic's questions answered correctly
 * (each question counted once), with a floor so small topics still mean something and a cap
 * so topics with thousands of questions stay reachable.
 */
object PassportEngine {
    enum class Tier { NONE, BRONZE, SILVER, GOLD }

    data class Targets(val bronze: Int, val silver: Int, val gold: Int)

    data class Stamp(val categoryId: String, val tier: Tier, val correct: Int, val nextTarget: Int?)

    fun targets(questionCount: Int): Targets {
        fun level(share: Double, floor: Int, cap: Int) =
            (questionCount * share).roundToInt().coerceIn(floor, cap).coerceAtMost(questionCount).coerceAtLeast(1)
        return Targets(level(0.10, 3, 25), level(0.30, 8, 100), level(0.60, 15, 300))
    }

    /** [legacyStamp]: earned under the old rule (a perfect topic quiz); counts as Bronze. */
    fun stamp(categoryId: String, questionCount: Int, correct: Int, legacyStamp: Boolean): Stamp {
        if (questionCount <= 0) return Stamp(categoryId, if (legacyStamp) Tier.BRONZE else Tier.NONE, correct, null)
        val t = targets(questionCount)
        val tier = when {
            correct >= t.gold -> Tier.GOLD
            correct >= t.silver -> Tier.SILVER
            correct >= t.bronze || legacyStamp -> Tier.BRONZE
            else -> Tier.NONE
        }
        val next = when (tier) {
            Tier.NONE -> t.bronze
            Tier.BRONZE -> t.silver
            Tier.SILVER -> t.gold
            Tier.GOLD -> null
        }
        return Stamp(categoryId, tier, correct, next)
    }
}
