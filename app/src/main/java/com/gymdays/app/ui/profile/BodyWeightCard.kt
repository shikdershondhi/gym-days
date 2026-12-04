package com.gymdays.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import com.gymdays.app.R
import com.gymdays.app.data.db.entities.BodyWeightEntity
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.domain.Bmi
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.StatChip
import com.gymdays.app.ui.components.TrendChart
import com.gymdays.app.ui.history.TrendPoint
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class WeightTab(
    val label: String,
) {
    LOG("Log"),
    TREND("Trend"),
    HISTORY("History"),
}

@Composable
internal fun BodyWeightCard(
    vm: ProfileViewModel,
    unit: WeightUnit,
    heightCm: Int?,
    addHeight: () -> Unit,
) {
    val weights by vm.weights.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(WeightTab.LOG) }
    var weight by rememberSaveable(unit) { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }

    GroupCard(Modifier.fillMaxWidth()) {
        PrimaryTabRow(selectedTabIndex = tab.ordinal, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            WeightTab.entries.forEach { option ->
                Tab(
                    selected = tab == option,
                    onClick = {
                        tab = option
                        message = ""
                    },
                    text = { Text(option.label) },
                )
            }
        }
        when (tab) {
            WeightTab.LOG -> {
                OutlinedTextField(
                    weight,
                    { weight = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("Today's body weight (${unit.name})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                PrimaryButton(
                    "Log weight",
                    { scope.launch { message = vm.log(weight, unit) } },
                    Modifier.fillMaxWidth(),
                )
                if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium)
                BmiSummary(weights.lastOrNull(), heightCm, addHeight)
            }
            WeightTab.TREND -> {
                if (weights.size >= 2) {
                    TrendChart(weights.map { TrendPoint(it.date, it.kg, WeightKind.LOAD) }, unit, false)
                } else {
                    Text("Log your body weight on two dates to see a trend", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            WeightTab.HISTORY -> {
                if (weights.isEmpty()) Text("No weight entries yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                weights.asReversed().forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Weight.format(entry.kg, WeightKind.LOAD, unit), style = MaterialTheme.typography.titleSmall)
                            Text(entry.date.toString(), style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { pendingDelete = entry.date.toString() }) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = "Delete weight entry for ${entry.date}")
                        }
                    }
                }
                if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    val entry = pendingDelete?.let { date -> weights.find { it.date.toString() == date } }
    if (entry != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete weight entry?") },
            text = { Text("Remove the body weight logged on ${entry.date}?") },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch {
                        try {
                            vm.deleteWeight(entry)
                            message = "Weight entry deleted"
                        } catch (failure: CancellationException) {
                            throw failure
                        } catch (_: Exception) {
                            message = "Could not delete weight entry"
                        }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
        )
    }
}

@Composable
private fun BmiSummary(
    latest: BodyWeightEntity?,
    heightCm: Int?,
    addHeight: () -> Unit,
) {
    val bmi = latest?.let { Bmi.compute(it.kg, heightCm) }
    GroupCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Text("BMI", style = MaterialTheme.typography.titleMedium)
        if (heightCm == null) {
            TextButton(onClick = addHeight) { Text("Add your height to see BMI") }
        } else if (latest == null || bmi == null) {
            Text("Log your weight to see BMI")
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text("%.1f".format(bmi), style = MaterialTheme.typography.headlineSmall)
                StatChip(
                    when (Bmi.category(bmi)) {
                        Bmi.Category.UNDERWEIGHT -> "Underweight"
                        Bmi.Category.NORMAL -> "Normal"
                        Bmi.Category.OVERWEIGHT -> "Overweight"
                        Bmi.Category.OBESE -> "Obese"
                    },
                    accent = true,
                )
            }
            Text("Based on latest log (${latest.date})", style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            "BMI is a rough guide, not a diagnosis",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
