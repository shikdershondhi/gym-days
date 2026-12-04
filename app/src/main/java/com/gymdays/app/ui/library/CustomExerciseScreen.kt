package com.gymdays.app.ui.library

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.gymdays.app.R
import com.gymdays.app.data.io.ImageSanitizer
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_TEXT
import com.gymdays.app.ui.components.ExerciseImage
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ScrollingScreen
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SectionHeader
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun CustomExerciseScreen(
    vm: CustomExerciseViewModel,
    done: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var cues by rememberSaveable { mutableStateOf("") }
    var video by rememberSaveable { mutableStateOf("") }
    val photos by vm.draftPhotos.collectAsState()
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var photoError by rememberSaveable { mutableStateOf(false) }
    val error by vm.error.collectAsState()

    fun importPhoto(
        uri: Uri,
        temporary: File? = null,
    ) {
        busy = true
        photoError = false
        scope.launch {
            val ref = "media/${UUID.randomUUID()}.jpg"
            try {
                val success =
                    withContext(Dispatchers.IO) {
                        context.contentResolver
                            .openInputStream(
                                uri,
                            )?.use { ImageSanitizer.sanitize(it, File(context.filesDir, ref)).isSuccess } ==
                            true
                    }
                if (success) vm.keepPhoto(ref) else photoError = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                photoError = true
            } finally {
                if (ref !in vm.draftPhotos.value) File(context.filesDir, ref).delete()
                temporary?.delete()
                busy = false
            }
        }
    }

    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { importPhoto(it) }
        }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val file = capture?.let { File(context.cacheDir, "capture/$it") }
            capture = null
            if (file != null) {
                if (ok) importPhoto(FileProvider.getUriForFile(context, "${context.packageName}.files", file), file) else file.delete()
            }
        }
    ScrollingScreen("Custom exercise") {
        GroupCard(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                name,
                { name = it.take(MAX_NAME) },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.field_name)) },
            )
            OutlinedTextField(
                cues,
                { cues = it.take(MAX_TEXT) },
                Modifier.fillMaxWidth(),
                minLines = 3,
                label = { Text(stringResource(R.string.custom_cues)) },
            )
            OutlinedTextField(video, { video = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.custom_video)) })
        }
        SectionHeader("Photos")
        GroupCard(Modifier.fillMaxWidth()) {
            photos.forEachIndexed { index, ref ->
                ExerciseImage(ref, stringResource(R.string.photo_number, index + 1), Modifier.size(96.dp).clip(MaterialTheme.shapes.medium))
                SecondaryButton(stringResource(R.string.remove_photo, index + 1), { vm.removePhoto(ref) }, enabled = !busy)
            }
            SecondaryButton(
                stringResource(R.string.pick_photo),
                { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                Modifier.fillMaxWidth(),
                enabled = !busy && photos.size < 4,
            )
            SecondaryButton(
                stringResource(R.string.capture_photo),
                {
                    val dir = File(context.cacheDir, "capture")
                    dir.mkdirs()
                    val file = File(dir, "${UUID.randomUUID()}.jpg")
                    capture = file.name
                    try {
                        camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", file))
                    } catch (
                        _: ActivityNotFoundException,
                    ) {
                        capture = null
                        photoError = true
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = !busy && photos.size < 4,
            )
            if (photoError) Text(stringResource(R.string.photo_failed), color = MaterialTheme.colorScheme.error)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = Spacing.sm)) }
        PrimaryButton(
            stringResource(R.string.add_exercise),
            {
                busy = true
                scope.launch { if (vm.save(name, cues, photos, video)) done() else busy = false }
            },
            Modifier.fillMaxWidth().padding(top = Spacing.md),
            enabled = !busy,
        )
    }
}
