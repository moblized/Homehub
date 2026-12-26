package com.moblized.homehub.supplements

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

/** A dose on a given day: due, taken, or both. */
data class Dose(val supplement: Supplement, val slot: Slot, val amount: Double, val taken: Taken?)

data class DayProgress(val done: Int, val total: Int) {
    val complete: Boolean get() = total > 0 && done == total
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
}

data class Reminder(val date: LocalDate, val slot: Slot, val at: LocalDateTime)

/** Everything worked out from the schedules: what's due, streaks, stock and reminder times. */
object Plan {
    const val LOW_STOCK_DAYS = 7

    /** A bedtime set for after midnight still belongs to the day before. */
    private const val LATE_NIGHT_ENDS = 4 * 60

    /** Doses due on [date], plus any taken that day that are no longer on the schedule. */
    fun doses(state: PlannerState, date: LocalDate): List<Dose> {
        val taken = state.taken.filter { it.date == date }.associateBy { it.supplementId to it.slot }
        return state.supplements.flatMap { s ->
            val schedule = s.scheduleOn(date)
            Slot.entries.mapNotNull { slot ->
                val log = taken[s.id to slot]
                val due = schedule != null && slot in schedule.slots && date.dayOfWeek in schedule.days
                when {
                    log != null -> Dose(s, slot, log.amount, log)
                    due -> Dose(s, slot, schedule!!.amount, null)
                    else -> null
                }
            }
        }.sortedBy { it.slot }
    }

    fun progress(state: PlannerState, date: LocalDate): DayProgress =
        doses(state, date).let { d -> DayProgress(d.count { it.taken != null }, d.size) }

    /** Days in a row with everything taken. Days with nothing due don't break it, and neither does an unfinished today. */
    fun streak(state: PlannerState, today: LocalDate): Int {
        val first = state.supplements.flatMap { it.schedules }.minOfOrNull { it.from } ?: return 0
        var count = if (progress(state, today).complete) 1 else 0
        var day = today.minusDays(1)
        while (!day.isBefore(first)) {
            val p = progress(state, day)
            if (p.total > 0 && !p.complete) break
            if (p.complete) count++
            day = day.minusDays(1)
        }
        return count
    }

    /** Whole days the stock still covers, counting what's left to take today. Null when it isn't counted or isn't due. */
    fun daysLeft(state: PlannerState, supplement: Supplement, today: LocalDate): Int? {
        var left = supplement.stock ?: return null
        val schedule = supplement.current ?: return null
        if (schedule.paused || schedule.amount <= 0) return null
        val takenToday = state.taken.filter { it.supplementId == supplement.id && it.date == today }.map { it.slot }.toSet()
        for (offset in 0..365) {
            val day = today.plusDays(offset.toLong())
            if (day.dayOfWeek in schedule.days) {
                val slots = if (offset == 0) schedule.slots - takenToday else schedule.slots
                left -= slots.size * schedule.amount
                if (left < 0) return offset
            }
        }
        return 365
    }

    fun lowStock(state: PlannerState, today: LocalDate): List<Pair<Supplement, Int>> =
        state.active.mapNotNull { s -> daysLeft(state, s, today)?.takeIf { it <= LOW_STOCK_DAYS }?.let { s to it } }
            .sortedBy { it.second }

    fun timeOf(times: ReminderTimes, date: LocalDate, slot: Slot): LocalDateTime {
        val minutes = times[slot]
        val day = if (slot == Slot.BEDTIME && minutes < LATE_NIGHT_ENDS) date.plusDays(1) else date
        return day.atStartOfDay().plusMinutes(minutes.toLong())
    }

    private fun reminders(state: PlannerState, from: LocalDate, days: Int): List<Reminder> =
        (0 until days).flatMap { offset ->
            val date = from.plusDays(offset.toLong())
            doses(state, date).filter { it.taken == null }.map { it.slot }.distinct()
                .map { Reminder(date, it, timeOf(state.times, date, it)) }
        }.sortedBy { it.at }

    /** The next time something untaken comes due after [now]. */
    fun next(state: PlannerState, now: LocalDateTime): Reminder? =
        reminders(state, now.toLocalDate().minusDays(1), 9).firstOrNull { it.at.isAfter(now) }

    /** Untaken reminders that came due after [since], up to and including [now]. */
    fun due(state: PlannerState, since: LocalDateTime, now: LocalDateTime): List<Reminder> =
        reminders(state, since.toLocalDate().minusDays(1), 4).filter { it.at.isAfter(since) && !it.at.isAfter(now) }
}

fun formatAmount(value: Double): String {
    val hundredths = (value * 100).roundToInt()
    return when {
        hundredths % 100 == 0 -> (hundredths / 100).toString()
        hundredths % 10 == 0 -> "${hundredths / 100}.${hundredths % 100 / 10}"
        else -> "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
    }
}

fun Form.count(amount: Double): String = "${formatAmount(amount)} ${if (amount <= 1.0 && amount > 0) one else many}"
