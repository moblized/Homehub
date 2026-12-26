package com.moblized.homehub

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.moblized.homehub.supplements.Form
import com.moblized.homehub.supplements.Plan
import com.moblized.homehub.supplements.PlannerState
import com.moblized.homehub.supplements.ReminderTimes
import com.moblized.homehub.supplements.Schedule
import com.moblized.homehub.supplements.Slot
import com.moblized.homehub.supplements.Supplement
import com.moblized.homehub.supplements.Taken
import com.moblized.homehub.ui.EditScreen
import com.moblized.homehub.ui.HomeHubTheme
import com.moblized.homehub.ui.MainScreen
import com.moblized.homehub.ui.RemindersScreen
import com.moblized.homehub.ui.SupplementsScreen
import com.moblized.homehub.ui.Tab
import com.moblized.homehub.ui.TodayScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate

/** Renders the screens with made-up supplements so the look can be checked without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 1, 15)
    private val start = today.minusDays(5)

    private fun supplement(
        id: Long, name: String, strength: String, form: Form, slots: Set<Slot>, stock: Double?,
        withFood: Boolean = false, amount: Double = 1.0, days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    ) = Supplement(id, name, strength, form, withFood, "", stock, (id - 1).toInt(), listOf(Schedule(start, slots, days, amount)))

    private val sample: PlannerState = run {
        val supplements = listOf(
            supplement(1, "Sample D", "10 mcg", Form.SOFTGEL, setOf(Slot.MORNING), 74.0, withFood = true),
            supplement(2, "Sample multivitamin", "", Form.TABLET, setOf(Slot.MORNING), 41.0, withFood = true),
            supplement(3, "Sample gummy", "", Form.GUMMY, setOf(Slot.MIDDAY), null, amount = 2.0),
            supplement(4, "Sample powder", "5 g", Form.SCOOP, setOf(Slot.MIDDAY), null, days = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
            supplement(5, "Sample magnesium", "100 mg", Form.CAPSULE, setOf(Slot.BEDTIME), 5.0, amount = 2.0),
            supplement(6, "Sample drops", "", Form.DROPS, setOf(Slot.BEDTIME), null, amount = 3.0),
        )
        var state = PlannerState(supplements)
        for (back in 1L..5L) {
            val day = today.minusDays(back)
            val doses = Plan.doses(state, day).let { if (back == 4L) it.dropLast(2) else it }
            state = state.copy(taken = state.taken + doses.map { Taken(it.supplement.id, day, it.slot, it.amount, 0, 0.0) })
        }
        state.copy(
            taken = state.taken + Plan.doses(state, today).take(3).map { Taken(it.supplement.id, today, it.slot, it.amount, 0, 0.0) },
        )
    }

    private fun shoot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { HomeHubTheme(dark, content) }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Composable
    private fun Today(state: PlannerState) = MainScreen(state, Tab.TODAY, {}, {}) {
        TodayScreen(state, today, today, {}, { _, _, _ -> }, {}, {}, it)
    }

    @Test fun today() = shoot("today") { Today(sample) }

    @Test fun todayDark() = shoot("today-dark", dark = true) { Today(sample) }

    @Test fun todayEmpty() = shoot("today-empty") { Today(PlannerState()) }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun todaySmallLargeText() = shoot("today-small-large-text") {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) { Today(sample) }
    }

    @Test fun supplements() = shoot("supplements") {
        MainScreen(sample, Tab.SUPPLEMENTS, {}, {}) { SupplementsScreen(sample, today, {}, {}, it) }
    }

    @Test
    @Config(qualifiers = "w412dp-h1500dp-xhdpi")
    fun add() = shoot("add") { EditScreen(null, 0, ReminderTimes(), {}, { _, _, _, _ -> }, {}) }

    @Test
    @Config(qualifiers = "w412dp-h1500dp-xhdpi")
    fun editDark() = shoot("edit-dark", dark = true) {
        EditScreen(sample.supplements[4], 0, ReminderTimes(), {}, { _, _, _, _ -> }, {})
    }

    @Test fun reminders() = shoot("reminders") {
        MainScreen(sample, Tab.REMINDERS, {}, {}) { RemindersScreen(sample, {}, { _, _ -> }, it) }
    }
}
