package com.gymdays.app.ui.importer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymdays.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ImportPreviewScreen(
    vm: ImportViewModel,
    onClose: () -> Unit,
    onImported: () -> Unit,
    onRestored: () -> Unit,
) {
    val state by vm.state.collectAsState()
    val confirming by vm.confirmingRestore.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    val close = {
        vm.close()
        onClose()
    }
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (val s = state) {
                ImportUiState.Loading, ImportUiState.Working ->
                    CircularProgressIndicator(
                        Modifier.semantics {
                            contentDescription =
                                "Processing file"
                        },
                    )
                is ImportUiState.RoutineReady -> {
                    Text(stringResource(R.string.import_preview_title), style = MaterialTheme.typography.labelLarge)
                    Text(s.name, style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.import_days_exercises, s.dayCount, s.exerciseCount))
                    s.author?.let { Text(stringResource(R.string.import_author, it)) }
                    Button(onClick = vm::startImport) { Text(stringResource(R.string.import_routine)) }
                    OutlinedButton(onClick = close) { Text(stringResource(android.R.string.cancel)) }
                }
                is ImportUiState.BackupReady -> {
                    Text(stringResource(R.string.import_backup_title), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.import_backup_date, s.date))
                    Button(onClick = vm::requestRestore) { Text(stringResource(R.string.restore_ellipsis)) }
                    OutlinedButton(onClick = close) { Text(stringResource(android.R.string.cancel)) }
                    if (confirming) RestoreDialog(vm, s.date)
                }
                is ImportUiState.Rejected -> Message(s.message, close)
                is ImportUiState.Failed -> Message(s.message, close)
                is ImportUiState.Imported -> LaunchedEffect(s) { onImported() }
                is ImportUiState.Restored ->
                    if (s.warning == null) {
                        LaunchedEffect(s) { onRestored() }
                    } else {
                        Message(s.warning, onRestored)
                    }
            }
        }
    }
}

@Composable
private fun Message(
    text: String,
    close: () -> Unit,
) {
    Text(text, style = MaterialTheme.typography.bodyLarge)
    Button(onClick = close) { Text(stringResource(R.string.close)) }
}

@Composable
private fun RestoreDialog(
    vm: ImportViewModel,
    date: String,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val title = stringResource(R.string.share_chooser_title)
    AlertDialog(
        onDismissRequest = vm::cancelRestore,
        text = { Text(stringResource(R.string.restore_dialog, date)) },
        confirmButton = {
            Column {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            context.startActivity(vm.exportCurrentData(title))
                        } catch (failure: CancellationException) {
                            throw failure
                        } catch (_: Exception) {
                            // The dialog stays open; the user can still pick "Restore anyway" or cancel.
                        }
                    }
                }) { Text(stringResource(R.string.export_first)) }
                TextButton(onClick = vm::startRestore) { Text(stringResource(R.string.restore_anyway)) }
            }
        },
        dismissButton = { TextButton(onClick = vm::cancelRestore) { Text(stringResource(android.R.string.cancel)) } },
    )
}
