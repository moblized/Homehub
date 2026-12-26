package com.moblized.homehub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moblized.homehub.supplements.Plan
import com.moblized.homehub.supplements.PlannerState
import com.moblized.homehub.supplements.Supplement
import com.moblized.homehub.supplements.formatAmount
import java.time.LocalDate

@Composable
fun SupplementsScreen(state: PlannerState, today: LocalDate, onOpen: (Long) -> Unit, onAdd: () -> Unit, contentPadding: PaddingValues) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            // Room at the end so the add button never covers the last row.
            top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Text("Supplements", Modifier.padding(start = 4.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineLarge) }
        if (state.active.isEmpty()) item { NoSupplements(onAdd) }
        items(state.active.sortedBy { it.name.lowercase() }, key = { it.id }) { s ->
            SupplementRow(s, Plan.daysLeft(state, s, today)) { onOpen(s.id) }
        }
    }
}

@Composable
private fun SupplementRow(s: Supplement, daysLeft: Int?, onClick: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillTile(s.form, pillColor(s.color), size = 48.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (s.strength.isNotBlank()) {
                    Text(s.strength, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(s.current.summary(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            s.stock?.let { stock ->
                val low = daysLeft != null && daysLeft <= Plan.LOW_STOCK_DAYS
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatAmount(stock), style = MaterialTheme.typography.titleLarge, color = if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    Text(
                        "left",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
