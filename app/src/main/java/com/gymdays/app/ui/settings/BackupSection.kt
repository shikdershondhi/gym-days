package com.gymdays.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gymdays.app.R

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
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.backup_section_title), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = onExport) { Text(stringResource(R.string.export_full_backup)) }
        OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.restore_from_file)) }
    }
}
