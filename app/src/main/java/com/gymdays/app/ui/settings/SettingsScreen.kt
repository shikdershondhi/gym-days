package com.gymdays.app.ui.settings

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gymdays.app.BuildConfig
import com.gymdays.app.ui.profile.UnitChoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    licenses: () -> Unit,
    onExport: () -> Unit,
    onRestore: (Uri) -> Unit,
) {
    val profile = vm.profile.collectAsState(null).value ?: return
    val busy by vm.busy.collectAsState()
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf("") }

    fun runAction(action: suspend () -> String?) {
        scope.launch {
            message =
                try {
                    action() ?: return@launch
                } catch (failure: CancellationException) {
                    throw failure
                } catch (_: Exception) {
                    "Action failed"
                }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        UnitChoice(profile.unit) { scope.launch { vm.setUnit(it) } }
        Button({ runAction(vm::refresh) }, enabled = !busy) { Text("Refresh exercise library") }
        Button({ runAction(vm::clearCache) }, enabled = !busy) { Text("Clear image cache") }
        Button({ runAction(vm::addCopy) }, enabled = !busy) { Text("Add a fresh copy of X-Treme 2-Month") }
        if (message.isNotEmpty()) Text(message)
        BackupSection(onExport, onRestore)
        Button(licenses) { Text("Licenses & credits") }
        Text("Version ${BuildConfig.VERSION_NAME}")
    }
}
