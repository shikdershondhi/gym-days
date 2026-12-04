package com.gymdays.app.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gymdays.app.data.io.MIN_DATE
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    vm: TodayViewModel,
    open: (String, String) -> Unit,
    routines: () -> Unit,
) {
    val state by vm.ui.collectAsState(initial = null)
    val ui = state ?: return
    var picking by remember { mutableStateOf(false) }
    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Gym Days")
            Button(onClick = { picking = true }) { Text(ui.date.toString()) }
        }
        item { Text(ui.routineName ?: "No active routine") }
        if (ui.routineName == null) item { Button(onClick = routines) { Text("Choose routine") } }
        if (ui.cycleOver) {
            item {
                Text("${ui.cycleWeeks} weeks done! Start a new cycle?")
                Button(onClick = { ui.routineId?.let(vm::startCycle) }) { Text("Start new cycle") }
                TextButton(onClick = routines) { Text("Switch routine") }
            }
        }
        item { Text("This week: " + ui.thisWeek.joinToString { (date, name) -> "$date ✓ $name" }.ifEmpty { "No workouts yet" }) }
        ui.days.find { it.dayId == ui.nextUpDayId }?.let { item { Text("Next up: ${it.name}") } }
        items(ui.days, key = { it.dayId }) { DayCard(it) { open(it.dayId, ui.date.toString()) } }
    }
    if (picking) {
        val max =
            vm.today
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        val picker =
            rememberDatePickerState(
                initialSelectedDateMillis = ui.date.toEpochDay() * 86400000L,
                yearRange = MIN_DATE.year..vm.today.year,
                selectableDates =
                    remember(max) {
                        object : SelectableDates {
                            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in MIN_DATE.toEpochDay() * 86400000L..max
                        }
                    },
            )
        DatePickerDialog(onDismissRequest = { picking = false }, confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { vm.setDate(LocalDate.ofEpochDay(Math.floorDiv(it, 86400000L))) }
                picking = false
            }) { Text("Select") }
        }, dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }) { DatePicker(picker) }
    }
}
