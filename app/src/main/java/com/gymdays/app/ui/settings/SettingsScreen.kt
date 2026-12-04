package com.gymdays.app.ui.settings

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gymdays.app.BuildConfig
import com.gymdays.app.R
import com.gymdays.app.domain.ThemeMode
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.ScrollingScreen
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SectionHeader
import com.gymdays.app.ui.profile.UnitChoice
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun SettingsScreen(
    vm: SettingsViewModel,
    updateVm: UpdateViewModel,
    licenses: () -> Unit,
    onExport: () -> Unit,
    onRestore: (Uri) -> Unit,
) {
    val profile = vm.profile.collectAsState(null).value ?: return
    val themeMode by vm.themeMode.collectAsState(initial = null)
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
    ScrollingScreen("App settings") {
        SectionHeader("Appearance")
        GroupCard(Modifier.fillMaxWidth()) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { scope.launch { vm.setThemeMode(mode) } },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        enabled = themeMode != null,
                        colors =
                            SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                    ) {
                        Text(
                            when (mode) {
                                ThemeMode.SYSTEM -> "System"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.DARK -> "Dark"
                            },
                        )
                    }
                }
            }
        }
        SectionHeader("Units")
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
            UpdateSection(updateVm)
            Text(
                "Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.created_by),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.creator_name), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
