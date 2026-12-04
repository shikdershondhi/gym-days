package com.gymdays.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.gymdays.app.BuildConfig
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SessionProgress
import com.gymdays.app.ui.theme.Spacing

@Composable
internal fun UpdateSection(vm: UpdateViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.installerClosed() }
    var showPermissionDialog by rememberSaveable { mutableStateOf(false) }

    SecondaryButton(
        if (state == UpdateState.Checking) "Checking…" else "Check for updates",
        vm::check,
        Modifier.fillMaxWidth(),
        enabled = state == UpdateState.Idle,
    )
    when (val current = state) {
        UpdateState.Idle, UpdateState.Checking, is UpdateState.Installing -> Unit
        UpdateState.UpToDate ->
            AlertDialog(
                onDismissRequest = vm::dismiss,
                title = { Text("You're up to date") },
                text = { Text("Gym Days ${BuildConfig.VERSION_NAME} is the latest version.") },
                confirmButton = { TextButton(vm::dismiss) { Text("OK") } },
            )
        is UpdateState.Available ->
            AlertDialog(
                onDismissRequest = vm::dismiss,
                title = { Text("Update available") },
                text = {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Text("Version ${current.info.version}")
                        if (current.info.notes.isNotBlank()) Text(current.info.notes)
                    }
                },
                confirmButton = {
                    TextButton({ vm.download(current.info) }) { Text("Download and install") }
                },
                dismissButton = { TextButton(vm::dismiss) { Text("Later") } },
            )
        is UpdateState.Downloading -> DownloadProgressDialog(current, vm::cancelDownload)
        is UpdateState.Ready ->
            if (showPermissionDialog) {
                AlertDialog(
                    onDismissRequest = { showPermissionDialog = false },
                    title = { Text("Allow Gym Days to install updates") },
                    text = { Text("In Android Settings, allow installs from Gym Days. Then return here and tap Install update.") },
                    confirmButton = {
                        TextButton({
                            showPermissionDialog = false
                            val intent =
                                Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                            try {
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                vm.installFailed(current, "Android could not open the install permission settings.")
                            } catch (_: SecurityException) {
                                vm.installFailed(current, "Android blocked the install permission settings.")
                            }
                        }) {
                            Text("Open Android Settings")
                        }
                    },
                    dismissButton = { TextButton({ showPermissionDialog = false }) { Text("Cancel") } },
                )
            } else {
                AlertDialog(
                    onDismissRequest = vm::dismiss,
                    title = { Text("Update ready") },
                    text = { Text("Version ${current.info.version} is ready to install.") },
                    confirmButton = {
                        TextButton({
                            if (!current.apk.isFile) {
                                vm.installFailed(current, "The downloaded APK is missing. Download it again.")
                            } else if (!context.packageManager.canRequestPackageInstalls()) {
                                showPermissionDialog = true
                            } else {
                                try {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", current.apk)
                                    val intent =
                                        Intent(Intent.ACTION_VIEW)
                                            .setDataAndType(uri, "application/vnd.android.package-archive")
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    vm.installing(current)
                                    installer.launch(intent)
                                } catch (_: ActivityNotFoundException) {
                                    vm.installFailed(current, "Android could not open the package installer.")
                                } catch (_: SecurityException) {
                                    vm.installFailed(current, "Android blocked the package installer.")
                                }
                            }
                        }) {
                            Text("Install update")
                        }
                    },
                    dismissButton = { TextButton(vm::dismiss) { Text("Close") } },
                )
            }
        is UpdateState.Error ->
            AlertDialog(
                onDismissRequest = vm::dismiss,
                title = { Text("Update error") },
                text = { Text(current.message) },
                confirmButton = {
                    TextButton({ if (current.info == null) vm.check() else vm.download(current.info) }) { Text("Retry") }
                },
                dismissButton = { TextButton(vm::dismiss) { Text("Close") } },
            )
    }
}

@Composable
private fun DownloadProgressDialog(
    state: UpdateState.Downloading,
    cancel: () -> Unit,
) {
    val progress = state.progress
    val title = if (state.cancelling) "Cancelling download…" else "Downloading update…"
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (progress == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    SessionProgress(progress, 100)
                    Text("$progress%")
                }
            }
        },
        confirmButton = { TextButton(cancel, enabled = !state.cancelling) { Text("Cancel") } },
    )
}
