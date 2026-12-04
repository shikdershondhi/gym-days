package com.gymdays.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gymdays.app.R

@Composable
fun LicensesScreen() {
    val resources = LocalContext.current.resources
    val paragraphs =
        remember(resources) {
            resources.openRawResource(R.raw.third_party_notices).bufferedReader().use { it.readText().trim().split("\n\n") }
        }
    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Licenses & credits")
                Text("Free Exercise DB · Unlicense\nExercise catalog by yuhonas and contributors.")
                Text("Open Exercise Illustrations · CC0-1.0\nExercise artwork by hitmanrepo.")
                Text("android-youtube-player · MIT\nEmbedded player by Pierfrancesco Soffritti and contributors.")
                Text("AndroidX · Apache-2.0\nCompose, Navigation, Room and DataStore by the Android Open Source Project.")
                Text("Protocol Buffers · BSD-3-Clause\nGoogle serialization runtime bundled with DataStore.")
                Text("Coil and coil-network-okhttp 3.6.3 · Apache-2.0\nImage loading and network integration by Coil contributors.")
                Text("OkHttp 4.12.0 and Okio · Apache-2.0\nHTTP and I/O libraries by Square.")
                Text("Kotlin, kotlinx and Compose Multiplatform · Apache-2.0\nJetBrains runtime, coroutines and serialization.")
                Text("Hilt and Dagger · Apache-2.0\nDependency injection by Google.")
                Text("Accompanist and Guava ListenableFuture · Apache-2.0\nGoogle drawable and concurrency utilities.")
                Text("javax.inject and jakarta.inject · Apache-2.0\nStandard dependency injection APIs.")
                Text("JSR-305 and JSpecify · Apache-2.0\nStatic analysis annotations from FindBugs and JSpecify.")
            }
        }
        items(paragraphs) { Text(it) }
    }
}
