package com.gymdays.app.ui.session
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gymdays.app.data.repo.EntryUi
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit

@OptIn(ExperimentalMaterial3Api::class)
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
        mutableStateOf(Weight.format(entry.weightKg, entry.weightKind, unit).removeSuffix(" $label").removePrefix("—"))
    }
    val step = if (unit == WeightUnit.KG) 2.5 else 5.0
    ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.padding(16.dp)) {
            Text(entry.name)
            OutlinedTextField(text, {
                text = it
            }, label = { Text("Weight ($label)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Row {
                TextButton(onClick = { text = "BW" }) { Text("BW") }
                TextButton(
                    onClick = { text = "Assist " + text.removePrefix("Assist ").takeUnless { it == "BW" }.orEmpty() },
                ) { Text("Assist") }
                listOf(-step, step).forEach { delta ->
                    TextButton(onClick = {
                        val assist = text.startsWith("Assist ", true)
                        val amount = text.substringAfterLast(' ').replace(',', '.').toDoubleOrNull() ?: 0.0
                        text = (if (assist) "Assist " else "") + (amount + delta).coerceAtLeast(0.0).toString().removeSuffix(".0")
                    }) { Text((if (delta > 0) "+" else "") + delta.toString().removeSuffix(".0")) }
                }
            }
            error?.let { Text(it) }
            Button(onClick = { save(text) }) { Text("Save weight") }
        }
    }
}
