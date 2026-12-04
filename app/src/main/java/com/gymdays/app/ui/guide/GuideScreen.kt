package com.gymdays.app.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymdays.app.ui.components.ExerciseImage
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ScrollingScreen
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SectionHeader
import com.gymdays.app.ui.components.StatChip
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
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
    ScrollingScreen(ui.name) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            ui.equipmentNote?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (ui.primaryMuscles.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ui.primaryMuscles.forEach { StatChip(it, accent = true) }
                }
            }
            if (ui.images.isNotEmpty()) {
                val pager = rememberPagerState { ui.images.size }
                HorizontalPager(
                    pager,
                    Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                ) { page ->
                    ExerciseImage(ui.images[page], "${ui.name}, frame ${page + 1} of ${ui.images.size}", Modifier.fillMaxSize())
                }
            }
            if (ui.cues.isNotEmpty()) {
                SectionHeader("Cues")
                GroupCard(Modifier.fillMaxWidth()) { ui.cues.forEach { Text("• $it", style = MaterialTheme.typography.bodyLarge) } }
            }
            if (ui.instructions.isNotEmpty()) {
                SectionHeader("Instructions")
                GroupCard(Modifier.fillMaxWidth()) {
                    ui.instructions.forEachIndexed {
                        index,
                        step,
                        ->
                        Text("${index + 1}. $step", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            SectionHeader("Video")
            val video = ui.video
            GroupCard(Modifier.fillMaxWidth()) {
                if (video != null) {
                    if (notPlayable) {
                        Text("This video can't be played inside the app.", style = MaterialTheme.typography.bodyLarge)
                        PrimaryButton("Open in YouTube", { openExternally(context, video.canonicalUrl) }, Modifier.fillMaxWidth())
                    } else {
                        YouTubePlayer(video, { notPlayable = true }, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium))
                    }
                    SecondaryButton("Remove video", { confirmRemove = true }, Modifier.fillMaxWidth())
                }
                SecondaryButton("Find on YouTube", { scope.launch { openExternally(context, vm.searchUrl()) } }, Modifier.fillMaxWidth())
                SecondaryButton("Paste video link", {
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
                }, Modifier.fillMaxWidth())
            }
            SecondaryButton(
                "History",
                { history(vm.exerciseId) },
                Modifier.fillMaxWidth().semantics { contentDescription = "History for ${ui.name}" },
            )
        }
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
