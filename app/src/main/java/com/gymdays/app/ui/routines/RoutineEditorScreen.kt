package com.gymdays.app.ui.routines

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gymdays.app.R
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_TEXT
import com.gymdays.app.data.io.MIN_DATE
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun RoutineEditorScreen(
    vm: RoutineEditorViewModel,
    addExercise: (String) -> Unit,
) {
    val snapshot by vm.routine.collectAsState(null)
    val routine = snapshot ?: return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val deletion by vm.pendingDayDelete.collectAsState()
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    ReadableWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = screenGutter(), end = screenGutter(), top = Spacing.lg, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item {
                GroupCard(Modifier.fillMaxWidth()) {
                    Text(
                        routine.routine.name,
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { naming = "routine" },
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Stepper(stringResource(R.string.cycle_weeks), routine.routine.cycleWeeks, 1..52) { scope.launch { vm.cycleWeeks(it) } }
                    Action(stringResource(R.string.start_cycle)) {
                        val today = vm.today
                        DatePickerDialog(
                            context,
                            { _, year, month, day -> scope.launch { vm.startCycle(LocalDate.of(year, month + 1, day)) } },
                            today.year,
                            today.monthValue - 1,
                            today.dayOfMonth,
                        ).apply {
                            datePicker.minDate = MIN_DATE.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            datePicker.maxDate = today
                                .plusDays(1)
                                .atStartOfDay(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli() - 1
                        }.show()
                    }
                }
            }
            routine.days.forEach { section ->
                val day = section.day
                item(key = day.id) {
                    var name by rememberSaveable(day.name) { mutableStateOf(day.name) }
                    var focus by rememberSaveable(day.focus) { mutableStateOf(day.focus.orEmpty()) }
                    GroupCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        OutlinedTextField(
                            name,
                            { name = it.take(MAX_NAME) },
                            Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.day_name)) },
                        )
                        OutlinedTextField(
                            focus,
                            { focus = it.take(MAX_NAME) },
                            Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.day_focus)) },
                        )
                        Action("Save day: ${day.name}", name.isNotBlank()) { scope.launch { vm.editDay(day.id, name, focus) } }
                        Action(stringResource(R.string.remove_day)) { scope.launch { vm.requestDayDelete(day.id) } }
                    }
                }
                section.exercises.forEachIndexed { index, entry ->
                    val slot = entry.routineExercise
                    item(key = slot.id) {
                        var sets by rememberSaveable(slot.sets) { mutableStateOf(slot.sets) }
                        var reps by rememberSaveable(
                            slot.reps,
                            slot.repsText,
                        ) { mutableStateOf(slot.reps?.toString() ?: slot.repsText.orEmpty()) }
                        var note by rememberSaveable(slot.note) { mutableStateOf(slot.note.orEmpty()) }
                        GroupCard(Modifier.fillMaxWidth()) {
                            Text(entry.exercise.name, style = MaterialTheme.typography.titleMedium)
                            Stepper(stringResource(R.string.slot_sets), sets, 1..20) { sets = it }
                            OutlinedTextField(
                                reps,
                                { reps = it },
                                Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.slot_reps)) },
                            )
                            OutlinedTextField(
                                note,
                                { note = it.take(MAX_TEXT) },
                                Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.slot_note)) },
                            )
                            Action(
                                "Save exercise: ${entry.exercise.name}",
                                validReps(reps),
                            ) { scope.launch { vm.updateExercise(slot.id, sets, reps, note) } }
                            Row {
                                Action(stringResource(R.string.move_up), index > 0) { scope.launch { vm.moveExercise(slot.id, index - 1) } }
                                Action(stringResource(R.string.move_down), index < section.exercises.lastIndex) {
                                    scope.launch { vm.moveExercise(slot.id, index + 1) }
                                }
                                Action(stringResource(R.string.remove_slot)) { scope.launch { vm.removeExercise(slot.id) } }
                            }
                        }
                    }
                }
                item { SecondaryButton(stringResource(R.string.add_exercise), { addExercise(day.id) }, Modifier.fillMaxWidth()) }
            }
            item { SecondaryButton(stringResource(R.string.add_day), { naming = "day" }, Modifier.fillMaxWidth()) }
        }
    }
    naming?.let { mode ->
        NameDialog(
            stringResource(
                if (mode ==
                    "day"
                ) {
                    R.string.add_day
                } else {
                    R.string.rename_routine
                },
            ),
            if (mode == "day") "" else routine.routine.name,
            { naming = null },
        ) {
            naming = null
            scope.launch { if (mode == "day") vm.addDay(it) else vm.rename(it) }
        }
    }
    deletion?.let {
        ConfirmDialog(
            stringResource(R.string.day_delete_warning, it.sessions),
            vm::cancelDayDelete,
        ) { scope.launch { vm.confirmDayDelete() } }
    }
}

@Composable
internal fun Stepper(
    label: String,
    value: Int,
    range: IntRange,
    change: (Int) -> Unit,
) {
    Text("$label: $value", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SecondaryButton(stringResource(R.string.decrease, label), { change(value - 1) }, Modifier.weight(1f), enabled = value > range.first)
        SecondaryButton(stringResource(R.string.increase, label), { change(value + 1) }, Modifier.weight(1f), enabled = value < range.last)
    }
}
