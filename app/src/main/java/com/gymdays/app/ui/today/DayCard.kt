package com.gymdays.app.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DayCard(
    day: DayCardUi,
    open: () -> Unit,
) {
    Card(onClick = open, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(day.name)
            day.focus?.let { Text(it) }
            Text("${day.exerciseCount} exercises")
            day.doneThisWeekOn?.let { Text("✓ Done this week · $it") }
        }
    }
}
