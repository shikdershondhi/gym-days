package com.gymdays.app.ui.importer

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymdays.app.data.io.ExportShare
import com.gymdays.app.data.io.ImportError
import com.gymdays.app.data.io.ImportFailedException
import com.gymdays.app.data.io.ImportService
import com.gymdays.app.data.io.ReadResult
import com.gymdays.app.data.io.RestoreProfileException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

sealed interface ImportUiState {
    data object Loading : ImportUiState

    data class RoutineReady(
        val name: String,
        val author: String?,
        val dayCount: Int,
        val exerciseCount: Int,
    ) : ImportUiState

    data class BackupReady(
        val date: String,
    ) : ImportUiState

    data class Rejected(
        val message: String,
    ) : ImportUiState

    data object Working : ImportUiState

    data class Imported(
        val routineId: String,
    ) : ImportUiState

    /** The backup replaced the data; [warning] is set when only the profile fields could not be saved. */
    data class Restored(
        val warning: String?,
    ) : ImportUiState

    data class Failed(
        val message: String,
    ) : ImportUiState
}

@HiltViewModel
class ImportViewModel
    @Inject
    constructor(
        state: SavedStateHandle,
        private val service: ImportService,
        private val exporter: ExportShare,
    ) : ViewModel() {
        private val uri = state.get<String>("uri")?.let(Uri::parse)
        private val current = MutableStateFlow<ImportUiState>(ImportUiState.Loading)
        val state: StateFlow<ImportUiState> = current.asStateFlow()
        private val confirming = MutableStateFlow(false)

        /** True while the "replace ALL data?" dialog is showing; [confirmRestore] does nothing unless this is set. */
        val confirmingRestore: StateFlow<Boolean> = confirming.asStateFlow()
        private var staged: ReadResult? = null

        private var loading = false

        /**
         * Reads and validates the document once, in the ViewModel's scope so leaving composition cannot cancel it half way.
         * Calls while a load is running, or after one finished (recomposition, rotation), are ignored.
         */
        fun load() {
            if (loading || staged != null || current.value != ImportUiState.Loading) return
            loading = true
            viewModelScope.launch {
                try {
                    loadNow()
                } finally {
                    loading = false
                }
            }
        }

        private suspend fun loadNow() {
            val source = uri
            if (source == null) {
                current.value = ImportUiState.Rejected(ImportError.NOT_GYMDAYS.message)
                return
            }
            val result =
                try {
                    service.preview(source)
                } catch (failure: CancellationException) {
                    throw failure
                } catch (_: Exception) {
                    ReadResult.Rejected(ImportError.CORRUPT)
                }
            staged = result
            current.value =
                when (result) {
                    is ReadResult.Routine ->
                        ImportUiState.RoutineReady(
                            result.file.routine.name,
                            result.file.routine.author,
                            result.file.routine.days.size,
                            result.file.routine.days
                                .flatMap { it.exercises }
                                .size,
                        )
                    is ReadResult.Backup -> ImportUiState.BackupReady(backupDate(result.manifest.createdAt))
                    is ReadResult.Rejected -> ImportUiState.Rejected(result.reason.message)
                }
        }

        suspend fun confirmImport() {
            val result = staged as? ReadResult.Routine ?: return
            if (current.value !is ImportUiState.RoutineReady) return
            current.value = ImportUiState.Working
            current.value =
                try {
                    ImportUiState.Imported(service.importRoutine(result))
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Exception) {
                    ImportUiState.Failed(readable(failure))
                }
            staged = null
        }

        /**
         * Runs the import in the ViewModel's scope. The screen must call this, not [confirmImport] from a composition-scoped
         * coroutine: the "Import" button leaves composition the moment the state becomes Working, which would cancel the work.
         */
        fun startImport() {
            viewModelScope.launch { confirmImport() }
        }

        /** Same reasoning as [startImport]: the restore must outlive the confirmation dialog that triggers it. */
        fun startRestore() {
            viewModelScope.launch { confirmRestore() }
        }

        fun requestRestore() {
            if (current.value is ImportUiState.BackupReady) confirming.value = true
        }

        fun cancelRestore() {
            confirming.value = false
        }

        /** Creates a share-sheet intent for a backup of the current data, so the user can keep it before replacing it. */
        suspend fun exportCurrentData(title: String): Intent = exporter.chooser(exporter.backupFile(), title)

        suspend fun confirmRestore() {
            val result = staged as? ReadResult.Backup ?: return
            if (!confirming.value || current.value !is ImportUiState.BackupReady) return
            confirming.value = false
            current.value = ImportUiState.Working
            current.value =
                try {
                    service.restoreBackup(result)
                    ImportUiState.Restored(null)
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: RestoreProfileException) {
                    ImportUiState.Restored(failure.message)
                } catch (failure: Exception) {
                    ImportUiState.Failed(readable(failure))
                }
            staged = null
        }

        /** Drops the staged files when the user backs out. */
        fun close() {
            staged?.let(service::discard)
            staged = null
        }

        override fun onCleared() = close()

        private fun readable(failure: Exception) =
            if (failure is ImportFailedException) failure.message.orEmpty() else "Something went wrong. Nothing was changed."

        private fun backupDate(createdAt: String): String =
            runCatching {
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(Instant.parse(createdAt).atZone(ZoneId.systemDefault()))
            }.getOrDefault("an unknown date")
    }
