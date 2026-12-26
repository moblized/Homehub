package com.moblized.homehub

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moblized.homehub.supplements.Plan
import com.moblized.homehub.supplements.PlannerStore
import com.moblized.homehub.supplements.ReminderReceiver
import com.moblized.homehub.supplements.Reminders
import com.moblized.homehub.supplements.Slot
import com.moblized.homehub.supplements.Supplement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate

/** Saving to the database, and the reminder from alarm to notification button. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerTest {
    private val app = ApplicationProvider.getApplicationContext<HomeHubApp>()
    private val today = LocalDate.now()
    private val everyDay = DayOfWeek.entries.toSet()
    private val notifications = app.getSystemService(NotificationManager::class.java)

    @Before
    fun allowNotifications() = shadowOf(app as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    /** Robolectric doesn't deliver a broadcast to a receiver with no intent filter, so hand it over directly. */
    private fun PendingIntent.deliver() {
        val intent = shadowOf(this).savedIntent
        assertEquals(ReminderReceiver::class.java.name, intent.component!!.className)
        ReminderReceiver().onReceive(app, intent)
    }

    private fun PlannerStore.add(name: String, slots: Set<Slot>, stock: Double? = null, amount: Double = 1.0) =
        save(Supplement(0, name, stock = stock), slots, everyDay, amount, today)

    private fun stockOf(store: PlannerStore, id: Long) = store.state.value.supplements.first { it.id == id }.stock

    @Test
    fun `everything is still there after a restart`() {
        val store = PlannerStore(app as Context, "restart.db")
        val id = store.add("Zinc", setOf(Slot.MORNING, Slot.BEDTIME), stock = 30.0)
        store.add("Iron", setOf(Slot.EVENING))
        store.setTaken(today, Plan.doses(store.state.value, today).take(1), true)
        store.setTime(Slot.MORNING, 7 * 60)
        store.delete(id, today)
        assertEquals(store.state.value, PlannerStore(app, "restart.db").state.value)
    }

    @Test
    fun `taking and undoing moves the stock back exactly`() {
        val store = PlannerStore(app, "stock.db")
        val id = store.add("Omega-3", setOf(Slot.MORNING), stock = 1.0, amount = 2.0)
        store.setTaken(today, Plan.doses(store.state.value, today), true)
        assertEquals(0.0, stockOf(store, id))
        store.setTaken(today, Plan.doses(store.state.value, today), true)
        assertEquals(1, store.state.value.taken.size)
        store.setTaken(today, Plan.doses(store.state.value, today), false)
        assertEquals(1.0, stockOf(store, id))
    }

    @Test
    fun `deleting keeps past days`() {
        val store = PlannerStore(app, "delete.db")
        val id = store.save(Supplement(0, "Zinc"), setOf(Slot.MORNING), everyDay, 1.0, today.minusDays(2))
        store.delete(id, today)
        assertEquals(1, Plan.doses(store.state.value, today.minusDays(1)).size)
        assertEquals(0, Plan.doses(store.state.value, today).size)
    }

    @Test
    fun `alarm posts a notification and its button marks everything taken`() {
        val store = app.planner
        store.add("Zinc", setOf(Slot.MORNING))
        store.add("Vitamin C", setOf(Slot.MORNING))
        assertNotNull(shadowOf(app.getSystemService(AlarmManager::class.java)).peekNextScheduledAlarm())

        Reminders.check(app, store.state.value, today.atTime(7, 59))
        assertEquals(0, notifications.activeNotifications.size)
        Reminders.check(app, store.state.value, today.atTime(8, 0))
        val shown = notifications.activeNotifications.single().notification
        assertEquals("Zinc, Vitamin C", shown.extras.getCharSequence("android.text").toString())
        assertEquals("Took all 2", shown.actions[0].title.toString())

        shown.actions[0].actionIntent.deliver()
        assertTrue(Plan.progress(store.state.value, today).complete)
        assertEquals(0, notifications.activeNotifications.size)
    }

    @Test
    fun `ticking the last one in the app clears the notification`() {
        val store = app.planner
        store.add("Zinc", setOf(Slot.EVENING))
        Reminders.post(app, store.state.value, today, Slot.EVENING)
        assertEquals(1, notifications.activeNotifications.size)
        store.setTaken(today, Plan.doses(store.state.value, today), true)
        assertEquals(0, notifications.activeNotifications.size)
    }

    @Test
    fun `snooze brings it back later`() {
        val store = app.planner
        store.add("Zinc", setOf(Slot.EVENING))
        Reminders.post(app, store.state.value, today, Slot.EVENING)
        notifications.activeNotifications.single().notification.actions[1].actionIntent.deliver()
        assertEquals(0, notifications.activeNotifications.size)
        val alarm = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
            .first { shadowOf(it.operation).savedIntent.action == Reminders.ACTION_SNOOZED }
        alarm.operation!!.deliver()
        assertEquals(1, notifications.activeNotifications.size)
    }

    @Test
    fun `a reminder missed while the phone was off shows up after a restart, unless it's old`() {
        val store = app.planner
        store.add("Zinc", setOf(Slot.MORNING))
        Reminders.check(app, store.state.value, today.atTime(7, 0))
        Reminders.check(app, store.state.value, today.atTime(9, 0))
        assertEquals(1, notifications.activeNotifications.size)
        notifications.cancelAll()
        Reminders.check(app, store.state.value, today.plusDays(1).atTime(7, 0))
        Reminders.check(app, store.state.value, today.plusDays(1).atTime(15, 0))
        assertEquals(0, notifications.activeNotifications.size)
    }
}
