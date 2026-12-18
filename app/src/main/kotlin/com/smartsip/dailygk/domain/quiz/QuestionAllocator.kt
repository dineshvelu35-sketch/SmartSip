package com.smartsip.dailygk.domain.quiz

import kotlin.random.Random

/**
 * Pure selection rules behind the non-repeating quiz system.
 *
 * - Every question is recorded in one global usage history the moment it is handed to a quiz.
 *   A question is not shown again, in any mode, until every question eligible for that request
 *   has been used. Only then does that eligible pool start its next cycle.
 * - Difficulty pools never mix: callers pass a pool already filtered to one difficulty, and
 *   nothing here tops a short pool up from another difficulty.
 * - The four scheduled quizzes (Home quiz, Daily Quiz, Daily Brain Workout, Weekly Challenge)
 *   get their own allocation for the period. Questions held by another scheduled quiz's
 *   current allocation are [locked] and never picked, even when a pool starts a new cycle.
 * - Each Intermediate question has a preferred [Slot], so the scheduled quizzes and free play
 *   draw from different parts of the bank first and only borrow from each other when their
 *   own part runs out.
 */
/** Just what selection needs; full questions are loaded only for the ones picked. */
data class QuestionRef(val id: String, val categoryId: String, val type: String, val difficulty: String)

object QuestionAllocator {

    enum class Slot { HOME_DAILY, DAILY, BRAIN_WORKOUT, WEEKLY, OPEN }

    /** Stable across launches and APK updates: String.hashCode() is fixed by the Java spec. */
    fun preferredSlot(question: QuestionRef): Slot {
        if (question.difficulty != "MEDIUM") return Slot.OPEN
        return when (Math.floorMod(question.id.hashCode(), 5)) {
            0 -> Slot.HOME_DAILY
            1 -> Slot.DAILY
            2 -> Slot.BRAIN_WORKOUT
            3 -> Slot.WEEKLY
            else -> Slot.OPEN
        }
    }

    /**
     * @param picked the questions for this session, never more than [count].
     * @param released ids to drop from the usage history because their pool just started a new
     *   cycle. The caller removes these and then records [picked].
     */
    data class Result(val picked: List<QuestionRef>, val released: Set<String>)

    fun pick(
        eligible: List<QuestionRef>,
        count: Int,
        slot: Slot,
        used: Set<String>,
        locked: Set<String> = emptySet(),
        random: Random = Random.Default,
    ): Result {
        if (count <= 0) return Result(emptyList(), emptySet())
        val pool = eligible.distinctBy { it.id }.filter { it.id !in locked }
        val (unused, alreadyUsed) = pool.partition { it.id !in used }
        // Shuffle first, then a stable sort brings this slot's own questions to the front.
        val ordered = unused.shuffled(random).sortedBy { if (preferredSlot(it) == slot) 0 else 1 }
        if (ordered.size >= count) return Result(ordered.take(count), emptySet())

        // Every eligible question has now been used: start this pool's next cycle and fill the
        // rest from it, never repeating a question inside the same session.
        val refill = alreadyUsed.shuffled(random).take(count - ordered.size)
        return Result(ordered + refill, alreadyUsed.mapTo(HashSet()) { it.id })
    }
}
