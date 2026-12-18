package com.smartsip.dailygk.domain

import com.google.common.truth.Truth.assertThat
import com.smartsip.dailygk.data.repository.ContentRepository
import org.junit.Test

class DailyRotationTest {
    private val start = ContentRepository.ROTATION_START

    @Test
    fun every_item_shown_once_before_any_repeat() {
        val size = 3650
        val indices = (0 until size).map { ContentRepository.rotationIndex(start.plusDays(it.toLong()), size) }
        assertThat(indices.toSet()).hasSize(size)
        assertThat(ContentRepository.rotationIndex(start.plusDays(size.toLong()), size)).isEqualTo(indices.first())
    }

    @Test
    fun appending_items_does_not_change_days_already_in_the_cycle() {
        for (day in 0L until 400L) {
            assertThat(ContentRepository.rotationIndex(start.plusDays(day), 500))
                .isEqualTo(ContentRepository.rotationIndex(start.plusDays(day), 900))
        }
    }

    @Test
    fun dates_before_the_start_still_resolve() {
        assertThat(ContentRepository.rotationIndex(start.minusDays(1), 10)).isEqualTo(9)
    }

    @Test
    fun surprise_walk_visits_every_fact_once_before_repeating() {
        for (size in listOf(1, 2, 419, 7919, 100_003)) {
            val seen = (0 until size).map { ContentRepository.walkIndex(it, size) }.toSet()
            assertThat(seen).hasSize(size)
        }
    }
}
