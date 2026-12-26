package com.moblized.homehub.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moblized.homehub.R
import com.moblized.homehub.supplements.DayProgress
import com.moblized.homehub.supplements.Dose
import com.moblized.homehub.supplements.Form
import com.moblized.homehub.supplements.Plan
import com.moblized.homehub.supplements.PlannerState
import com.moblized.homehub.supplements.Slot
import com.moblized.homehub.supplements.count
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodayScreen(
    state: PlannerState,
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onTaken: (LocalDate, List<Dose>, Boolean) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    contentPadding: PaddingValues,
) {
    val doses = Plan.doses(state, selected)
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") { Header(state, today, selected, onSelect) }
        if (state.active.isEmpty() && doses.isEmpty()) {
            item(key = "empty") { NoSupplements(onAdd) }
            return@LazyColumn
        }
        item(key = "week") { WeekStrip(state, today, selected, onSelect) }
        if (selected == today) {
            val low = Plan.lowStock(state, today)
            if (low.isNotEmpty()) item(key = "low") { LowStock(low.map { it.first.id to "${it.first.name}: ${daysLeftText(it.second).lowercase()}" }, onOpen) }
        }
        if (doses.isEmpty()) {
            item(key = "none") {
                Text(
                    if (selected == today) "Nothing to take today." else "Nothing was due this day.",
                    Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        items(doses.groupBy { it.slot }.toList(), key = { it.first.name }) { (slot, inSlot) ->
            SlotCard(slot, clock(state.times[slot]), inSlot) { changed, taken -> onTaken(selected, changed, taken) }
        }
    }
}

@Composable
private fun Header(state: PlannerState, today: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val title = when (selected) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> selected.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    }
    val progress = Plan.progress(state, selected)
    val streak = Plan.streak(state, today)
    Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Text(
                selected.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (progress.total > 0) {
                val status = if (progress.complete) if (progress.total == 1) "Taken" else "All ${progress.total} taken" else "${progress.done} of ${progress.total} taken"
                Text(
                    if (selected == today && streak > 1) "$status, $streak days in a row" else status,
                    Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (progress.complete) doneColor() else MaterialTheme.colorScheme.primary,
                )
            }
        }
        IconButton(onClick = { onSelect(selected.minusDays(1)) }) { AppIcon(R.drawable.ic_prev, "Previous day") }
        IconButton(onClick = { onSelect(selected.plusDays(1)) }, enabled = selected < today) { AppIcon(R.drawable.ic_next, "Next day") }
    }
}

/** Seven days ending today, or ending on the chosen day when that's further back. */
@Composable
private fun WeekStrip(state: PlannerState, today: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val end = if (selected.isBefore(today.minusDays(6))) selected else today
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp)) {
            for (offset in 6L downTo 0L) {
                val day = end.minusDays(offset)
                DayRing(day, Plan.progress(state, day), day == selected, Modifier.weight(1f)) { onSelect(day) }
            }
        }
    }
}

@Composable
private fun DayRing(day: LocalDate, progress: DayProgress, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val done = doneColor()
    val spoken = day.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")) +
        if (progress.total == 0) ", nothing due" else ", ${progress.done} of ${progress.total} taken"
    Column(
        modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = 4.dp).clearAndSetSemantics {
            contentDescription = spoken
            role = Role.Tab
            this.selected = selected
            onClick(label = null) { onClick(); true }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            // One letter when large text leaves no room for three.
            day.dayOfWeek.getDisplayName(if (LocalDensity.current.fontScale > 1.3f) TextStyle.NARROW else TextStyle.SHORT, Locale.getDefault()),
            maxLines = 1,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
        )
        Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(38.dp).padding(2.dp)) {
                if (selected) drawCircle(colors.primaryContainer)
                val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                if (progress.total > 0) {
                    drawCircle(colors.outlineVariant, style = stroke)
                    if (progress.done > 0) {
                        drawArc(if (progress.complete) done else colors.primary, -90f, 360f * progress.fraction, false, style = stroke)
                    }
                }
            }
            Text(
                day.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            )
        }
    }
}

@Composable
private fun LowStock(lines: List<Pair<Long, String>>, onOpen: (Long) -> Unit) {
    val (container, content) = warningColors()
    Surface(shape = MaterialTheme.shapes.large, color = container, contentColor = content) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("Running low", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.titleSmall)
            for ((id, line) in lines) {
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(id) }.heightIn(min = 48.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(line, Modifier.weight(1f))
                    Text("Refill", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SlotCard(slot: Slot, time: String, doses: List<Dose>, onTaken: (List<Dose>, Boolean) -> Unit) {
    val left = doses.filter { it.taken == null }
    val tint = slotColor(slot)
    val haptics = LocalHapticFeedback.current
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(slotIcon(slot), null, Modifier.size(22.dp), tint)
                Spacer(Modifier.width(10.dp))
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(slot.label, style = MaterialTheme.typography.titleMedium, color = tint)
                    Text(time, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (left.isEmpty()) {
                    Text("Done", Modifier.padding(end = 12.dp), style = MaterialTheme.typography.labelLarge, color = doneColor())
                } else if (doses.size > 1) {
                    TextButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTaken(left, true)
                    }) { Text(if (left.size == doses.size) "Take all" else "Take the rest") }
                }
            }
            for (dose in doses) DoseRow(dose) { taken ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onTaken(listOf(dose), taken)
            }
        }
    }
}

@Composable
private fun DoseRow(dose: Dose, onTaken: (Boolean) -> Unit) {
    val s = dose.supplement
    val taken = dose.taken != null
    Row(
        Modifier.fillMaxWidth()
            .toggleable(taken, role = Role.Checkbox, onValueChange = onTaken)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillTile(s.form, pillColor(s.color))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                s.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (taken) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                listOfNotNull(
                    s.form.count(dose.amount),
                    s.strength.ifBlank { null },
                    "with food".takeIf { s.withFood },
                ).joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (s.note.isNotBlank()) {
                Text(s.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        CheckCircle(taken)
    }
}

@Composable
private fun CheckCircle(checked: Boolean) {
    val done = doneColor()
    val fill by animateColorAsState(if (checked) done else Color.Transparent, label = "fill")
    val scale by animateFloatAsState(if (checked) 1f else 0f, label = "check")
    Box(
        Modifier.size(32.dp).background(fill, CircleShape)
            .border(2.dp, if (checked) done else MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (scale > 0f) AppIcon(R.drawable.ic_check, null, Modifier.size(20.dp * scale), MaterialTheme.colorScheme.surfaceContainerLow)
    }
}

@Composable
fun NoSupplements(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillTile(Form.SOFTGEL, PillColors[0], size = 60.dp)
            PillTile(Form.CAPSULE, PillColors[4], size = 60.dp)
            PillTile(Form.TABLET, PillColors[6], size = 60.dp)
        }
        Spacer(Modifier.height(24.dp))
        Text("Add your first supplement", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            "Pick when you take it, and it shows up here each day with a reminder.",
            Modifier.padding(top = 8.dp, bottom = 24.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onAdd) { Text("Add supplement") }
    }
}
