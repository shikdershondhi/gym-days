package com.gymdays.app.ui.components

import android.database.sqlite.SQLiteException
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.gymdays.app.R
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun DeleteSessionDialog(
    day: String,
    date: LocalDate,
    dismiss: () -> Unit,
    delete: suspend () -> Unit,
    deleted: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!deleting) dismiss() },
        title = { Text(stringResource(R.string.delete_session)) },
        text = {
            Text(
                if (failed) {
                    stringResource(R.string.delete_session_failed)
                } else {
                    stringResource(R.string.delete_session_warning, day, date.toString())
                },
            )
        },
        confirmButton = {
            TextButton(
                enabled = !deleting,
                onClick = {
                    deleting = true
                    scope.launch {
                        try {
                            delete()
                        } catch (_: SQLiteException) {
                            failed = true
                            deleting = false
                            return@launch
                        }
                        deleted()
                    }
                },
            ) { Text(stringResource(R.string.delete_session)) }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !deleting) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
