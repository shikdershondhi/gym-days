package com.gymdays.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.data.io.MAX_NAME
import com.gymdays.app.data.io.MAX_PROFILE_NAME
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.components.TrendChart
import com.gymdays.app.ui.history.TrendPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun UnitChoice(
    current: WeightUnit,
    select: (WeightUnit) -> Unit,
) {
    Text("Weight unit")
    Row {
        WeightUnit.entries.forEach { unit ->
            FilterChip(current == unit, { select(unit) }, { Text(unit.name) })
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
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Button(settings) { Text("Settings") }
        profile.photoPath?.takeIf(ImageUrlPolicy::isLocalPhoto)?.let {
            AsyncImage(File(LocalContext.current.filesDir, it), "Profile photo", Modifier.size(96.dp))
            Button({ photo(null) }) { Text("Clear photo") }
        }
        Button({ picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) { Text("Choose profile photo") }
        OutlinedTextField(name, { name = it.take(MAX_PROFILE_NAME) }, label = { Text("Name") }, singleLine = true)
        OutlinedTextField(height, { height = it }, label = { Text("Height (cm)") }, singleLine = true)
        OutlinedTextField(gym, { gym = it.take(MAX_NAME) }, label = { Text("Gym name") }, singleLine = true)
        Button({ scope.launch { message = vm.save(name, height, gym) } }) { Text("Save profile") }
        UnitChoice(profile.unit) { scope.launch { vm.setUnit(it) } }
        OutlinedTextField(weight, { weight = it }, label = { Text("Today's body weight (${profile.unit.name})") }, singleLine = true)
        Button({ scope.launch { message = vm.log(weight, profile.unit) } }) { Text("Log weight") }
        if (message.isNotEmpty()) Text(message)
        if (weights.size >= 2) {
            TrendChart(weights.map { TrendPoint(it.date, it.kg, WeightKind.LOAD) }, profile.unit, false)
        } else {
            Text("Log your body weight on two dates to see a trend")
        }
        weights.asReversed().forEach { Text("${it.date}   ${Weight.format(it.kg, WeightKind.LOAD, profile.unit)}") }
    }
}
