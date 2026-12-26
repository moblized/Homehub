package com.moblized.homehub.supplements

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The supplements, their schedules and what was taken. Everything is held in [state] and each change
 * is written to SQLite as it's made. Use it from the main thread.
 */
class PlannerStore(context: Context, databaseName: String? = "homehub.db") {
    private val db = Database(context, databaseName).writableDatabase
    private val prefs = context.getSharedPreferences("planner", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<PlannerState> = _state.asStateFlow()

    /** Called after every change, so reminders can follow. */
    var onChange: () -> Unit = {}

    /**
     * Adds [supplement] (id 0) or updates it. [slots], [days] and [amount] apply from [today] on.
     * Returns its id.
     */
    fun save(supplement: Supplement, slots: Set<Slot>, days: Set<DayOfWeek>, amount: Double, today: LocalDate): Long {
        val old = _state.value.supplements.firstOrNull { it.id == supplement.id }
        val schedule = Schedule(today, slots, days, amount)
        val schedules = old?.schedules.orEmpty().let { list ->
            if (list.lastOrNull()?.copy(from = today) == schedule) list else list.filter { it.from.isBefore(today) } + schedule
        }
        var id = supplement.id
        transaction {
            val row = ContentValues().apply {
                put("name", supplement.name)
                put("strength", supplement.strength)
                put("form", supplement.form.name)
                put("with_food", if (supplement.withFood) 1 else 0)
                put("note", supplement.note)
                put("stock", supplement.stock)
                put("color", supplement.color)
            }
            if (old == null) {
                id = db.insertOrThrow("supplements", null, row)
            } else {
                db.update("supplements", row, "id = ?", arrayOf(id.toString()))
            }
            writeSchedules(id, schedules)
        }
        val saved = supplement.copy(id = id, schedules = schedules, archived = false)
        update { s ->
            s.copy(supplements = if (old == null) s.supplements + saved else s.supplements.map { if (it.id == id) saved else it })
        }
        return id
    }

    /** Takes it off the plan from [today] on. Past days keep showing it. */
    fun delete(id: Long, today: LocalDate) {
        val old = _state.value.supplements.firstOrNull { it.id == id } ?: return
        val schedules = old.schedules.filter { it.from.isBefore(today) } + Schedule(today, emptySet(), emptySet(), 0.0)
        transaction {
            db.update("supplements", ContentValues().apply { put("archived", 1) }, "id = ?", arrayOf(id.toString()))
            writeSchedules(id, schedules)
        }
        update { s ->
            s.copy(supplements = s.supplements.map { if (it.id == id) it.copy(archived = true, schedules = schedules) else it })
        }
    }

    /** Marks [doses] of [date] as taken, or not taken, and moves the stock to match. */
    fun setTaken(date: LocalDate, doses: List<Dose>, taken: Boolean, at: Long = System.currentTimeMillis()) {
        var next = _state.value
        transaction {
            for (dose in doses) {
                val supplement = next.supplements.firstOrNull { it.id == dose.supplement.id } ?: continue
                val existing = next.taken.firstOrNull { it.supplementId == supplement.id && it.date == date && it.slot == dose.slot }
                if (taken == (existing != null)) continue
                val stock: Double?
                if (existing == null) {
                    val used = minOf(supplement.stock ?: 0.0, dose.amount)
                    val entry = Taken(supplement.id, date, dose.slot, dose.amount, at, used)
                    stock = supplement.stock?.minus(used)
                    db.insertOrThrow("taken", null, ContentValues().apply {
                        put("supplement_id", entry.supplementId)
                        put("date", date.toString())
                        put("slot", entry.slot.name)
                        put("amount", entry.amount)
                        put("at", entry.at)
                        put("from_stock", entry.fromStock)
                    })
                    next = next.copy(taken = next.taken + entry)
                } else {
                    stock = supplement.stock?.plus(existing.fromStock)
                    db.delete(
                        "taken", "supplement_id = ? AND date = ? AND slot = ?",
                        arrayOf(supplement.id.toString(), date.toString(), dose.slot.name),
                    )
                    next = next.copy(taken = next.taken - existing)
                }
                if (stock != supplement.stock) {
                    db.update("supplements", ContentValues().apply { put("stock", stock) }, "id = ?", arrayOf(supplement.id.toString()))
                    next = next.copy(supplements = next.supplements.map { if (it.id == supplement.id) it.copy(stock = stock) else it })
                }
            }
        }
        update { next }
    }

    fun setTime(slot: Slot, minutes: Int) {
        prefs.edit().putInt("time_${slot.name}", minutes).apply()
        update { it.copy(times = ReminderTimes(it.times.minutes + (slot to minutes))) }
    }

    fun setRemindersOn(on: Boolean) {
        prefs.edit().putBoolean("reminders_on", on).apply()
        update { it.copy(remindersOn = on) }
    }

    private fun update(change: (PlannerState) -> PlannerState) {
        _state.value = change(_state.value)
        onChange()
    }

    private fun writeSchedules(id: Long, schedules: List<Schedule>) {
        db.delete("schedules", "supplement_id = ?", arrayOf(id.toString()))
        for (s in schedules) {
            db.insertOrThrow("schedules", null, ContentValues().apply {
                put("supplement_id", id)
                put("from_date", s.from.toString())
                put("slots", s.slots.sorted().joinToString(",") { it.name })
                put("days", s.days.sorted().joinToString(",") { it.name })
                put("amount", s.amount)
            })
        }
    }

    private inline fun transaction(block: () -> Unit) {
        db.beginTransaction()
        try {
            block()
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun load(): PlannerState {
        val schedules = query("SELECT supplement_id, from_date, slots, days, amount FROM schedules ORDER BY from_date") {
            it.getLong(0) to Schedule(
                from = LocalDate.parse(it.getString(1)),
                slots = it.getString(2).names().map(Slot::valueOf).toSet(),
                days = it.getString(3).names().map(DayOfWeek::valueOf).toSet(),
                amount = it.getDouble(4),
            )
        }.groupBy({ it.first }, { it.second })
        val supplements = query("SELECT id, name, strength, form, with_food, note, stock, color, archived FROM supplements ORDER BY id") {
            Supplement(
                id = it.getLong(0),
                name = it.getString(1),
                strength = it.getString(2),
                form = Form.valueOf(it.getString(3)),
                withFood = it.getInt(4) == 1,
                note = it.getString(5),
                stock = if (it.isNull(6)) null else it.getDouble(6),
                color = it.getInt(7),
                schedules = schedules[it.getLong(0)].orEmpty(),
                archived = it.getInt(8) == 1,
            )
        }
        val taken = query("SELECT supplement_id, date, slot, amount, at, from_stock FROM taken ORDER BY at") {
            Taken(
                it.getLong(0), LocalDate.parse(it.getString(1)), Slot.valueOf(it.getString(2)),
                it.getDouble(3), it.getLong(4), it.getDouble(5),
            )
        }
        val times = Slot.entries.filter { prefs.contains("time_${it.name}") }
            .associateWith { prefs.getInt("time_${it.name}", it.defaultMinutes) }
        return PlannerState(supplements, taken, ReminderTimes(times), prefs.getBoolean("reminders_on", true))
    }

    private fun String.names(): List<String> = split(',').filter { it.isNotEmpty() }

    private fun <T> query(sql: String, read: (Cursor) -> T): List<T> =
        db.rawQuery(sql, null).use { c -> buildList { while (c.moveToNext()) add(read(c)) } }

    private class Database(context: Context, name: String?) : SQLiteOpenHelper(context, name, null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """CREATE TABLE supplements (
                    id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, strength TEXT NOT NULL, form TEXT NOT NULL,
                    with_food INTEGER NOT NULL, note TEXT NOT NULL, stock REAL, color INTEGER NOT NULL,
                    archived INTEGER NOT NULL DEFAULT 0)""",
            )
            db.execSQL(
                """CREATE TABLE schedules (
                    supplement_id INTEGER NOT NULL, from_date TEXT NOT NULL, slots TEXT NOT NULL, days TEXT NOT NULL,
                    amount REAL NOT NULL, PRIMARY KEY (supplement_id, from_date))""",
            )
            db.execSQL(
                """CREATE TABLE taken (
                    supplement_id INTEGER NOT NULL, date TEXT NOT NULL, slot TEXT NOT NULL, amount REAL NOT NULL,
                    at INTEGER NOT NULL, from_stock REAL NOT NULL, PRIMARY KEY (supplement_id, date, slot))""",
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
}
