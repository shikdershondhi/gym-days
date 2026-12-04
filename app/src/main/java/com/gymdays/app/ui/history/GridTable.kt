package com.gymdays.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymdays.app.data.io.MAX_TEXT
import kotlinx.coroutines.flow.drop
import java.time.LocalDate

private val NAME_WIDTH = 132.dp
private val CELL_WIDTH = 72.dp
private val ROW_HEIGHT = 48.dp

/**
 * 8+ week grid. The first column (exercise names) is frozen; every row's week cells sit in a horizontal scroller
 * that shares one [ScrollState], so header, date, exercise and note rows scroll together.
 */
@Composable
fun GridTable(
    ui: HistoryUi,
    openSession: (LocalDate) -> Unit,
    openExercise: (String) -> Unit,
    saveNote: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val columns = ui.grid?.columns ?: return
    val scroll = rememberScrollState()
    Column(modifier.verticalScroll(rememberScrollState())) {
        TableRow("", scroll) {
            ui.months.forEach { Cell(it.label, CELL_WIDTH * it.weeks, bold = true) }
        }
        TableRow("", scroll) {
            repeat(columns) { Cell("W${it + 1}", CELL_WIDTH, bold = true) }
        }
        TableRow("DATE (D/M)", scroll) {
            repeat(columns) { Cell(ui.dates.getOrElse(it) { "" }, CELL_WIDTH) }
        }
        ui.rows.forEach { row ->
            TableRow(
                label = row.name,
                scroll = scroll,
                sublabel = row.prescription,
                labelClick = { openExercise(row.exerciseId) },
                labelDescription = "History for ${row.name}",
            ) {
                row.cells.forEachIndexed { week, cell ->
                    if (cell == null) {
                        Cell("", CELL_WIDTH)
                    } else {
                        val badge = if (cell.others > 0) " +${cell.others}" else ""
                        val more = if (cell.others > 0) ", ${cell.others} more sessions" else ""
                        Cell(
                            cell.text + badge,
                            CELL_WIDTH,
                            description = "Week ${week + 1}, ${row.name}: ${cell.text.ifEmpty { "no weight" }}$more",
                            click = { openSession(cell.date) },
                        )
                    }
                }
            }
        }
        TableRow("Notes", scroll) {
            repeat(columns) { index ->
                NoteCell(ui.selectedCycleId, index + 1, ui.weekNotes[index + 1].orEmpty()) { saveNote(index + 1, it) }
            }
        }
    }
}

@Composable
private fun TableRow(
    label: String,
    scroll: ScrollState,
    sublabel: String? = null,
    labelClick: (() -> Unit)? = null,
    labelDescription: String? = null,
    cells: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.Top) {
        val frozen =
            Modifier
                .width(NAME_WIDTH)
                .defaultMinSize(minHeight = ROW_HEIGHT)
                .border(BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        Column(
            (if (labelClick != null) frozen.clickable(onClick = labelClick) else frozen)
                .semantics {
                    if (labelDescription != null) {
                        contentDescription = labelDescription
                        role = Role.Button
                    }
                }.padding(4.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            sublabel?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
        }
        Row(Modifier.fillMaxHeight().horizontalScroll(scroll)) { cells() }
    }
}

@Composable
private fun Cell(
    text: String,
    width: Dp,
    bold: Boolean = false,
    description: String? = null,
    click: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val fill =
        when {
            bold -> colors.surfaceContainerHigh
            click != null && text.isNotEmpty() -> colors.primaryContainer.copy(alpha = 0.4f)
            else -> Color.Transparent
        }
    val base =
        Modifier
            .width(width)
            .fillMaxHeight()
            .defaultMinSize(minHeight = ROW_HEIGHT)
            .background(fill)
            .border(BorderStroke(0.5.dp, colors.outlineVariant))
    Box(
        (if (click != null) base.clickable(onClick = click) else base)
            .semantics {
                if (description != null) {
                    contentDescription = description
                    if (click != null) role = Role.Button
                }
            }.padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (bold) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NoteCell(
    cycleId: String?,
    week: Int,
    stored: String,
    save: (String) -> Unit,
) {
    // Keyed so a different cycle gets a fresh field seeded from its own note (no carry-over, no cross-cycle writes).
    key(cycleId, week) {
        val field = rememberTextFieldState(stored)
        val latestSave by rememberUpdatedState(save)
        LaunchedEffect(Unit) {
            snapshotFlow { field.text.toString() }.drop(1).collect { latestSave(it) }
        }
        Box(
            Modifier
                .width(CELL_WIDTH)
                .fillMaxHeight()
                .defaultMinSize(minHeight = ROW_HEIGHT)
                .border(BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant))
                .padding(4.dp),
        ) {
            BasicTextField(
                state = field,
                inputTransformation = InputTransformation.maxLengthTrim(MAX_TEXT),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Note for week $week" },
            )
        }
    }
}
