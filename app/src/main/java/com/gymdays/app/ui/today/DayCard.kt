package com.gymdays.app.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gymdays.app.ui.components.GroupCard
import com.gymdays.app.ui.components.StatChip
import com.gymdays.app.ui.theme.Spacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayCard(
    day: DayCardUi,
    open: () -> Unit,
) {
    GroupCard(Modifier.fillMaxWidth(), onClick = open) {
        Text(day.name, style = MaterialTheme.typography.titleMedium)
        day.focus?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatChip("${day.exerciseCount} exercises")
            day.doneThisWeekOn?.let { StatChip("✓ Done this week · $it", accent = true) }
        }
    }
}
