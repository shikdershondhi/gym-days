package com.gymdays.app.ui.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymdays.app.ui.components.ExerciseImage
import kotlinx.coroutines.launch

@Composable
fun GuideScreen(
    vm: GuideViewModel,
    history: (String) -> Unit,
    message: (String) -> Unit,
) {
    val state by vm.ui.collectAsState(initial = null)
    val ui = state ?: return
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var confirmRemove by remember { mutableStateOf(false) }
    var notPlayable by remember(ui.video) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(ui.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        ui.equipmentNote?.let { Text(it) }
        if (ui.primaryMuscles.isNotEmpty()) Text("Muscles: " + ui.primaryMuscles.joinToString(", "))
        if (ui.images.isNotEmpty()) {
            val pager = rememberPagerState { ui.images.size }
            HorizontalPager(pager, Modifier.fillMaxWidth().height(240.dp)) { page ->
                ExerciseImage(ui.images[page], "${ui.name}, frame ${page + 1} of ${ui.images.size}", Modifier.fillMaxSize())
            }
        }
        if (ui.cues.isNotEmpty()) {
            Text("Cues", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            ui.cues.forEach { Text("• $it") }
        }
        if (ui.instructions.isNotEmpty()) {
            Text("Instructions", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            ui.instructions.forEachIndexed { index, step -> Text("${index + 1}. $step") }
        }
        Text("Video", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        val video = ui.video
        if (video != null) {
            if (notPlayable) {
                Text("This video can't be played inside the app.")
                Button(onClick = { openExternally(context, video.canonicalUrl) }) { Text("Open in YouTube") }
            } else {
                YouTubePlayer(video, { notPlayable = true }, Modifier.fillMaxWidth())
            }
            TextButton(onClick = { confirmRemove = true }) { Text("Remove video") }
        }
        OutlinedButton(onClick = { scope.launch { openExternally(context, vm.searchUrl()) } }) { Text("Find on YouTube") }
        OutlinedButton(onClick = {
            scope.launch {
                // The clipboard is read only here, on an explicit tap.
                val text =
                    clipboard
                        .getClipEntry()
                        ?.clipData
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)
                        ?.text
                        ?.toString()
                        .orEmpty()
                if (!vm.pasteLink(text)) message("That's not a YouTube link")
            }
        }) { Text("Paste video link") }
        OutlinedButton(
            onClick = { history(vm.exerciseId) },
            modifier = Modifier.semantics { contentDescription = "History for ${ui.name}" },
        ) { Text("History") }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove video?") },
            text = { Text("The pinned video is removed from this exercise.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    scope.launch { vm.removeVideo() }
                }) { Text("Remove video") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}
