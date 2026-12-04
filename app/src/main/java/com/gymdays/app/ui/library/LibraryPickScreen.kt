package com.gymdays.app.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gymdays.app.R
import com.gymdays.app.domain.ImageUrlPolicy
import com.gymdays.app.ui.components.ExerciseImage
import com.gymdays.app.ui.routines.Action
import com.gymdays.app.ui.routines.Stepper
import com.gymdays.app.ui.routines.validReps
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
    Column(Modifier.padding(16.dp)) {
        OutlinedTextField(query, { vm.query.value = it }, label = { Text(stringResource(R.string.search_exercises)) })
        Filters(muscles, muscle) { vm.muscle.value = it }
        Filters(equipmentList, equipment) { vm.equipment.value = it }
        LazyColumn {
            if (results.isEmpty()) item { Text("No matching exercises") }
            items(results, key = { it.id }) { item ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { selected = item.id }) {
                    item.images.firstOrNull()?.let { ExerciseImage(ImageUrlPolicy.freeExerciseDbUrl(it), null, Modifier.size(56.dp)) }
                    Column {
                        Text(item.name)
                        item.equipment?.let { Text(it) }
                    }
                }
            }
            item { Action(stringResource(R.string.create_custom), click = custom) }
        }
    }
    selected?.let { id ->
        var sets by rememberSaveable(id) { mutableStateOf(3) }
        var reps by rememberSaveable(id) { mutableStateOf("12") }
        var adding by remember { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = { if (!adding) selected = null }) {
            Column(Modifier.padding(16.dp)) {
                Text(results.find { it.id == id }?.name.orEmpty())
                Stepper(stringResource(R.string.slot_sets), sets, 1..20) { sets = it }
                OutlinedTextField(reps, { reps = it }, label = { Text(stringResource(R.string.slot_reps)) })
                Action(stringResource(R.string.add_exercise), validReps(reps) && !adding) {
                    adding = true
                    scope.launch {
                        vm.add(id, sets, reps)
                        done()
                    }
                }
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
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(options) { item -> FilterChip(selected == item, { select(item.takeUnless { it == selected }) }, label = { Text(item) }) }
    }
}
