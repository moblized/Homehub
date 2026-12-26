package com.moblized.homehub.supplements

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.moblized.homehub.HomeHubApp
import com.moblized.homehub.MainActivity
import com.moblized.homehub.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * One alarm is set at a time, for the next slot with something untaken. When it fires, the slot's
 * notification is posted and the next alarm is set.
 */
object Reminders {
    const val SNOOZE_MINUTES = 30L
    const val ACTION_DUE = "com.moblized.homehub.DUE"
    const val ACTION_TAKEN = "com.moblized.homehub.TAKEN"
    const val ACTION_SNOOZE = "com.moblized.homehub.SNOOZE"
    const val ACTION_SNOOZED = "com.moblized.homehub.SNOOZED"
    private const val CHANNEL = "supplements"
    private const val KEY_CHECKED = "last_checked"

    /** A reminder missed while the phone was off is still worth showing for this long. */
    private const val CATCH_UP_HOURS = 3L

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Posts what came due since the last check, then sets the next alarm. */
    fun check(context: Context, state: PlannerState, now: LocalDateTime = LocalDateTime.now()) {
        if (state.remindersOn) {
            val stored = prefs(context).getString(KEY_CHECKED, null)?.let(LocalDateTime::parse) ?: now
            val since = maxOf(minOf(stored, now), now.minusHours(CATCH_UP_HOURS))
            for (r in Plan.due(state, since, now)) post(context, state, r.date, r.slot)
        }
        markChecked(context, now)
        schedule(context, state, now)
    }

    /** After an edit in the app: move the alarm, and clear notifications for doses that are done. */
    fun stateChanged(context: Context, state: PlannerState, now: LocalDateTime = LocalDateTime.now()) {
        val manager = context.getSystemService(NotificationManager::class.java)
        for (shown in manager.activeNotifications) {
            val slot = Slot.entries.firstOrNull { notificationId(it) == shown.id } ?: continue
            val date = shown.tag?.let(LocalDate::parse) ?: continue
            if (!state.remindersOn || untaken(state, date, slot).isEmpty()) manager.cancel(shown.tag, shown.id)
        }
        markChecked(context, now)
        schedule(context, state, now)
    }

    private fun schedule(context: Context, state: PlannerState, now: LocalDateTime) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = broadcast(context, ACTION_DUE, null, null)
        val next = if (state.remindersOn) Plan.next(state, now) else null
        if (next == null) alarms.cancel(intent) else setAlarm(alarms, next.at, intent)
    }

    fun snooze(context: Context, date: LocalDate, slot: Slot, now: LocalDateTime = LocalDateTime.now()) {
        cancel(context, date, slot)
        setAlarm(
            context.getSystemService(AlarmManager::class.java),
            now.plusMinutes(SNOOZE_MINUTES),
            broadcast(context, ACTION_SNOOZED, date, slot),
        )
    }

    fun post(context: Context, state: PlannerState, date: LocalDate, slot: Slot) {
        val doses = untaken(state, date, slot)
        if (doses.isEmpty() || !state.remindersOn || !canNotify(context)) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Supplement reminders", NotificationManager.IMPORTANCE_HIGH),
        )
        val lines = doses.map { d ->
            listOfNotNull(
                "${d.supplement.name}, ${d.supplement.form.count(d.amount)}",
                "with food".takeIf { d.supplement.withFood },
            ).joinToString(" ")
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF1F5FA8.toInt())
            .setContentTitle("${slot.label} supplements")
            .setContentText(doses.joinToString(", ") { it.supplement.name })
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // What someone takes is private, so a locked phone only says that something is due.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, if (doses.size == 1) "Taken" else "Took all ${doses.size}", broadcast(context, ACTION_TAKEN, date, slot))
            .addAction(0, "Snooze $SNOOZE_MINUTES min", broadcast(context, ACTION_SNOOZE, date, slot))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(date.toString(), notificationId(slot), notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and posting.
        }
    }

    fun cancel(context: Context, date: LocalDate, slot: Slot) =
        NotificationManagerCompat.from(context).cancel(date.toString(), notificationId(slot))

    fun untaken(state: PlannerState, date: LocalDate, slot: Slot): List<Dose> =
        Plan.doses(state, date).filter { it.slot == slot && it.taken == null }

    private fun broadcast(context: Context, action: String, date: LocalDate?, slot: Slot?): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(action)
        if (date != null && slot != null) intent.putExtra("date", date.toString()).putExtra("slot", slot.name)
        // Slots need their own request codes, or they would share one set of extras.
        return PendingIntent.getBroadcast(
            context, slot?.let { it.ordinal + 1 } ?: 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun setAlarm(alarms: AlarmManager, at: LocalDateTime, intent: PendingIntent) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        }
    }

    private fun notificationId(slot: Slot) = 100 + slot.ordinal

    private fun prefs(context: Context) = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    private fun markChecked(context: Context, now: LocalDateTime) =
        prefs(context).edit().putString(KEY_CHECKED, now.toString()).apply()
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = (context.applicationContext as HomeHubApp).planner
        val date = intent.getStringExtra("date")?.let(LocalDate::parse)
        val slot = intent.getStringExtra("slot")?.let(Slot::valueOf)
        if (intent.action == Reminders.ACTION_DUE) {
            Reminders.check(context, store.state.value)
        } else if (date != null && slot != null) {
            when (intent.action) {
                Reminders.ACTION_TAKEN -> {
                    store.setTaken(date, Reminders.untaken(store.state.value, date, slot), taken = true)
                    Reminders.cancel(context, date, slot)
                }
                Reminders.ACTION_SNOOZE -> Reminders.snooze(context, date, slot)
                Reminders.ACTION_SNOOZED -> Reminders.post(context, store.state.value, date, slot)
            }
        }
    }
}

class RearmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.check(context, (context.applicationContext as HomeHubApp).planner.state.value)
    }
}
