package com.gymdays.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_PROFILE_NAME
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ScrollingScreen
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SectionHeader
import com.gymdays.app.ui.components.TrendChart
import com.gymdays.app.ui.history.TrendPoint
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun UnitChoice(
    current: WeightUnit,
    select: (WeightUnit) -> Unit,
) {
    Text("Weight unit", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        WeightUnit.entries.forEach { unit ->
            FilterChip(
                current == unit,
                { select(unit) },
                { Text(unit.name) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
            )
        }
    }
}

@Composable
fun ProfileScreen(
    vm: ProfileViewModel,
    settings: () -> Unit,
) {
    val profile = vm.profile.collectAsState(null).value ?: return
    val weights by vm.weights.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(profile.displayName) { mutableStateOf(profile.displayName) }
    var height by rememberSaveable(profile.heightCm) { mutableStateOf(profile.heightCm?.toString().orEmpty()) }
    var gym by rememberSaveable(profile.gymName) { mutableStateOf(profile.gymName.orEmpty()) }
    var weight by rememberSaveable(profile.unit) { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }

    fun photo(uri: Uri?) {
        scope.launch {
            try {
                vm.photo(uri)
                message = "Photo updated"
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                message = "Could not update photo"
            }
        }
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { it?.let(::photo) }
    ScrollingScreen("You", action = { SecondaryButton("Settings", settings) }) {
        GroupCard(Modifier.fillMaxWidth()) {
            profile.photoPath?.takeIf(ImageUrlPolicy::isLocalPhoto)?.let {
                AsyncImage(
                    File(LocalContext.current.filesDir, it),
                    "Profile photo",
                    Modifier.size(96.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
                SecondaryButton("Clear photo", { photo(null) })
            }
            SecondaryButton("Choose profile photo", { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) })
        }
        SectionHeader("Profile")
        GroupCard(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                name,
                { name = it.take(MAX_PROFILE_NAME) },
                Modifier.fillMaxWidth(),
                label = { Text("Name") },
                singleLine = true,
            )
            OutlinedTextField(height, { height = it }, Modifier.fillMaxWidth(), label = { Text("Height (cm)") }, singleLine = true)
            OutlinedTextField(gym, { gym = it.take(MAX_NAME) }, Modifier.fillMaxWidth(), label = { Text("Gym name") }, singleLine = true)
            PrimaryButton("Save profile", { scope.launch { message = vm.save(name, height, gym) } }, Modifier.fillMaxWidth())
        }
        SectionHeader("Units")
        GroupCard(Modifier.fillMaxWidth()) { UnitChoice(profile.unit) { scope.launch { vm.setUnit(it) } } }
        SectionHeader("Body weight")
        GroupCard(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                weight,
                { weight = it },
                Modifier.fillMaxWidth(),
                label = { Text("Today's body weight (${profile.unit.name})") },
                singleLine = true,
            )
            PrimaryButton("Log weight", { scope.launch { message = vm.log(weight, profile.unit) } }, Modifier.fillMaxWidth())
            if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(Spacing.md))
        GroupCard(Modifier.fillMaxWidth()) {
            if (weights.size >= 2) {
                TrendChart(weights.map { TrendPoint(it.date, it.kg, WeightKind.LOAD) }, profile.unit, false)
            } else {
                Text("Log your body weight on two dates to see a trend", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            weights.asReversed().forEach { Text("${it.date}   ${Weight.format(it.kg, WeightKind.LOAD, profile.unit)}") }
        }
    }
}
