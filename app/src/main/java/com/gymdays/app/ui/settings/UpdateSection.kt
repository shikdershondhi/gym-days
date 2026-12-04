package com.gymdays.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.FileProvider
import com.gymdays.app.BuildConfig
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SessionProgress

@Composable
internal fun UpdateSection(vm: UpdateViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.installerClosed() }
    var showPermissionDialog by rememberSaveable { mutableStateOf(false) }

    when (val current = state) {
        UpdateState.Idle -> SecondaryButton("Check for updates", vm::check, Modifier.fillMaxWidth())
        UpdateState.Checking -> {
            Text("Checking for updates…", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        UpdateState.UpToDate -> {
            Text("You're on the latest version (${BuildConfig.VERSION_NAME})", style = MaterialTheme.typography.bodyMedium)
            SecondaryButton("Check for updates", vm::check, Modifier.fillMaxWidth())
        }
        is UpdateState.Available -> {
            Text("Version ${current.info.version} available", style = MaterialTheme.typography.titleSmall)
            if (current.info.notes.isNotBlank()) {
                Text(
                    current.info.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SecondaryButton("Download and install", { vm.download(current.info) }, Modifier.fillMaxWidth())
        }
        is UpdateState.Downloading -> {
            val progress = current.progress
            val label =
                when {
                    current.cancelling -> "Cancelling download…"
                    progress == null -> "Downloading update…"
                    else -> "Downloading update… $progress%"
                }
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else SessionProgress(progress, 100)
            SecondaryButton("Cancel download", vm::cancelDownload, Modifier.fillMaxWidth(), enabled = !current.cancelling)
        }
        is UpdateState.Ready -> {
            Text("Version ${current.info.version} is ready to install", style = MaterialTheme.typography.bodyMedium)
            SecondaryButton(
                "Install update",
                {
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
                },
                Modifier.fillMaxWidth(),
            )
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
            }
        }
        is UpdateState.Installing -> Text("Installing…", style = MaterialTheme.typography.bodyMedium)
        is UpdateState.Error -> {
            Text(current.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            SecondaryButton(
                "Retry",
                { if (current.info == null) vm.check() else vm.download(current.info) },
                Modifier.fillMaxWidth(),
            )
        }
    }
}
