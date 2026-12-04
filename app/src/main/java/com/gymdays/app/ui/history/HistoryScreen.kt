package com.gymdays.app.ui.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gymdays.app.ui.components.EmptyState
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.ScreenHeader
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.components.selectableChipColors
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    vm: HistoryViewModel,
    openSession: (String, String) -> Unit,
    openExercise: (String) -> Unit,
) {
    val state by vm.ui.collectAsState(initial = null)
    val ui = state ?: return
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    ReadableWidth {
        Column(Modifier.fillMaxSize().padding(horizontal = screenGutter()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ScreenHeader("Training log")
            val modes = listOf("Grid", "Sessions")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = tab == index,
                        onClick = { tab = index },
                        shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                        colors =
                            SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                    ) { Text(label) }
                }
            }
            if (tab == 0) {
                if (ui.dayTabs.isEmpty()) {
                    EmptyState("No active routine", "No active routine. Pick one in Routines to see its history.")
                    return@Column
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ui.dayTabs.forEach { day ->
                        FilterChip(
                            selected = day.id == ui.selectedDayId,
                            onClick = { vm.selectDay(day.id) },
                            label = { Text(day.name) },
                            colors = selectableChipColors(),
                        )
                    }
                }
                CycleDropdown(ui, vm::selectCycle)
                if (ui.isEmpty) {
                    EmptyState("Nothing logged yet", "Nothing logged for this day yet. Finish a workout and it will appear here.")
                } else {
                    val dayId = ui.selectedDayId
                    Surface(
                        Modifier.weight(1f).fillMaxWidth().padding(bottom = Spacing.md),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        GridTable(
                            ui,
                            openSession = { date -> dayId?.let { openSession(it, date.toString()) } },
                            openExercise = openExercise,
                            saveNote = { week, text -> scope.launch { vm.setWeekNote(week, text) } },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    if (ui.sessions.isEmpty()) item { EmptyState("No sessions yet", "No sessions yet.") }
                    items(ui.sessions, key = { it.sessionId }) { row ->
                        GroupCard(
                            Modifier.fillMaxWidth().semantics { contentDescription = "Open ${row.dayName} on ${row.date}" },
                            onClick = { openSession(row.dayId, row.date.toString()) },
                        ) { Text("${row.date} · ${row.dayName}", style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleDropdown(
    ui: HistoryUi,
    select: (String) -> Unit,
) {
    if (ui.cycles.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val current = ui.cycles.firstOrNull { it.id == ui.selectedCycleId } ?: ui.cycles.last()
    Box {
        SecondaryButton(
            current.label,
            { open = true },
            Modifier.semantics { contentDescription = "Cycle: ${current.label}" },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ui.cycles.forEach { cycle ->
                DropdownMenuItem(text = { Text(cycle.label) }, onClick = {
                    select(cycle.id)
                    open = false
                })
            }
        }
    }
}
