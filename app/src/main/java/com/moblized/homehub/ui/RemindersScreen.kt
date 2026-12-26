package com.moblized.homehub.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.moblized.homehub.supplements.PlannerState
import com.moblized.homehub.supplements.Reminders
import com.moblized.homehub.supplements.Slot

@Composable
fun RemindersScreen(state: PlannerState, onRemindersOn: (Boolean) -> Unit, onTime: (Slot, Int) -> Unit, contentPadding: PaddingValues) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Reminders.canNotify(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = Reminders.canNotify(context) }
    var picking by rememberSaveable { mutableStateOf<Slot?>(null) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(contentPadding).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Reminders", Modifier.padding(start = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.headlineLarge)
        if (state.remindersOn && !allowed) AllowNotifications { allowed = Reminders.canNotify(context) }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(
                Modifier.fillMaxWidth().toggleable(state.remindersOn, role = Role.Switch, onValueChange = onRemindersOn)
                    .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Remind me to take supplements", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(state.remindersOn, null)
            }
        }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(vertical = 4.dp)) {
                for (slot in Slot.entries) {
                    Row(
                        Modifier.fillMaxWidth().clickable(onClickLabel = "Change time") { picking = slot }
                            .heightIn(min = 60.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(slotIcon(slot), null, Modifier.size(24.dp), slotColor(slot))
                        Text(slot.label, Modifier.weight(1f).padding(start = 14.dp), style = MaterialTheme.typography.titleMedium)
                        Text(clock(state.times[slot]), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Text(
            "You get one notification for each time of day, and only if something is still left to take.",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    picking?.let { slot ->
        TimeDialog(slot, state.times[slot], onDismiss = { picking = null }) { onTime(slot, it); picking = null }
    }
}

@Composable
private fun AllowNotifications(onResult: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun openSettings() = context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // After two refusals Android stops asking, so settings is the only way left.
        if (!granted && activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false) openSettings()
        onResult()
    }
    val (container, content) = warningColors()
    Surface(shape = MaterialTheme.shapes.large, color = container, contentColor = content) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Notifications are off for HomeHub", style = MaterialTheme.typography.titleMedium)
            Text("Reminders can't show up until you allow them.", Modifier.padding(top = 4.dp, bottom = 12.dp))
            Button(onClick = {
                if (Build.VERSION.SDK_INT >= 33) request.launch(Manifest.permission.POST_NOTIFICATIONS) else openSettings()
            }) { Text("Allow notifications") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(slot: Slot, minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val picker = rememberTimePickerState(minutes / 60, minutes % 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${slot.label} time") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(picker) } },
        confirmButton = { TextButton(onClick = { onPick(picker.hour * 60 + picker.minute) }) { Text("Set") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
