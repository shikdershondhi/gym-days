package com.gymdays.app.data.io

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.gymdays.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** Creates export files under `cacheDir/exports/` and hands them to other apps through the FileProvider only. */
class ExportShare
    @Inject
    constructor(
        private val writer: GymDaysWriter,
        @ApplicationContext private val context: Context,
    ) {
        private val dir get() = File(context.cacheDir, "exports")

        suspend fun routineFile(routineId: String): File = writer.exportRoutine(routineId, dir)

        suspend fun backupFile(): File = writer.exportBackup(dir)

        /** `ACTION_SEND` chooser carrying a read-only grant for [file]; no file path or `file://` URI is ever exposed. */
        fun chooser(
            file: File,
            title: String,
        ): Intent {
            val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.files", file)
            val send =
                Intent(Intent.ACTION_SEND).apply {
                    type = "application/octet-stream"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri(file.name, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            return Intent.createChooser(send, title)
        }
    }
