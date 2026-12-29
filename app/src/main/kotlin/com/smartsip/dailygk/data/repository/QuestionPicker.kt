package com.smartsip.dailygk.data.repository

import com.smartsip.dailygk.data.datastore.UserPreferencesRepository
import com.smartsip.dailygk.domain.quiz.QuestionAllocator
import com.smartsip.dailygk.domain.quiz.QuestionAllocator.Slot
import com.smartsip.dailygk.domain.quiz.QuestionRef
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

/**
 * Hands out quiz questions against the usage history (see [QuestionAllocator]). One mutex
 * serialises every pick, so two quick sessions can never be given the same question.
 */
class QuestionPicker(private val prefs: UserPreferencesRepository) {

    private val mutex = Mutex()

    /** @param usedUp pools that had nothing left to ask, so the quiz can offer to start them again. */
    data class Picked(val questions: List<QuestionRef>, val usedUp: List<List<QuestionRef>>)

    /**
     * Picks never-asked questions from each part (pool to count) and records them as asked
     * straight away, so leaving a quiz halfway can't bring the same questions back. The daily
     * quizzes get new questions every time they are opened, too.
     */
    suspend fun pick(slot: Slot, parts: List<Pair<List<QuestionRef>, Int>>, random: Random = Random.Default): Picked =
        mutex.withLock {
            var used = prefs.usedQuestionIds()
            val picked = ArrayList<QuestionRef>()
            val usedUp = ArrayList<List<QuestionRef>>()
            for ((eligible, count) in parts) {
                val result = QuestionAllocator.pick(eligible, count, slot, used, random)
                if (result.usedUp) usedUp += eligible
                picked += result.picked
                used = used + result.picked.map { it.id }
            }
            prefs.recordQuestionUse(emptySet(), picked.map { it.id })
            Picked(picked, usedUp)
        }

    /** Marks questions shown outside the picker (a mock test paper) as asked. */
    suspend fun markAsked(ids: Collection<String>) = mutex.withLock { prefs.recordQuestionUse(emptySet(), ids) }

    /** The person chose to go through these pools again. */
    suspend fun startOver(pools: List<List<QuestionRef>>) = mutex.withLock {
        prefs.recordQuestionUse(pools.flatMapTo(HashSet()) { pool -> pool.map { it.id } }, emptyList())
    }
}
