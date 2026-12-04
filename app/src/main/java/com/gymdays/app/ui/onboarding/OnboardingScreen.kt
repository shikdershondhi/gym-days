package com.gymdays.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.gymdays.app.data.io.MAX_PROFILE_NAME
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.theme.Spacing

@Composable
fun OnboardingScreen(
    busy: Boolean,
    showError: Boolean,
    onStart: (String, WeightUnit) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(WeightUnit.KG) }
    ReadableWidth {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg, vertical = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                "Welcome to Gym Days",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = Spacing.xl),
            )
            GroupCard(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    name,
                    { name = it.take(MAX_PROFILE_NAME) },
                    Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Name (optional)") },
                )
                Text("Weight unit", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    WeightUnit.entries.forEachIndexed { index, item ->
                        SegmentedButton(selected = unit == item, onClick = {
                            unit = item
                        }, shape = SegmentedButtonDefaults.itemShape(index, WeightUnit.entries.size)) { Text(item.name) }
                    }
                }
            }
            PrimaryButton("Start", { onStart(name, unit) }, Modifier.fillMaxWidth(), enabled = !busy)
            SecondaryButton("Skip", { onStart("", WeightUnit.KG) }, Modifier.fillMaxWidth(), enabled = !busy)
            if (showError) {
                GroupCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.errorContainer) {
                    Text("Couldn’t save your profile. Please try again.", color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }
}
