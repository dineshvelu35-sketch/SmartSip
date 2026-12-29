package com.smartsip.dailygk.domain.quiz

import kotlin.random.Random

/** Just what selection needs; full questions are loaded only for the ones picked. */
data class QuestionRef(val id: String, val categoryId: String, val type: String, val difficulty: String)

/**
 * Selection rules behind "a question is never asked twice".
 *
 * - Every question goes into one usage history the moment it is handed to a quiz, whatever the
 *   mode, and is never picked again while it is in there.
 * - When the questions a quiz can use run short, the quiz is simply shorter. When none are left
 *   the quiz says so and the person decides whether to go through that set again; nothing is
 *   recycled behind their back.
 * - Difficulty pools never mix: callers pass a pool already filtered to one difficulty.
 * - Each Intermediate question has a preferred [Slot], so the daily quizzes and free play draw
 *   from different parts of the bank first.
 */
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
     * @param picked never-asked questions for this session, at most [count].
     * @param usedUp true when the pool has questions but every one of them has been asked.
     */
    data class Result(val picked: List<QuestionRef>, val usedUp: Boolean)

    fun pick(eligible: List<QuestionRef>, count: Int, slot: Slot, used: Set<String>, random: Random = Random.Default): Result {
        val pool = eligible.distinctBy { it.id }
        val unused = pool.filter { it.id !in used }
        // Shuffle first, then a stable sort brings this slot's own questions to the front.
        val ordered = unused.shuffled(random).sortedBy { if (preferredSlot(it) == slot) 0 else 1 }
        return Result(ordered.take(count.coerceAtLeast(0)), usedUp = pool.isNotEmpty() && unused.isEmpty())
    }
}
