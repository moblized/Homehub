package com.moblized.homehub

import com.moblized.homehub.supplements.Dose
import com.moblized.homehub.supplements.Plan
import com.moblized.homehub.supplements.PlannerState
import com.moblized.homehub.supplements.ReminderTimes
import com.moblized.homehub.supplements.Schedule
import com.moblized.homehub.supplements.Slot
import com.moblized.homehub.supplements.Supplement
import com.moblized.homehub.supplements.Taken
import com.moblized.homehub.supplements.formatAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PlanTest {
    private val monday = LocalDate.of(2026, 1, 5)
    private val everyDay = DayOfWeek.entries.toSet()

    private fun supplement(id: Long, slots: Set<Slot>, days: Set<DayOfWeek> = everyDay, stock: Double? = null, amount: Double = 1.0) =
        Supplement(id, "S$id", stock = stock, schedules = listOf(Schedule(monday, slots, days, amount)))

    private fun taken(id: Long, date: LocalDate, slot: Slot) = Taken(id, date, slot, 1.0, 0, 0.0)

    @Test
    fun `doses follow the schedule's days and times`() {
        val state = PlannerState(
            listOf(
                supplement(1, setOf(Slot.BEDTIME, Slot.MORNING)),
                supplement(2, setOf(Slot.MORNING), setOf(DayOfWeek.TUESDAY)),
            ),
        )
        assertEquals(listOf(1L to Slot.MORNING, 1L to Slot.BEDTIME), Plan.doses(state, monday).map { it.supplement.id to it.slot })
        assertEquals(3, Plan.doses(state, monday.plusDays(1)).size)
        assertEquals(emptyList<Dose>(), Plan.doses(state, monday.minusDays(1)))
    }

    @Test
    fun `changing the schedule leaves past days alone`() {
        val s = supplement(1, setOf(Slot.MORNING)).let {
            it.copy(schedules = it.schedules + Schedule(monday.plusDays(3), setOf(Slot.EVENING), everyDay, 2.0))
        }
        val state = PlannerState(listOf(s))
        assertEquals(Slot.MORNING, Plan.doses(state, monday.plusDays(2)).single().slot)
        assertEquals(Slot.EVENING, Plan.doses(state, monday.plusDays(3)).single().slot)
    }

    @Test
    fun `streak skips days with nothing due and an unfinished today`() {
        val s = supplement(1, setOf(Slot.MORNING), setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        val both = PlannerState(listOf(s), listOf(taken(1, monday, Slot.MORNING), taken(1, monday.plusDays(2), Slot.MORNING)))
        assertEquals(2, Plan.streak(both, monday.plusDays(4)))
        assertEquals(0, Plan.streak(both, monday.plusDays(7)))
    }

    @Test
    fun `days left counts only days it is due`() {
        val daily = supplement(1, setOf(Slot.MORNING, Slot.EVENING), stock = 5.0)
        assertEquals(2, Plan.daysLeft(PlannerState(listOf(daily)), daily, monday))
        // This morning's is already gone from the stock, so 5 covers tonight and two more days.
        assertEquals(3, Plan.daysLeft(PlannerState(listOf(daily), listOf(taken(1, monday, Slot.MORNING))), daily, monday))
        val weekly = supplement(2, setOf(Slot.MORNING), setOf(DayOfWeek.MONDAY), stock = 2.0)
        assertEquals(14, Plan.daysLeft(PlannerState(listOf(weekly)), weekly, monday))
        val uncounted = supplement(3, setOf(Slot.MORNING))
        assertNull(Plan.daysLeft(PlannerState(listOf(uncounted)), uncounted, monday))
    }

    @Test
    fun `next reminder is the next untaken slot`() {
        val state = PlannerState(listOf(supplement(1, setOf(Slot.MORNING, Slot.EVENING))))
        assertEquals(monday.atTime(8, 0), Plan.next(state, monday.atTime(7, 0))!!.at)
        assertEquals(monday.atTime(18, 0), Plan.next(state, monday.atTime(8, 0))!!.at)
        val eveningDone = state.copy(taken = listOf(taken(1, monday, Slot.EVENING)))
        assertEquals(monday.plusDays(1).atTime(8, 0), Plan.next(eveningDone, monday.atTime(9, 0))!!.at)
        assertNull(Plan.next(PlannerState(), monday.atTime(9, 0)))
    }

    @Test
    fun `slots at the same time are all due together`() {
        val state = PlannerState(
            listOf(supplement(1, setOf(Slot.MORNING, Slot.MIDDAY))),
            times = ReminderTimes(mapOf(Slot.MIDDAY to 8 * 60)),
        )
        assertEquals(listOf(Slot.MORNING, Slot.MIDDAY), Plan.due(state, monday.atTime(7, 0), monday.atTime(8, 0)).map { it.slot })
        assertEquals(0, Plan.due(state, monday.atTime(8, 0), monday.atTime(9, 0)).size)
    }

    @Test
    fun `bedtime after midnight belongs to the day before`() {
        val state = PlannerState(listOf(supplement(1, setOf(Slot.BEDTIME))), times = ReminderTimes(mapOf(Slot.BEDTIME to 30)))
        val next = Plan.next(state, monday.plusDays(1).atTime(0, 10))!!
        assertEquals(monday, next.date)
        assertEquals(monday.plusDays(1).atTime(0, 30), next.at)
    }

    @Test
    fun `amounts drop needless decimals`() {
        assertEquals(listOf("1", "0.5", "1.25", "0.05"), listOf(1.0, 0.5, 1.25, 0.05).map(::formatAmount))
    }
}
