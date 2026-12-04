package com.gymdays.app.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.gymdays.app.data.db.dao.EntryWithDate
import com.gymdays.app.domain.Weight
import com.gymdays.app.ui.components.EmptyState
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.StatChip
import com.gymdays.app.ui.components.TrendChart
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.theme.Spacing

@Composable
fun ExerciseHistoryScreen(
    vm: ExerciseHistoryViewModel,
    openSession: (String, String) -> Unit,
) {
    val state by vm.ui.collectAsState(initial = null)
    val ui = state ?: return
    ReadableWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = screenGutter(), end = screenGutter(), top = Spacing.lg, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Text(ui.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                    GroupCard(Modifier.fillMaxWidth()) { TrendChart(ui.points, ui.unit, ui.lowerIsBetter) }
                }
            }
            if (ui.rows.isEmpty()) item { EmptyState("No history yet", "No sessions logged for this exercise yet.") }
            items(ui.rows, key = { it.entry.id }) { row ->
                val weight = Weight.format(row.entry.weightKg, row.entry.weightKind, ui.unit)
                val text = "${row.date} · $weight" + if (row.entry.done) " ✓" else ""
                // Only sessions of the active routine can be reopened; older routines' rows are display-only.
                val openable = row.routineActive
                GroupCard(
                    Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentDescription = description(row, text, openable)
                            if (openable) role = Role.Button
                        },
                    onClick = if (openable) ({ openSession(row.dayId, row.date.toString()) }) else null,
                ) {
                    Text(text, style = MaterialTheme.typography.titleMedium)
                    if (!openable) StatChip("Other routine")
                    row.entry.note
                        ?.takeIf { it.isNotBlank() }
                        ?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

private fun description(
    row: EntryWithDate,
    text: String,
    openable: Boolean,
) = if (openable) "Open session on ${row.date}: $text" else "$text, from another routine"
