package com.gymdays.app.ui.routines

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Action(routine.routine.name) { naming = "routine" }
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
        routine.days.forEach { section ->
            val day = section.day
            item(key = day.id) {
                var name by rememberSaveable(day.name) { mutableStateOf(day.name) }
                var focus by rememberSaveable(day.focus) { mutableStateOf(day.focus.orEmpty()) }
                OutlinedTextField(name, { name = it.take(MAX_NAME) }, label = { Text(stringResource(R.string.day_name)) })
                OutlinedTextField(focus, { focus = it.take(MAX_NAME) }, label = { Text(stringResource(R.string.day_focus)) })
                Action("Save day: ${day.name}", name.isNotBlank()) { scope.launch { vm.editDay(day.id, name, focus) } }
                Action(stringResource(R.string.remove_day)) { scope.launch { vm.requestDayDelete(day.id) } }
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
                    Text(entry.exercise.name)
                    Stepper(stringResource(R.string.slot_sets), sets, 1..20) { sets = it }
                    OutlinedTextField(reps, { reps = it }, label = { Text(stringResource(R.string.slot_reps)) })
                    OutlinedTextField(note, { note = it.take(MAX_TEXT) }, label = { Text(stringResource(R.string.slot_note)) })
                    Action(
                        "Save exercise: ${entry.exercise.name}",
                        validReps(reps),
                    ) { scope.launch { vm.updateExercise(slot.id, sets, reps, note) } }
                    Row {
                        Action(stringResource(R.string.move_up), index > 0) { scope.launch { vm.moveExercise(slot.id, index - 1) } }
                        Action(stringResource(R.string.move_down), index < section.exercises.lastIndex) {
                            scope.launch {
                                vm.moveExercise(
                                    slot.id,
                                    index + 1,
                                )
                            }
                        }
                        Action(stringResource(R.string.remove_slot)) { scope.launch { vm.removeExercise(slot.id) } }
                    }
                }
            }
            item { Action(stringResource(R.string.add_exercise)) { addExercise(day.id) } }
        }
        item { Action(stringResource(R.string.add_day)) { naming = "day" } }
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
    Text("$label: $value")
    Row {
        Action(stringResource(R.string.decrease, label), value > range.first) { change(value - 1) }
        Action(stringResource(R.string.increase, label), value < range.last) { change(value + 1) }
    }
}
