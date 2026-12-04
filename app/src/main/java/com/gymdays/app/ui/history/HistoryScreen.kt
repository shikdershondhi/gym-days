package com.gymdays.app.ui.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gymdays.app.R
import com.gymdays.app.ui.components.DeleteSessionDialog
import com.gymdays.app.ui.components.EmptyState
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.ScreenHeader
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SectionHeader
import com.gymdays.app.ui.components.StatChip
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
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<SessionRowUi?>(null) }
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
                HistoryFilters(ui, vm::selectDay, vm::selectCycle)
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
                    val weeks = ui.sessions.groupBy { it.cycleId to it.cycleWeek }
                    val multipleCycles =
                        weeks.keys
                            .map { it.first }
                            .distinct()
                            .size > 1
                    weeks.forEach { (cycleWeek, sessions) ->
                        val (cycle, week) = cycleWeek
                        item(key = "cycle-$cycle-week-$week") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            ) {
                                SectionHeader("Week $week")
                                if (multipleCycles) StatChip("Cycle ${sessions.first().cycleIndex}")
                            }
                        }
                        items(sessions, key = { it.sessionId }) { row ->
                            SessionCard(row, { openSession(row.dayId, row.date.toString()) }, { pendingDelete = row })
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { row ->
        DeleteSessionDialog(
            row.dayName,
            row.date,
            dismiss = { pendingDelete = null },
            delete = { vm.deleteSession(row.sessionId) },
            deleted = { pendingDelete = null },
        )
    }
}

@Composable
private fun SessionCard(
    row: SessionRowUi,
    open: () -> Unit,
    delete: () -> Unit,
) {
    GroupCard(
        Modifier.fillMaxWidth().semantics { contentDescription = "Open ${row.dayName} on ${row.date}" },
        onClick = open,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(row.dayName, style = MaterialTheme.typography.titleMedium)
                Text(row.date.toString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                StatChip(pluralStringResource(R.plurals.exercises_done, row.doneCount, row.doneCount))
            }
            IconButton(onClick = delete) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_session_description, row.dayName, row.date.toString()),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryFilters(
    ui: HistoryUi,
    selectDay: (String) -> Unit,
    selectCycle: (String) -> Unit,
) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ui.dayTabs.forEach { day ->
                FilterChip(
                    selected = day.id == ui.selectedDayId,
                    onClick = { selectDay(day.id) },
                    label = { Text(day.name) },
                    colors = selectableChipColors(),
                )
            }
        }
        CycleDropdown(ui, selectCycle)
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
