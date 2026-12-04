package com.gymdays.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.gymdays.app.R
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.ScreenHeader
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.theme.Spacing

@Composable
fun LicensesScreen() {
    val resources = LocalContext.current.resources
    val paragraphs =
        remember(resources) {
            resources.openRawResource(R.raw.third_party_notices).bufferedReader().use { it.readText().trim().split("\n\n") }
        }
    ReadableWidth {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = screenGutter(), vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item { ScreenHeader("Licenses & credits") }
            item {
                GroupCard(Modifier.fillMaxWidth()) {
                    credits.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            items(paragraphs) { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private val credits =
    listOf(
        "Free Exercise DB · Unlicense\nExercise catalog by yuhonas and contributors.",
        "Open Exercise Illustrations · CC0-1.0\nExercise artwork by hitmanrepo.",
        "android-youtube-player · MIT\nEmbedded player by Pierfrancesco Soffritti and contributors.",
        "AndroidX · Apache-2.0\nCompose, Navigation, Room and DataStore by the Android Open Source Project.",
        "Protocol Buffers · BSD-3-Clause\nGoogle serialization runtime bundled with DataStore.",
        "Coil and coil-network-okhttp 3.6.3 · Apache-2.0\nImage loading and network integration by Coil contributors.",
        "OkHttp 4.12.0 and Okio · Apache-2.0\nHTTP and I/O libraries by Square.",
        "Kotlin, kotlinx and Compose Multiplatform · Apache-2.0\nJetBrains runtime, coroutines and serialization.",
        "Hilt and Dagger · Apache-2.0\nDependency injection by Google.",
        "Accompanist and Guava ListenableFuture · Apache-2.0\nGoogle drawable and concurrency utilities.",
        "javax.inject and jakarta.inject · Apache-2.0\nStandard dependency injection APIs.",
        "JSR-305 and JSpecify · Apache-2.0\nStatic analysis annotations from FindBugs and JSpecify.",
    )
