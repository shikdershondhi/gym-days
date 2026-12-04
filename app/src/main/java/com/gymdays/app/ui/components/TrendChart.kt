package com.gymdays.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.gymdays.app.domain.Weight
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.history.TrendPoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val chartDate = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private fun label(
    point: TrendPoint,
    unit: WeightUnit,
) = Weight.format(point.kg, point.kind, unit)

private fun day(date: LocalDate) = date.format(chartDate)

/** Dependency-free line chart. Fewer than two points show a hint instead; with `lowerIsBetter` (assisted lifts) the axis is flipped. */
@Composable
fun TrendChart(
    points: List<TrendPoint>,
    unit: WeightUnit,
    lowerIsBetter: Boolean,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) {
        Box(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(16.dp), contentAlignment = Alignment.Center) {
            Text("Log this exercise twice to see a trend")
        }
        return
    }
    val first = points.first()
    val last = points.last()
    val description =
        "From ${label(first, unit)} on ${day(first.date)} to ${label(last, unit)} on ${day(last.date)}" +
            if (lowerIsBetter) ". Lower is better." else ""
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val low = points.minBy { it.kg }
    val high = points.maxBy { it.kg }
    val top = if (lowerIsBetter) low else high
    val bottom = if (lowerIsBetter) high else low
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        Text(label(top, unit), style = MaterialTheme.typography.labelSmall)
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val pad = 8.dp.toPx()
            val width = size.width - 2 * pad
            val height = size.height - 2 * pad
            val firstDay = first.date.toEpochDay()
            val spanDays = (last.date.toEpochDay() - firstDay).coerceAtLeast(0)
            val range = high.kg - low.kg

            fun x(index: Int) =
                pad +
                    if (spanDays > 0) width * (points[index].date.toEpochDay() - firstDay) / spanDays else width * index / (points.size - 1)

            fun y(kg: Double): Float {
                val fraction = if (range > 0) ((kg - low.kg) / range).toFloat() else 0.5f
                return pad + if (lowerIsBetter) height * fraction else height * (1 - fraction)
            }
            drawLine(gridColor, Offset(pad, pad), Offset(size.width - pad, pad))
            drawLine(gridColor, Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad))
            points.zipWithNext().forEachIndexed { index, (a, b) ->
                drawLine(
                    lineColor,
                    Offset(x(index), y(a.kg)),
                    Offset(x(index + 1), y(b.kg)),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            points.forEachIndexed { index, point -> drawCircle(lineColor, 4.dp.toPx(), Offset(x(index), y(point.kg))) }
        }
        Text(label(bottom, unit), style = MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(day(first.date), style = MaterialTheme.typography.labelSmall)
            Text(day(last.date), style = MaterialTheme.typography.labelSmall)
        }
    }
}
