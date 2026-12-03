package com.gymdays.app.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import com.gymdays.app.data.db.dao.EntryWithDate
import com.gymdays.app.domain.Weight
import com.gymdays.app.ui.components.TrendChart

@Composable
fun ExerciseHistoryScreen(
    vm: ExerciseHistoryViewModel,
    openSession: (String, String) -> Unit,
) {
    val state by vm.ui.collectAsState(initial = null)
    val ui = state ?: return
    LazyColumn(Modifier.padding(16.dp)) {
        item {
            Text(ui.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            TrendChart(ui.points, ui.unit, ui.lowerIsBetter, Modifier.padding(vertical = 8.dp))
        }
        if (ui.rows.isEmpty()) item { Text("No sessions logged for this exercise yet.") }
        items(ui.rows, key = { it.entry.id }) { row ->
            val weight = Weight.format(row.entry.weightKg, row.entry.weightKind, ui.unit)
            val text = "${row.date} · $weight" + if (row.entry.done) " ✓" else ""
            // Only sessions of the active routine can be reopened; older routines' rows are display-only.
            val openable = row.routineActive
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .let { if (openable) it.clickable { openSession(row.dayId, row.date.toString()) } else it }
                    .semantics {
                        contentDescription = description(row, text, openable)
                        if (openable) role = Role.Button
                    }.padding(vertical = 12.dp),
            ) {
                Text(text)
                if (!openable) Text("Other routine", style = MaterialTheme.typography.labelSmall)
                row.entry.note
                    ?.takeIf { it.isNotBlank() }
                    ?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

private fun description(
    row: EntryWithDate,
    text: String,
    openable: Boolean,
) = if (openable) "Open session on ${row.date}: $text" else "$text, from another routine"
