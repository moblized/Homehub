package com.moblized.homehub.supplements

import java.time.DayOfWeek
import java.time.LocalDate

/** The four times of day a supplement can be taken. The clock time of each is in [ReminderTimes]. */
enum class Slot(val label: String, val defaultMinutes: Int) {
    MORNING("Morning", 8 * 60),
    MIDDAY("Midday", 12 * 60 + 30),
    EVENING("Evening", 18 * 60),
    BEDTIME("Bedtime", 22 * 60),
}

enum class Form(val label: String, val one: String, val many: String) {
    CAPSULE("Capsule", "capsule", "capsules"),
    TABLET("Tablet", "tablet", "tablets"),
    SOFTGEL("Softgel", "softgel", "softgels"),
    GUMMY("Gummy", "gummy", "gummies"),
    SCOOP("Powder", "scoop", "scoops"),
    DROPS("Drops", "drop", "drops"),
}

/**
 * What to take from [from] on, until a later schedule replaces it. Keeping the old ones means
 * changing a supplement today doesn't rewrite what was due last week.
 * No [slots] or no [days] means it's paused.
 */
data class Schedule(
    val from: LocalDate,
    val slots: Set<Slot>,
    val days: Set<DayOfWeek>,
    val amount: Double,
) {
    val paused: Boolean get() = slots.isEmpty() || days.isEmpty()
}

data class Supplement(
    val id: Long,
    val name: String,
    /** As printed on the bottle, such as "5,000 IU". */
    val strength: String = "",
    val form: Form = Form.CAPSULE,
    val withFood: Boolean = false,
    val note: String = "",
    /** How many are left, or null when not counted. */
    val stock: Double? = null,
    val color: Int = 0,
    /** Oldest first. */
    val schedules: List<Schedule> = emptyList(),
    /** Deleted: kept only so past days still show it. */
    val archived: Boolean = false,
) {
    fun scheduleOn(date: LocalDate): Schedule? = schedules.lastOrNull { !it.from.isAfter(date) }

    val current: Schedule? get() = schedules.lastOrNull()
}

/** One dose that was taken. */
data class Taken(
    val supplementId: Long,
    val date: LocalDate,
    val slot: Slot,
    val amount: Double,
    val at: Long,
    /** How much came off the stock, so undoing puts back exactly that. */
    val fromStock: Double,
)

/** Minutes after midnight for each slot. */
data class ReminderTimes(val minutes: Map<Slot, Int> = emptyMap()) {
    operator fun get(slot: Slot): Int = minutes[slot] ?: slot.defaultMinutes
}

data class PlannerState(
    val supplements: List<Supplement> = emptyList(),
    val taken: List<Taken> = emptyList(),
    val times: ReminderTimes = ReminderTimes(),
    val remindersOn: Boolean = true,
) {
    val active: List<Supplement> get() = supplements.filter { !it.archived }
}
