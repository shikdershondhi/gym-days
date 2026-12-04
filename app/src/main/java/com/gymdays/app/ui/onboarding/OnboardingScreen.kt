package com.gymdays.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gymdays.app.data.io.MAX_PROFILE_NAME
import com.gymdays.app.domain.WeightUnit

@Composable
fun OnboardingScreen(
    busy: Boolean,
    showError: Boolean,
    onStart: (String, WeightUnit) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(WeightUnit.KG) }
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Welcome to Gym Days", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(name, { name = it.take(MAX_PROFILE_NAME) }, singleLine = true, label = { Text("Name (optional)") })
        Text("Weight unit")
        SingleChoiceSegmentedButtonRow {
            WeightUnit.entries.forEachIndexed { index, item ->
                SegmentedButton(selected = unit == item, onClick = {
                    unit = item
                }, shape = SegmentedButtonDefaults.itemShape(index, WeightUnit.entries.size)) { Text(item.name) }
            }
        }
        Button(enabled = !busy, onClick = { onStart(name, unit) }) { Text("Start") }
        TextButton(enabled = !busy, onClick = { onStart("", WeightUnit.KG) }) { Text("Skip") }
        if (showError) Text("Couldn’t save your profile. Please try again.")
    }
}
