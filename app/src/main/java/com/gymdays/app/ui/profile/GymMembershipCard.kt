package com.gymdays.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.gymdays.app.data.profile.MAX_MEMBERSHIP_NUMBER
import com.gymdays.app.data.profile.Profile
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

@Composable
internal fun GymMembershipCard(
    profile: Profile,
    vm: ProfileViewModel,
) {
    val scope = rememberCoroutineScope()
    var number by rememberSaveable(profile.membershipNumber) { mutableStateOf(profile.membershipNumber.orEmpty()) }
    var message by rememberSaveable { mutableStateOf("") }
    var updatingPhoto by remember { mutableStateOf(false) }
    val photo = profile.membershipPhoto
    val invalidNumber = number.trim().length > MAX_MEMBERSHIP_NUMBER

    fun changePhoto(uri: Uri?) {
        if (updatingPhoto) return
        updatingPhoto = true
        scope.launch {
            try {
                vm.photo(uri, membership = true)
                message = if (uri == null) "Card photo removed" else "Card photo saved"
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                message = "Could not update card photo"
            } finally {
                updatingPhoto = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { it?.let(::changePhoto) }
    val choosePhoto = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
    GroupCard(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            number,
            {
                number = it
                message = ""
            },
            Modifier.fillMaxWidth(),
            label = { Text("Membership number") },
            singleLine = true,
            isError = invalidNumber,
            supportingText =
                if (invalidNumber) {
                    { Text("Use up to $MAX_MEMBERSHIP_NUMBER characters") }
                } else {
                    null
                },
        )
        if (photo == null) {
            SecondaryButton("Add card photo", choosePhoto, enabled = !updatingPhoto)
        } else {
            val context = LocalContext.current
            val image =
                remember(context, photo) {
                    ImageRequest
                        .Builder(context)
                        .data(File(context.filesDir, photo))
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .build()
                }
            AsyncImage(
                image,
                "Gym membership card photo",
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentScale = ContentScale.Fit,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SecondaryButton("Replace", choosePhoto, enabled = !updatingPhoto)
                TextButton(onClick = { changePhoto(null) }, enabled = !updatingPhoto) { Text("Remove") }
            }
        }
        PrimaryButton(
            "Save membership",
            {
                scope.launch {
                    message =
                        try {
                            vm.saveMembership(number)
                        } catch (failure: CancellationException) {
                            throw failure
                        } catch (_: Exception) {
                            "Could not save membership"
                        }
                }
            },
            Modifier.fillMaxWidth(),
            enabled = !invalidNumber,
        )
        if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}
