package com.gymdays.app.ui.routines

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymdays.app.R
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.ui.components.EmptyState
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.ScreenHeader
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.StatChip
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.theme.Spacing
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
    val messages = remember { SnackbarHostState() }
    val switchFirst = stringResource(R.string.switch_routine_first)
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onImport) }
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(messages) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { naming = "" },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Text(stringResource(R.string.new_routine), style = MaterialTheme.typography.labelLarge) }
        },
    ) { padding ->
        ReadableWidth(Modifier.padding(padding)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = screenGutter(), end = screenGutter(), bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                item {
                    ScreenHeader(
                        "Your routines",
                        action = { SecondaryButton(stringResource(R.string.import_routine), { picker.launch(arrayOf("*/*")) }) },
                    )
                }
                if (cards.isEmpty()) {
                    item { EmptyState("No routines yet", "Choose New routine or import a routine.") }
                }
                items(cards, key = { it.routine.id }) { card ->
                    val item = card.routine
                    var menu by remember { mutableStateOf(false) }
                    GroupCard(Modifier.fillMaxWidth(), onClick = { open(item.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.day_count, card.days.size),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (item.isActive) StatChip(stringResource(R.string.active_routine), accent = true)
                            }
                            Box {
                                IconButton(
                                    onClick = { menu = true },
                                    modifier = Modifier.semantics { contentDescription = "Options for ${item.name}" },
                                ) { Icon(painterResource(R.drawable.ic_more_vert), contentDescription = null) }
                                DropdownMenu(menu, { menu = false }) {
                                    listOf(
                                        R.string.set_active,
                                        R.string.share_routine,
                                        R.string.duplicate_routine,
                                        R.string.rename_routine,
                                    ).forEach { action ->
                                        DropdownMenuItem(text = { Text(stringResource(action)) }, onClick = {
                                            menu = false
                                            when (action) {
                                                R.string.set_active -> scope.launch { vm.setActive(item.id) }
                                                R.string.share_routine -> onShare(item.id)
                                                R.string.duplicate_routine -> scope.launch { vm.duplicate(item.id) }
                                                R.string.rename_routine -> naming = item.id
                                            }
                                        })
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(stringResource(R.string.delete_routine_menu))
                                                if (item.isActive) Text(switchFirst, style = MaterialTheme.typography.bodySmall)
                                            }
                                        },
                                        enabled = !item.isActive,
                                        onClick = {
                                            menu = false
                                            vm.requestDelete(item)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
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
        ConfirmDialog(stringResource(R.string.routine_delete_warning, it.name), vm::cancelDelete) {
            scope.launch { if (!vm.confirmDelete()) messages.showSnackbar(switchFirst) }
        }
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
