package com.gymdays.app.ui.importer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.gymdays.app.R
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.theme.Spacing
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
    ReadableWidth {
        Box(Modifier.fillMaxSize().padding(horizontal = screenGutter()), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                when (val s = state) {
                    ImportUiState.Loading, ImportUiState.Working ->
                        CircularProgressIndicator(
                            Modifier.align(Alignment.CenterHorizontally).semantics {
                                contentDescription =
                                    "Processing file"
                            },
                        )
                    is ImportUiState.RoutineReady -> {
                        GroupCard(Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(R.string.import_preview_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(s.name, style = MaterialTheme.typography.headlineMedium)
                            Text(stringResource(R.string.import_days_exercises, s.dayCount, s.exerciseCount))
                            s.author?.let { Text(stringResource(R.string.import_author, it)) }
                        }
                        PrimaryButton(stringResource(R.string.import_routine), vm::startImport, Modifier.fillMaxWidth())
                        SecondaryButton(stringResource(android.R.string.cancel), close, Modifier.fillMaxWidth())
                    }
                    is ImportUiState.BackupReady -> {
                        GroupCard(Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.import_backup_title), style = MaterialTheme.typography.headlineMedium)
                            Text(stringResource(R.string.import_backup_date, s.date))
                        }
                        PrimaryButton(stringResource(R.string.restore_ellipsis), vm::requestRestore, Modifier.fillMaxWidth())
                        SecondaryButton(stringResource(android.R.string.cancel), close, Modifier.fillMaxWidth())
                        if (confirming) RestoreDialog(vm, s.date)
                    }
                    is ImportUiState.Rejected -> Message(s.message, close)
                    is ImportUiState.Failed -> Message(s.message, close)
                    is ImportUiState.Imported -> LaunchedEffect(s) { onImported() }
                    is ImportUiState.Restored ->
                        if (s.warning == null) {
                            LaunchedEffect(s) { onRestored() }
                        } else {
                            Message(s.warning, onRestored, error = false)
                        }
                }
            }
        }
    }
}

@Composable
private fun Message(
    text: String,
    close: () -> Unit,
    error: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    GroupCard(Modifier.fillMaxWidth(), containerColor = if (error) colors.errorContainer else colors.surfaceContainer) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = if (error) colors.onErrorContainer else colors.onSurface)
    }
    PrimaryButton(stringResource(R.string.close), close, Modifier.fillMaxWidth())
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
