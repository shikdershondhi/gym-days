package com.gymdays.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gymdays.app.R
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.ui.components.ExerciseImage
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.PrimaryButton
import com.gymdays.app.ui.components.ReadableWidth
import com.gymdays.app.ui.components.ScreenHeader
import com.gymdays.app.ui.components.SecondaryButton
import com.gymdays.app.ui.components.StatChip
import com.gymdays.app.ui.components.screenGutter
import com.gymdays.app.ui.components.selectableChipColors
import com.gymdays.app.ui.routines.Stepper
import com.gymdays.app.ui.routines.validReps
import com.gymdays.app.ui.theme.Spacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryPickScreen(
    vm: LibraryPickViewModel,
    custom: () -> Unit,
    done: () -> Unit,
) {
    val query by vm.query.collectAsState()
    val results by vm.results.collectAsState(emptyList())
    val muscle by vm.muscle.collectAsState()
    val equipment by vm.equipment.collectAsState()
    val muscles by produceState(emptyList<String>(), vm) { value = vm.muscles() }
    val equipmentList by produceState(emptyList<String>(), vm) { value = vm.equipmentOptions() }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ReadableWidth {
        Column(Modifier.fillMaxSize().padding(horizontal = screenGutter()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ScreenHeader("Exercise library")
            OutlinedTextField(
                query,
                { vm.query.value = it },
                Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.search_exercises)) },
            )
            Filters(muscles, muscle) { vm.muscle.value = it }
            Filters(equipmentList, equipment) { vm.equipment.value = it }
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (results.isEmpty()) item { Text("No matching exercises", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(results, key = { it.id }) { item ->
                    GroupCard(Modifier.fillMaxWidth(), onClick = { selected = item.id }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            item.images.firstOrNull()?.let {
                                ExerciseImage(
                                    ImageUrlPolicy.freeExerciseDbUrl(it),
                                    null,
                                    Modifier.size(56.dp).clip(MaterialTheme.shapes.medium),
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                item.equipment?.let { StatChip(it) }
                            }
                        }
                    }
                }
                item { SecondaryButton(stringResource(R.string.create_custom), custom, Modifier.fillMaxWidth()) }
            }
        }
    }
    selected?.let { id ->
        var sets by rememberSaveable(id) { mutableStateOf(3) }
        var reps by rememberSaveable(id) { mutableStateOf("12") }
        var adding by remember { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = { if (!adding) selected = null }, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Text(results.find { it.id == id }?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
                Stepper(stringResource(R.string.slot_sets), sets, 1..20) { sets = it }
                OutlinedTextField(reps, { reps = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.slot_reps)) })
                PrimaryButton(stringResource(R.string.add_exercise), {
                    adding = true
                    scope.launch {
                        vm.add(id, sets, reps)
                        done()
                    }
                }, Modifier.fillMaxWidth(), enabled = validReps(reps) && !adding)
            }
        }
    }
}

@Composable
private fun Filters(
    options: List<String>,
    selected: String?,
    select: (String?) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items(options) { item ->
            FilterChip(
                selected == item,
                { select(item.takeUnless { it == selected }) },
                label = { Text(item) },
                colors = selectableChipColors(),
            )
        }
    }
}
