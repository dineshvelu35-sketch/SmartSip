package com.smartsip.dailygk.domain

import com.google.common.truth.Truth.assertThat
import com.smartsip.dailygk.domain.gamification.PassportEngine
import com.smartsip.dailygk.domain.gamification.PassportEngine.Tier
import org.junit.Test

class PassportEngineTest {
    @Test
    fun targets_scale_with_question_count_and_are_capped() {
        assertThat(PassportEngine.targets(100)).isEqualTo(PassportEngine.Targets(10, 30, 60))
        assertThat(PassportEngine.targets(5000)).isEqualTo(PassportEngine.Targets(25, 100, 300))
        assertThat(PassportEngine.targets(20)).isEqualTo(PassportEngine.Targets(3, 8, 15))
    }

    @Test
    fun small_topics_never_ask_for_more_than_they_have() {
        val t = PassportEngine.targets(6)
        assertThat(listOf(t.bronze, t.silver, t.gold).all { it <= 6 }).isTrue()
    }

    @Test
    fun tiers_follow_correct_answers() {
        assertThat(PassportEngine.stamp("x", 100, 0, false).tier).isEqualTo(Tier.NONE)
        assertThat(PassportEngine.stamp("x", 100, 10, false).tier).isEqualTo(Tier.BRONZE)
        assertThat(PassportEngine.stamp("x", 100, 30, false).tier).isEqualTo(Tier.SILVER)
        assertThat(PassportEngine.stamp("x", 100, 60, false).let { it.tier to it.nextTarget }).isEqualTo(Tier.GOLD to null)
        assertThat(PassportEngine.stamp("x", 100, 2, legacyStamp = true).tier).isEqualTo(Tier.BRONZE)
    }
}
