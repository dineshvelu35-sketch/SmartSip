package com.smartsip.dailygk.data.repository

import com.smartsip.dailygk.data.datastore.UserPreferencesRepository
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.domain.quiz.QuestionAllocator
import com.smartsip.dailygk.domain.quiz.QuestionAllocator.Slot
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.temporal.WeekFields
import kotlin.random.Random

/**
 * Hands out quiz questions against the global usage history (see [QuestionAllocator]).
 * One mutex serialises every pick so two quick sessions can never be given the same question.
 */
class QuestionPicker(private val prefs: UserPreferencesRepository) {

    private val mutex = Mutex()

    /** Fresh questions for a free-play session; recorded as used immediately. */
    suspend fun fresh(eligible: List<QuestionEntity>, count: Int, random: Random = Random.Default): List<QuestionEntity> =
        mutex.withLock {
            val today = LocalDate.now()
            val result = QuestionAllocator.pick(eligible, count, Slot.OPEN, prefs.usedQuestionIds(), lockedFor(null, today), random)
            prefs.recordQuestionUse(result.released, result.picked.map { it.id })
            result.picked
        }

    /**
     * The fixed question set of a scheduled quiz for its current period (a day, or an ISO week
     * for the Weekly Challenge). Built once per period from [parts] (eligible pool to count),
     * then returned unchanged for the rest of that period, across restarts.
     */
    suspend fun scheduled(
        slot: Slot,
        byId: Map<String, QuestionEntity>,
        parts: List<Pair<List<QuestionEntity>, Int>>,
        random: Random = Random.Default,
    ): List<QuestionEntity> = mutex.withLock {
        val today = LocalDate.now()
        val period = periodKey(slot, today)
        prefs.quizAllocation(slot.name)?.let { (storedPeriod, ids) ->
            if (storedPeriod == period) {
                val stored = ids.mapNotNull { byId[it] }
                if (stored.isNotEmpty()) return@withLock stored
            }
        }
        val locked = lockedFor(slot, today).toMutableSet()
        var used = prefs.usedQuestionIds()
        val picked = ArrayList<QuestionEntity>()
        for ((eligible, count) in parts) {
            val result = QuestionAllocator.pick(eligible, count, slot, used, locked, random)
            prefs.recordQuestionUse(result.released, result.picked.map { it.id })
            used = used - result.released + result.picked.map { it.id }
            locked += result.picked.map { it.id }
            picked += result.picked
        }
        prefs.setQuizAllocation(slot.name, period, picked.map { it.id })
        picked
    }

    /** Ids held by the current allocations of every scheduled quiz other than [except]. */
    private suspend fun lockedFor(except: Slot?, today: LocalDate): Set<String> =
        SCHEDULED.filter { it != except }.flatMapTo(HashSet()) { slot ->
            prefs.quizAllocation(slot.name)
                ?.takeIf { it.first == periodKey(slot, today) }
                ?.second.orEmpty()
        }

    companion object {
        val SCHEDULED = listOf(Slot.HOME_DAILY, Slot.DAILY, Slot.BRAIN_WORKOUT, Slot.WEEKLY)

        fun periodKey(slot: Slot, date: LocalDate): String =
            if (slot == Slot.WEEKLY) {
                "${date.get(WeekFields.ISO.weekBasedYear())}-W${date.get(WeekFields.ISO.weekOfWeekBasedYear())}"
            } else {
                date.toString()
            }
    }
}
