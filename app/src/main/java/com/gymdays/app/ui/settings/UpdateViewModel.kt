package com.gymdays.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymdays.app.data.update.UpdateException
import com.gymdays.app.data.update.UpdateInfo
import com.gymdays.app.data.update.UpdateRepository
import com.gymdays.app.data.update.UpdateResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import javax.inject.Inject

internal sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data object UpToDate : UpdateState

    data class Available(
        val info: UpdateInfo,
    ) : UpdateState

    data class Downloading(
        val progress: Int? = null,
        val cancelling: Boolean = false,
    ) : UpdateState

    data class Ready(
        val info: UpdateInfo,
        val apk: File,
    ) : UpdateState

    data class Installing(
        val ready: Ready,
    ) : UpdateState

    data class Error(
        val message: String,
        val info: UpdateInfo? = null,
    ) : UpdateState
}

@HiltViewModel
internal class UpdateViewModel
    @Inject
    constructor(
        private val repository: UpdateRepository,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<UpdateState>(UpdateState.Idle)
        val state = mutableState.asStateFlow()
        private var work: Job? = null

        fun dismiss() {
            when (mutableState.value) {
                UpdateState.UpToDate, is UpdateState.Available, is UpdateState.Ready, is UpdateState.Error ->
                    mutableState.value = UpdateState.Idle
                else -> Unit
            }
        }

        fun check() {
            if (work?.isActive == true) return
            mutableState.value = UpdateState.Checking
            work =
                viewModelScope.launch {
                    mutableState.value =
                        when (val result = repository.check()) {
                            UpdateResult.UpToDate -> UpdateState.UpToDate
                            is UpdateResult.Available -> UpdateState.Available(result.info)
                            is UpdateResult.Failed -> UpdateState.Error(result.reason)
                        }
                }
        }

        fun download(info: UpdateInfo) {
            if (work?.isActive == true) return
            mutableState.value = UpdateState.Downloading()
            work =
                viewModelScope.launch {
                    mutableState.value =
                        try {
                            val apk =
                                repository.download(info) { progress ->
                                    mutableState.update { state ->
                                        if (state is UpdateState.Downloading && !state.cancelling) {
                                            state.copy(progress = progress)
                                        } else {
                                            state
                                        }
                                    }
                                }
                            UpdateState.Ready(info, apk)
                        } catch (failure: CancellationException) {
                            mutableState.value = UpdateState.Available(info)
                            throw failure
                        } catch (failure: UpdateException) {
                            UpdateState.Error(failure.message.orEmpty(), info)
                        } catch (_: IOException) {
                            UpdateState.Error("Could not download the update. Try again.", info)
                        } catch (_: IllegalArgumentException) {
                            UpdateState.Error("GitHub returned invalid update information.", info)
                        }
                }
        }

        fun cancelDownload() {
            val state = mutableState.value as? UpdateState.Downloading ?: return
            mutableState.value = state.copy(cancelling = true)
            work?.cancel()
        }

        fun installing(ready: UpdateState.Ready) {
            mutableState.value = UpdateState.Installing(ready)
        }

        fun installerClosed() {
            val installing = mutableState.value as? UpdateState.Installing ?: return
            mutableState.value = installing.ready
        }

        fun installFailed(
            ready: UpdateState.Ready,
            message: String,
        ) {
            mutableState.value = UpdateState.Error(message, ready.info)
        }
    }
