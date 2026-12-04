package com.gymdays.app.ui.settings

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.gymdays.app.BuildConfig
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.ScrollingScreen
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SectionHeader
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
    ScrollingScreen("Settings") {
        GroupCard(Modifier.fillMaxWidth()) { UnitChoice(profile.unit) { scope.launch { vm.setUnit(it) } } }
        SectionHeader("Exercise library")
        GroupCard(Modifier.fillMaxWidth()) {
            SecondaryButton("Refresh exercise library", { runAction(vm::refresh) }, Modifier.fillMaxWidth(), enabled = !busy)
            SecondaryButton("Clear image cache", { runAction(vm::clearCache) }, Modifier.fillMaxWidth(), enabled = !busy)
            SecondaryButton("Add a fresh copy of X-Treme 2-Month", { runAction(vm::addCopy) }, Modifier.fillMaxWidth(), enabled = !busy)
            if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium)
        }
        SectionHeader("Backup")
        BackupSection(onExport, onRestore, Modifier.fillMaxWidth())
        SectionHeader("About")
        GroupCard(Modifier.fillMaxWidth()) {
            SecondaryButton("Licenses & credits", licenses, Modifier.fillMaxWidth())
            Text(
                "Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
