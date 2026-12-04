package com.gymdays.app.ui.session
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymdays.app.R
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.io.MAX_TEXT
import com.gymdays.app.data.repo.EntryUi
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.components.DeleteSessionDialog
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SessionProgress
import com.gymdays.app.ui.components.StatChip
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun SessionScreen(
    vm: SessionViewModel,
    guide: (String) -> Unit,
    saved: () -> Unit,
    deleted: () -> Unit,
) {
    val openError by vm.error.collectAsState()
    val state by vm.ui.collectAsState()
    val unit by vm.unit.collectAsState(initial = WeightUnit.KG)
    val scope = rememberCoroutineScope()
    var edit by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    ReadableWidth {
        Column(Modifier.fillMaxSize().imePadding().padding(horizontal = screenGutter())) {
            val ui = state
            Column(Modifier.padding(top = Spacing.lg, bottom = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Workout session",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (ui != null) SessionOptions { confirmDelete = true }
                }
                openError?.let {
                    GroupCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(it, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                if (ui != null) {
                    Text(
                        "${ui.dayName} · ${ui.session.date}",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        SessionProgress(ui.doneCount, ui.total, Modifier.weight(1f))
                        Text("${ui.doneCount} / ${ui.total} done", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (ui == null) return@Column
            LazyColumn(
                Modifier.weight(1f).testTag("entries"),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                contentPadding = PaddingValues(bottom = Spacing.md),
            ) {
                itemsIndexed(ui.entries, key = { _, row -> row.entryId }) { index, row ->
                    EntryCard(row, index, unit, vm, guide) {
                        error = null
                        edit = row.entryId
                    }
                }
                item {
                    GroupCard(
                        Modifier.fillMaxWidth(),
                    ) { NoteField(ui.session.note, "Session note") { scope.launch { vm.setSessionNote(it) } } }
                }
            }
            PrimaryButton(
                "Finish workout",
                {
                    scope.launch {
                        vm.finish()
                        saved()
                    }
                },
                Modifier.fillMaxWidth().padding(vertical = Spacing.md),
            )
            if (confirmDelete) {
                DeleteSessionDialog(
                    ui.dayName,
                    ui.session.date,
                    dismiss = { confirmDelete = false },
                    delete = { vm.deleteSession(ui.session.id) },
                    deleted = {
                        confirmDelete = false
                        deleted()
                    },
                )
            }
            ui.entries.find { it.entryId == edit }?.let { entry ->
                WeightEditSheet(entry, unit, error, { text ->
                    scope.launch {
                        error = vm.submitWeight(entry.entryId, text)
                        if (error == null) {
                            edit = null
                        }
                    }
                }, { edit = null })
            }
        }
    }
}

@Composable
private fun SessionOptions(delete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "Workout options")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete_session)) },
                onClick = {
                    expanded = false
                    delete()
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryCard(
    row: EntryUi,
    index: Int,
    unit: WeightUnit,
    vm: SessionViewModel,
    guide: (String) -> Unit,
    editWeight: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val weight = if (row.weightKind == WeightKind.NONE) null else Weight.format(row.weightKg, row.weightKind, unit)
    GroupCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            DoneToggle(row.done, "Mark ${row.name} done", "done-$index") { scope.launch { vm.toggle(row.entryId) } }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(row.name, style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    StatChip(
                        row.repsText ?: listOfNotNull(row.sets, row.reps).joinToString("×"),
                        Modifier.align(Alignment.CenterVertically),
                    )
                    SecondaryButton(
                        weight ?: "Add weight",
                        editWeight,
                        Modifier.semantics { contentDescription = "Edit weight for ${row.name}, ${weight ?: "no weight yet"}" },
                    )
                }
            }
            IconButton(onClick = { guide(row.exerciseId) }, Modifier.semantics { contentDescription = "Guide for ${row.name}" }) {
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
        }
        NoteField(row.note, "Exercise note") { scope.launch { vm.setNote(row.entryId, it) } }
    }
}

/** 48 dp circle: lime with a check when done. */
@Composable
private fun DoneToggle(
    done: Boolean,
    label: String,
    tag: String,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (done) colors.primary else colors.surfaceContainerHigh)
            .then(if (done) Modifier else Modifier.border(2.dp, colors.outline, CircleShape))
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() })
            .testTag(tag)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (done) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.onPrimary)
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
    }, Modifier.fillMaxWidth(), label = { Text(label) })
}
