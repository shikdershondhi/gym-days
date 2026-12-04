package com.gymdays.app.ui.today

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.gymdays.app.data.io.MIN_DATE
import com.gymdays.app.ui.components.EmptyState
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.ScreenHeader
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SectionHeader
import com.gymdays.app.ui.components.StatChip
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.theme.Spacing
import com.gymdays.app.ui.theme.WindowClass
import com.gymdays.app.ui.theme.rememberWindowClass
import java.time.LocalDate
import java.time.ZoneOffset

private val listPadding = PaddingValues(bottom = Spacing.lg)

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
    val split = remember(ui.days, ui.nextUpDayId) { splitNextUp(ui.days, ui.nextUpDayId) }
    val startDay = { day: DayCardUi -> open(day.dayId, ui.date.toString()) }
    val gutter = screenGutter()
    ReadableWidth {
        Column(Modifier.fillMaxSize().padding(horizontal = gutter)) {
            ScreenHeader(
                ui.displayName.takeIf { it.isNotBlank() }?.let { "Hi, $it" } ?: "Gym Days",
                action = { SecondaryButton(ui.date.toString(), { picking = true }) },
            )
            if (rememberWindowClass() == WindowClass.Expanded) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Summary(ui, split.next, vm, routines, startDay)
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.md), contentPadding = listPadding) {
                        if (split.rest.isNotEmpty()) item { SectionHeader("Training days") }
                        items(split.rest, key = { it.dayId }) { DayCard(it) { startDay(it) } }
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.md), contentPadding = listPadding) {
                    item { Summary(ui, split.next, vm, routines, startDay) }
                    if (split.rest.isNotEmpty()) item { SectionHeader("Training days") }
                    items(split.rest, key = { it.dayId }) { DayCard(it) { startDay(it) } }
                }
            }
        }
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

/** Routine state, hero "next up" card, cycle prompt and this week's workouts. Rendered in one column so it can sit in either pane. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(
    ui: TodayUi,
    next: DayCardUi?,
    vm: TodayViewModel,
    routines: () -> Unit,
    startDay: (DayCardUi) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (ui.routineName == null) {
            EmptyState(
                "No active routine",
                "Pick a routine to see your training days.",
                action = { PrimaryButton("Choose routine", routines) },
            )
        } else {
            Text(ui.routineName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (ui.cycleOver) {
            GroupCard(Modifier.fillMaxWidth()) {
                Text("${ui.cycleWeeks} weeks done! Start a new cycle?", style = MaterialTheme.typography.titleMedium)
                PrimaryButton("Start new cycle", { ui.routineId?.let(vm::startCycle) }, Modifier.fillMaxWidth())
                SecondaryButton("Switch routine", routines, Modifier.fillMaxWidth())
            }
        }
        next?.let { day ->
            GroupCard(onClick = { startDay(day) }, containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text("Next up", style = MaterialTheme.typography.labelLarge)
                Text(day.name, style = MaterialTheme.typography.headlineMedium)
                day.focus?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    StatChip("${day.exerciseCount} exercises")
                    day.doneThisWeekOn?.let { StatChip("✓ Done this week · $it") }
                }
                PrimaryButton("Start workout", { startDay(day) }, Modifier.fillMaxWidth())
            }
        }
        if (ui.daysTotal > 0) WeekProgress(ui)
    }
}

@Composable
private fun WeekProgress(ui: TodayUi) {
    GroupCard {
        Text("This week", style = MaterialTheme.typography.titleMedium)
        Text(
            "${ui.days.count { it.doneThisWeekOn != null }} of ${ui.daysTotal} days done",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            ui.days.forEachIndexed { index, day ->
                val done = day.doneThisWeekOn != null
                val status = if (done) "done" else "pending"
                StatChip(
                    if (done) "${index + 1} ✓" else "${index + 1}",
                    Modifier.clearAndSetSemantics { contentDescription = "${day.name}, $status" },
                    accent = done,
                )
            }
        }
    }
}
