package com.smartsip.dailygk.domain

import com.google.common.truth.Truth.assertThat
import com.smartsip.dailygk.domain.gamification.GamificationEngine
import org.junit.Test

class GamificationEngineTest {

    @Test
    fun level_thresholds() {
        assertThat(GamificationEngine.levelForXp(0)).isEqualTo(1)
        assertThat(GamificationEngine.levelForXp(99)).isEqualTo(1)
        assertThat(GamificationEngine.levelForXp(100)).isEqualTo(2)
        assertThat(GamificationEngine.levelForXp(599)).isEqualTo(3)
        assertThat(GamificationEngine.levelForXp(4000)).isEqualTo(7)
        assertThat(GamificationEngine.levelForXp(1_000_000)).isEqualTo(7)
    }

    @Test
    fun max_level_has_no_ceiling() {
        val p = GamificationEngine.levelProgress(5000)
        assertThat(p.isMaxLevel).isTrue()
        assertThat(p.xpSpanOfLevel).isNull()
    }

    @Test
    fun fifteen_achievements_registered() {
        assertThat(GamificationEngine.ALL_ACHIEVEMENT_IDS).hasSize(15)
        assertThat(GamificationEngine.ALL_ACHIEVEMENT_IDS.toSet()).hasSize(15)
    }
}
