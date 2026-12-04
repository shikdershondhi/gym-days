package com.gymdays.app.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.unit.dp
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
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Grid") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Sessions") })
        }
        if (tab == 0) {
            if (ui.dayTabs.isEmpty()) {
                Text("No active routine. Pick one in Routines to see its history.", Modifier.padding(16.dp))
                return@Column
            }
            val selected = ui.dayTabs.indexOfFirst { it.id == ui.selectedDayId }.coerceAtLeast(0)
            PrimaryScrollableTabRow(selectedTabIndex = selected, edgePadding = 8.dp) {
                ui.dayTabs.forEach { day ->
                    Tab(selected = day.id == ui.selectedDayId, onClick = { vm.selectDay(day.id) }, text = { Text(day.name) })
                }
            }
            CycleDropdown(ui, vm::selectCycle)
            if (ui.isEmpty) {
                Text("Nothing logged for this day yet. Finish a workout and it will appear here.", Modifier.padding(16.dp))
            } else {
                val dayId = ui.selectedDayId
                GridTable(
                    ui,
                    openSession = { date -> dayId?.let { openSession(it, date.toString()) } },
                    openExercise = openExercise,
                    saveNote = { week, text -> scope.launch { vm.setWeekNote(week, text) } },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                if (ui.sessions.isEmpty()) item { Text("No sessions yet.", Modifier.padding(16.dp)) }
                items(ui.sessions, key = { it.sessionId }) { row ->
                    Text(
                        "${row.date} · ${row.dayName}",
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { openSession(row.dayId, row.date.toString()) }
                            .semantics { contentDescription = "Open ${row.dayName} on ${row.date}" }
                            .padding(16.dp),
                    )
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
    Box(Modifier.padding(horizontal = 8.dp)) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.semantics { contentDescription = "Cycle: ${current.label}" },
        ) { Text(current.label) }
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
