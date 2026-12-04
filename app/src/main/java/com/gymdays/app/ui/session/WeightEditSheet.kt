package com.gymdays.app.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.gymdays.app.data.repo.EntryUi
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WeightEditSheet(
    entry: EntryUi,
    unit: WeightUnit,
    error: String?,
    save: (String) -> Unit,
    close: () -> Unit,
) {
    val label = unit.name.lowercase()
    var text by remember(entry.entryId, unit) {
        mutableStateOf(Weight.editText(entry.weightKg, entry.weightKind, entry.weightEntered, unit))
    }
    val step = if (unit == WeightUnit.KG) 2.5 else 5.0
    ModalBottomSheet(onDismissRequest = close, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(entry.name, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                text,
                { text = it },
                Modifier.fillMaxWidth(),
                label = { Text("Weight ($label)") },
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SecondaryButton("BW", { text = "BW" })
                SecondaryButton("Assist", { text = "Assist " + text.removePrefix("Assist ").takeUnless { it == "BW" }.orEmpty() })
                listOf(-step, step).forEach { delta ->
                    SecondaryButton((if (delta > 0) "+" else "") + delta.toString().removeSuffix(".0"), { text = Weight.step(text, delta) })
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            PrimaryButton("Save weight", { save(text) }, Modifier.fillMaxWidth())
        }
    }
}
