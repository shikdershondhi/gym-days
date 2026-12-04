package com.gymdays.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gymdays.app.R
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.SecondaryButton

/**
 * Backup controls for the Settings screen: share a full backup, or pick a `.gymdays` file to restore.
 * Picking only opens the import preview; nothing is replaced until the user confirms there.
 */
@Composable
fun BackupSection(
    onExport: () -> Unit,
    onRestoreFile: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onRestoreFile) }
    GroupCard(modifier) {
        Text(stringResource(R.string.backup_section_title), style = MaterialTheme.typography.titleMedium)
        SecondaryButton(stringResource(R.string.export_full_backup), onExport, Modifier.fillMaxWidth())
        SecondaryButton(stringResource(R.string.restore_from_file), { picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth())
    }
}
