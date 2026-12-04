package com.gymdays.app.ui.importer

import android.content.Intent
import androidx.lifecycle.ViewModel
import com.gymdays.app.data.io.ExportShare
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ShareViewModel
    @Inject
    constructor(
        private val exporter: ExportShare,
    ) : ViewModel() {
        suspend fun routineChooser(
            routineId: String,
            title: String,
        ): Intent = exporter.chooser(exporter.routineFile(routineId), title)

        suspend fun backupChooser(title: String): Intent = exporter.chooser(exporter.backupFile(), title)
    }
