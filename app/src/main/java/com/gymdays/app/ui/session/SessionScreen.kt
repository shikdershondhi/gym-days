package com.gymdays.app.ui.session
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.io.MAX_TEXT
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import kotlinx.coroutines.launch

@Composable
fun SessionScreen(
    vm: SessionViewModel,
    guide: (String) -> Unit,
    saved: () -> Unit,
) {
    val openError by vm.error.collectAsState()
    val state by vm.ui.collectAsState()
    val unit by vm.unit.collectAsState(initial = WeightUnit.KG)
    val scope = rememberCoroutineScope()
    var edit by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("Workout session")
        openError?.let { Text(it) }
        val ui = state ?: return@Column
        Text("${ui.dayName} · ${ui.session.date}")
        LazyColumn(Modifier.weight(1f).testTag("entries")) {
            itemsIndexed(ui.entries, key = { _, row -> row.entryId }) { index, row ->
                Column {
                    Row {
                        Checkbox(
                            row.done,
                            { scope.launch { vm.toggle(row.entryId) } },
                            Modifier.testTag("done-$index").semantics {
                                contentDescription =
                                    "Mark ${row.name} done"
                            },
                        )
                        Column(Modifier.weight(1f)) {
                            Text(row.name)
                            Text(row.repsText ?: listOfNotNull(row.sets, row.reps).joinToString("×"))
                        }
                        TextButton(
                            onClick = { guide(row.exerciseId) },
                            modifier =
                                Modifier.semantics {
                                    contentDescription =
                                        "Guide for ${row.name}"
                                },
                        ) { Text("›") }
                    }
                    val weight = if (row.weightKind == WeightKind.NONE) null else Weight.format(row.weightKg, row.weightKind, unit)
                    TextButton(
                        modifier =
                            Modifier.semantics {
                                contentDescription =
                                    "Edit weight for ${row.name}, ${weight ?: "no weight yet"}"
                            },
                        onClick = {
                            error = null
                            edit = row.entryId
                        },
                    ) {
                        Text(weight ?: "Add weight")
                    }
                    NoteField(row.note, "Exercise note") { scope.launch { vm.setNote(row.entryId, it) } }
                }
            }
            item { NoteField(ui.session.note, "Session note") { scope.launch { vm.setSessionNote(it) } } }
        }
        Text("${ui.doneCount} / ${ui.total} done")
        Button(onClick = {
            scope.launch {
                vm.finish()
                saved()
            }
        }) { Text("Finish workout") }
        ui.entries.find { it.entryId == edit }?.let { entry ->
            WeightEditSheet(entry, unit, error, { text ->
                scope.launch {
                    error = vm.submitWeight(entry.entryId, text)
                    if (error ==
                        null
                    ) {
                        edit = null
                    }
                }
            }, { edit = null })
        }
    }
}

@Composable
private fun NoteField(
    stored: String?,
    label: String,
    save: (String) -> Unit,
) {
    var text by remember { mutableStateOf(stored.orEmpty()) }
    OutlinedTextField(text, {
        text = it.take(MAX_TEXT)
        save(text)
    }, label = { Text(label) })
}
