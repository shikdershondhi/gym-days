package com.gymdays.app.ui.routines

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymdays.app.R
import com.gymdays.app.data.io.MAX_NAME
import kotlinx.coroutines.launch

@Composable
fun RoutinesScreen(
    vm: RoutinesViewModel,
    open: (String) -> Unit,
    onShare: (String) -> Unit = {},
    onImport: (Uri) -> Unit = {},
) {
    val cards by vm.cards.collectAsState(emptyList())
    val pending by vm.pendingDelete.collectAsState()
    val scope = rememberCoroutineScope()
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onImport) }
    Scaffold(floatingActionButton = {
        FloatingActionButton(onClick = { naming = "" }) { Text(stringResource(R.string.new_routine)) }
    }) { padding ->
        LazyColumn(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Action(stringResource(R.string.import_routine)) { picker.launch(arrayOf("*/*")) } }
            if (cards.isEmpty()) item { Text("No routines yet. Choose New routine or import a routine.") }
            items(cards, key = { it.routine.id }) { card ->
                val item = card.routine
                var menu by remember { mutableStateOf(false) }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Action(item.name) { open(item.id) }
                        Text(stringResource(R.string.day_count, card.days.size))
                        if (item.isActive) {
                            AssistChip(
                                onClick = { open(item.id) },
                                label = { Text(stringResource(R.string.active_routine)) },
                            )
                        }
                        TextButton(
                            onClick = { menu = true },
                            modifier =
                                Modifier.semantics {
                                    contentDescription =
                                        "Options for ${item.name}"
                                },
                        ) {
                            Text(stringResource(R.string.options))
                        }
                        DropdownMenu(menu, { menu = false }) {
                            listOf(
                                R.string.set_active,
                                R.string.share_routine,
                                R.string.duplicate_routine,
                                R.string.rename_routine,
                                R.string.delete_routine,
                            ).forEach { action ->
                                DropdownMenuItem(text = { Text(stringResource(action)) }, onClick = {
                                    menu = false
                                    when (action) {
                                        R.string.set_active -> scope.launch { vm.setActive(item.id) }
                                        R.string.share_routine -> onShare(item.id)
                                        R.string.duplicate_routine -> scope.launch { vm.duplicate(item.id) }
                                        R.string.rename_routine -> naming = item.id
                                        else -> vm.requestDelete(item)
                                    }
                                })
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.size(80.dp)) }
        }
    }
    naming?.let { id ->
        NameDialog(
            stringResource(if (id.isEmpty()) R.string.new_routine else R.string.rename_routine),
            cards
                .find {
                    it.routine.id == id
                }?.routine
                ?.name
                .orEmpty(),
            {
                naming =
                    null
            },
        ) {
            naming = null
            scope.launch { if (id.isEmpty()) open(vm.create(it)) else vm.rename(id, it) }
        }
    }
    pending?.let {
        ConfirmDialog(stringResource(R.string.routine_delete_warning, it.name), vm::cancelDelete) { scope.launch { vm.confirmDelete() } }
    }
}

@Composable
internal fun Action(
    label: String,
    enabled: Boolean = true,
    click: () -> Unit,
) {
    TextButton(onClick = click, enabled = enabled) { Text(label) }
}

@Composable
internal fun ConfirmDialog(
    message: String,
    cancel: () -> Unit,
    confirm: () -> Unit,
) {
    AlertDialog(onDismissRequest = cancel, text = {
        Text(message)
    }, confirmButton = {
        Action(stringResource(R.string.delete_routine), click = confirm)
    }, dismissButton = { Action(stringResource(android.R.string.cancel), click = cancel) })
}

@Composable
internal fun NameDialog(
    title: String,
    initial: String,
    cancel: () -> Unit,
    save: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = cancel, title = {
        Text(title)
    }, text = {
        OutlinedTextField(name, { name = it.take(MAX_NAME) }, label = { Text(stringResource(R.string.field_name)) }, singleLine = true)
    }, confirmButton = {
        Action(
            stringResource(android.R.string.ok),
            name.isNotBlank() && name.length <= MAX_NAME,
        ) { save(name) }
    }, dismissButton = { Action(stringResource(android.R.string.cancel), click = cancel) })
}
