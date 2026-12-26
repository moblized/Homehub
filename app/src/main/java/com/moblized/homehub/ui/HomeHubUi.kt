package com.moblized.homehub.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moblized.homehub.R
import com.moblized.homehub.supplements.PlannerState
import com.moblized.homehub.supplements.PlannerStore
import com.moblized.homehub.supplements.Reminders
import java.time.LocalDate

enum class Tab(val label: String, val icon: Int) {
    TODAY("Today", R.drawable.ic_today),
    SUPPLEMENTS("Supplements", R.drawable.ic_pill),
    REMINDERS("Reminders", R.drawable.ic_bell),
}

private const val NOT_EDITING = -1L
private const val NEW = 0L

@Composable
fun HomeHubUi(planner: PlannerStore) = HomeHubTheme {
    val state by planner.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var editing by rememberSaveable { mutableLongStateOf(NOT_EDITING) }
    var todayText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var selectedText by rememberSaveable { mutableStateOf(todayText) }
    // Left open overnight, the app moves on to the new day when it's next looked at.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = LocalDate.now().toString()
        if (now != todayText) {
            todayText = now
            selectedText = now
        }
    }
    val today = LocalDate.parse(todayText)
    val context = LocalContext.current
    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    if (editing != NOT_EDITING) {
        BackHandler { editing = NOT_EDITING }
        val supplement = state.supplements.firstOrNull { it.id == editing }
        EditScreen(
            supplement = supplement,
            nextColor = state.supplements.size,
            times = state.times,
            onBack = { editing = NOT_EDITING },
            onSave = { s, slots, days, amount ->
                planner.save(s, slots, days, amount, LocalDate.now())
                // The first supplement is when reminders start to matter. After that, the Reminders tab offers it.
                if (Build.VERSION.SDK_INT >= 33 && planner.state.value.supplements.size == 1 && !Reminders.canNotify(context)) {
                    askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                editing = NOT_EDITING
            },
            onDelete = {
                planner.delete(it, LocalDate.now())
                editing = NOT_EDITING
            },
        )
        return@HomeHubTheme
    }

    BackHandler(enabled = tab != Tab.TODAY) { tab = Tab.TODAY }
    MainScreen(state, tab, onTab = { tab = it }, onAdd = { editing = NEW }) { padding ->
        when (tab) {
            Tab.TODAY -> TodayScreen(
                state = state,
                today = today,
                selected = LocalDate.parse(selectedText),
                onSelect = { selectedText = it.toString() },
                onTaken = { date, doses, taken -> planner.setTaken(date, doses, taken) },
                onAdd = { editing = NEW },
                onOpen = { editing = it },
                contentPadding = padding,
            )
            Tab.SUPPLEMENTS -> SupplementsScreen(state, today, onOpen = { editing = it }, onAdd = { editing = NEW }, contentPadding = padding)
            Tab.REMINDERS -> RemindersScreen(state, planner::setRemindersOn, planner::setTime, contentPadding = padding)
        }
    }
}

@Composable
fun MainScreen(
    state: PlannerState,
    tab: Tab,
    onTab: (Tab) -> Unit,
    onAdd: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                for (t in Tab.entries) {
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { onTab(t) },
                        icon = { AppIcon(t.icon, null) },
                        label = { Text(t.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab == Tab.SUPPLEMENTS && state.active.isNotEmpty()) {
                FloatingActionButton(
                    onClick = onAdd,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) { AppIcon(R.drawable.ic_add, "Add a supplement") }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        content = content,
    )
}
