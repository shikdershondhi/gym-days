package com.gymdays.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gymdays.app.ui.theme.Spacing

/** Small read-only pill for a fact (sets x reps, count, done badge). [accent] fills it with the lime container. */
@Composable
fun StatChip(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier,
        shape = MaterialTheme.shapes.small,
        color = if (accent) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (accent) colors.onPrimaryContainer else colors.onSurfaceVariant,
    ) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = Spacing.xs), style = MaterialTheme.typography.labelLarge)
    }
}

/** Selected filter chips fill with the lime container instead of the default secondary one. */
@Composable
fun selectableChipColors() =
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )
