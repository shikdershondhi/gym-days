package com.gymdays.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gymdays.app.R
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_PROFILE_NAME
import com.gymdays.app.data.profile.Profile
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ScrollingScreen
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.SectionHeader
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
    val scope = rememberCoroutineScope()
    val heightFocus = remember { FocusRequester() }
    val heightPosition = remember { BringIntoViewRequester() }
    var name by rememberSaveable(profile.displayName) { mutableStateOf(profile.displayName) }
    var height by rememberSaveable(profile.heightCm) { mutableStateOf(profile.heightCm?.toString().orEmpty()) }
    var gym by rememberSaveable(profile.gymName) { mutableStateOf(profile.gymName.orEmpty()) }
    var message by rememberSaveable { mutableStateOf("") }
    val navLabels =
        listOf(
            stringResource(R.string.today),
            stringResource(R.string.routines),
            stringResource(R.string.history),
            stringResource(R.string.profile),
        )
    val title =
        when {
            profile.displayName.isBlank() -> "Your profile"
            profile.displayName in navLabels -> "${profile.displayName}’s profile"
            else -> profile.displayName
        }

    ScrollingScreen(title, action = { SecondaryButton("Settings", settings) }) {
        ProfileAvatar(profile, vm::photo)
        SectionHeader("Body weight")
        BodyWeightCard(vm, profile.unit, profile.heightCm) {
            heightFocus.requestFocus()
            scope.launch { heightPosition.bringIntoView() }
        }
        SectionHeader("Profile details")
        GroupCard(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                name,
                { name = it.take(MAX_PROFILE_NAME) },
                Modifier.fillMaxWidth(),
                label = { Text("Name") },
                singleLine = true,
            )
            OutlinedTextField(
                height,
                { height = it },
                Modifier.fillMaxWidth().bringIntoViewRequester(heightPosition).focusRequester(heightFocus),
                label = { Text("Height (cm)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(gym, { gym = it.take(MAX_NAME) }, Modifier.fillMaxWidth(), label = { Text("Gym name") }, singleLine = true)
            PrimaryButton("Save profile", { scope.launch { message = vm.save(name, height, gym) } }, Modifier.fillMaxWidth())
            if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium)
        }
        SectionHeader("Gym membership")
        GymMembershipCard(profile, vm)
    }
}

@Composable
private fun ProfileAvatar(
    profile: Profile,
    updatePhoto: suspend (Uri?, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val photo = profile.photoPath?.takeIf(ImageUrlPolicy::isLocalPhoto)
    var message by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun changePhoto(uri: Uri?) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                updatePhoto(uri, false)
                message = ""
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                message = "Could not update photo"
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { it?.let(::changePhoto) }
    val choosePhoto = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
    GroupCard(Modifier.fillMaxWidth()) {
        Box(Modifier.align(Alignment.CenterHorizontally)) {
            Surface(
                Modifier.size(96.dp).clip(CircleShape).clickable(
                    enabled = !busy,
                    onClickLabel = "Change profile photo",
                    onClick = choosePhoto,
                ),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                if (photo == null) {
                    val parts = profile.displayName.split(Regex("""\s+""")).filter(String::isNotBlank)
                    val initials =
                        listOfNotNull(parts.firstOrNull(), parts.lastOrNull()?.takeIf { parts.size > 1 })
                            .joinToString("") { it.substring(0, it.offsetByCodePoints(0, 1)).uppercase() }
                    Box(contentAlignment = Alignment.Center) {
                        if (initials.isEmpty()) {
                            Icon(painterResource(R.drawable.ic_profile), contentDescription = null, modifier = Modifier.size(36.dp))
                        } else {
                            Text(initials, style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                } else {
                    AsyncImage(File(LocalContext.current.filesDir, photo), "Profile photo", contentScale = ContentScale.Crop)
                }
            }
            FilledIconButton(
                onClick = choosePhoto,
                modifier = Modifier.align(Alignment.BottomEnd),
                enabled = !busy,
            ) {
                Icon(painterResource(R.drawable.ic_camera), contentDescription = "Choose profile photo")
            }
        }
        if (profile.displayName.isNotBlank()) {
            Text(profile.displayName, Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.titleMedium)
        }
        profile.gymName?.takeIf(String::isNotBlank)?.let {
            Text(it, Modifier.align(Alignment.CenterHorizontally), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (photo != null) {
            TextButton(onClick = { changePhoto(null) }, modifier = Modifier.align(Alignment.CenterHorizontally), enabled = !busy) {
                Text("Remove photo")
            }
        }
        if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}
