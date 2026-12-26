package com.moblized.homehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.moblized.homehub.R
import com.moblized.homehub.supplements.Form
import com.moblized.homehub.supplements.ReminderTimes
import com.moblized.homehub.supplements.Slot
import com.moblized.homehub.supplements.Supplement
import com.moblized.homehub.supplements.count
import com.moblized.homehub.supplements.formatAmount
import java.time.DayOfWeek

/** Names to tap instead of typing. The dose is always the person's own to fill in. */
private val COMMON = listOf(
    "Multivitamin" to Form.TABLET, "Vitamin D3" to Form.SOFTGEL, "Omega-3" to Form.SOFTGEL, "Magnesium" to Form.CAPSULE,
    "Creatine" to Form.SCOOP, "Vitamin C" to Form.TABLET, "Zinc" to Form.TABLET, "Vitamin B12" to Form.TABLET,
    "Probiotic" to Form.CAPSULE, "Protein" to Form.SCOOP,
)

private const val MAX_AMOUNT = 100.0

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditScreen(
    supplement: Supplement?,
    nextColor: Int,
    times: ReminderTimes,
    onBack: () -> Unit,
    onSave: (Supplement, Set<Slot>, Set<DayOfWeek>, Double) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val old = supplement?.current
    var name by rememberSaveable { mutableStateOf(supplement?.name.orEmpty()) }
    var strength by rememberSaveable { mutableStateOf(supplement?.strength.orEmpty()) }
    var form by rememberSaveable { mutableStateOf(supplement?.form ?: Form.CAPSULE) }
    var color by rememberSaveable { mutableIntStateOf((supplement?.color ?: nextColor).mod(PillColors.size)) }
    var withFood by rememberSaveable { mutableStateOf(supplement?.withFood ?: false) }
    var note by rememberSaveable { mutableStateOf(supplement?.note.orEmpty()) }
    var stock by rememberSaveable { mutableStateOf(supplement?.stock?.let(::formatAmount).orEmpty()) }
    var amount by rememberSaveable { mutableDoubleStateOf(old?.amount?.takeIf { it > 0 } ?: 1.0) }
    // Sets are kept as names, which survive a rotation.
    var slots by rememberSaveable { mutableStateOf(old?.slots?.map { it.name } ?: listOf(Slot.MORNING.name)) }
    var days by rememberSaveable { mutableStateOf(old?.days?.map { it.name } ?: DayOfWeek.entries.map { it.name }) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val stockValue = stock.trim().replace(',', '.').toDoubleOrNull()
    val stockOk = stock.isBlank() || (stockValue != null && stockValue.isFinite() && stockValue >= 0)
    val canSave = name.isNotBlank() && stockOk

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (supplement == null) "Add supplement" else "Edit supplement") },
                navigationIcon = { IconButton(onClick = onBack) { AppIcon(R.drawable.ic_back, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Button(
                onClick = {
                    onSave(
                        (supplement ?: Supplement(id = 0, name = "")).copy(
                            name = name.trim(), strength = strength.trim(), form = form, color = color, withFood = withFood,
                            note = note.trim(), stock = stockValue,
                        ),
                        slots.map(Slot::valueOf).toSet(), days.map(DayOfWeek::valueOf).toSet(), amount,
                    )
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).heightIn(min = 52.dp),
            ) { Text("Save") }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                if (supplement == null && name.isEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((label, itsForm) in COMMON) SuggestionChip(onClick = { name = label; form = itsForm }, label = { Text(label) })
                    }
                }
                OutlinedTextField(
                    strength, { strength = it }, Modifier.fillMaxWidth(), label = { Text("Strength (optional)") },
                    placeholder = { Text("As on the bottle, like 400 mg") }, singleLine = true,
                )
            }

            Section("Type") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (f in Form.entries) FilterChip(f == form, { form = f }, { Text(f.label) })
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PillTile(form, pillColor(color), size = 52.dp)
                    FlowRow(Modifier.padding(start = 8.dp)) {
                        PillColors.forEachIndexed { i, c ->
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .selectable(i == color, role = Role.RadioButton) { color = i }
                                    .semantics { contentDescription = "Color ${i + 1}" },
                                contentAlignment = Alignment.Center,
                            ) {
                                val ring = if (i == color) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.background
                                Box(Modifier.size(34.dp).border(2.dp, ring, CircleShape).padding(5.dp).background(c, CircleShape))
                            }
                        }
                    }
                }
            }

            Section("When") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (s in Slot.entries) {
                        FilterChip(
                            s.name in slots, { slots = slots.toggled(s.name) },
                            { Text("${s.label}, ${clock(times[s])}") },
                            leadingIcon = { AppIcon(slotIcon(s), null, Modifier.size(18.dp)) },
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (d in DayOfWeek.entries) DayToggle(d, d.name in days, Modifier.weight(1f)) { days = days.toggled(d.name) }
                }
                if (slots.isEmpty() || days.isEmpty()) {
                    Text(
                        "With no ${if (slots.isEmpty()) "time" else "day"} picked, it's paused.",
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Section("Amount each time") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton({ amount -= if (amount > 1) 1.0 else 0.5 }, enabled = amount > 0.5) { AppIcon(R.drawable.ic_remove, "Less") }
                    Text(
                        form.count(amount), Modifier.padding(horizontal = 8.dp).weight(1f, fill = false).heightIn(min = 28.dp),
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                    FilledTonalIconButton({ amount += if (amount < 1) 0.5 else 1.0 }, enabled = amount < MAX_AMOUNT) { AppIcon(R.drawable.ic_add, "More") }
                }
                Row(
                    Modifier.fillMaxWidth().toggleable(withFood, role = Role.Switch) { withFood = it }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Take with food", Modifier.weight(1f))
                    Switch(withFood, null)
                }
            }

            Section("Extras") {
                OutlinedTextField(
                    stock, { stock = it }, Modifier.fillMaxWidth(), label = { Text("How many ${form.many} are left (optional)") },
                    supportingText = {
                        Text(if (stockOk) "Counts down as you take them and warns a week before you run out." else "Enter a number, like 60.")
                    },
                    isError = !stockOk, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    note, { note = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Note (optional)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }

            if (supplement != null) {
                TextButton(onClick = { confirmDelete = true }, Modifier.padding(bottom = 16.dp)) {
                    Text("Delete supplement", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmDelete && supplement != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${supplement.name}?") },
            text = { Text("It comes off your plan from today. Past days still show what you took.") },
            confirmButton = { TextButton(onClick = { onDelete(supplement.id) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

private fun List<String>.toggled(item: String) = if (item in this) this - item else this + item

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun DayToggle(day: DayOfWeek, on: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
            .background(if (on) colors.secondaryContainer else colors.surfaceContainer)
            .toggleable(on, role = Role.Checkbox) { onToggle() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.short(), style = MaterialTheme.typography.labelLarge, maxLines = 1,
            color = if (on) colors.onSecondaryContainer else colors.onSurfaceVariant,
        )
    }
}
