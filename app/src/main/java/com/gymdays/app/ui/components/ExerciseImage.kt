package com.gymdays.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.compose.SubcomposeAsyncImage
import com.gymdays.app.domain.ImageUrlPolicy
import java.io.File

private const val ASSET_SCHEME = "asset://"

/** Maps the app's `asset://` refs onto the APK assets folder; every other ref is passed through untouched. */
internal fun imageModel(ref: String): String =
    if (ref.startsWith(ASSET_SCHEME)) "file:///android_asset/" + ref.removePrefix(ASSET_SCHEME) else ref

@Composable
fun ExerciseImage(
    ref: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    SubcomposeAsyncImage(
        model = if (ImageUrlPolicy.isLocalPhoto(ref)) File(LocalContext.current.filesDir, ref) else imageModel(ref),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        loading = { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() } },
        error = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .semantics { this.contentDescription = "Image unavailable" },
                Alignment.Center,
            ) { Text("Image unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        },
    )
}
