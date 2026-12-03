package com.gymdays.app

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.gymdays.app.data.db.entities.WeightKind
import com.gymdays.app.domain.WeightUnit
import com.gymdays.app.ui.components.TrendChart
import com.gymdays.app.ui.history.TrendPoint
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TrendChartTest {
    @get:Rule val compose = createComposeRule()

    private val points =
        listOf(
            TrendPoint(LocalDate.parse("2026-01-05"), 30.0, WeightKind.LOAD),
            TrendPoint(LocalDate.parse("2026-02-01"), 35.0, WeightKind.LOAD),
            TrendPoint(LocalDate.parse("2026-03-02"), 40.0, WeightKind.LOAD),
        )

    @Test fun chartDescribesFirstAndLastPoint() {
        compose.setContent { TrendChart(points, WeightUnit.KG, false, Modifier) }
        compose.onNodeWithContentDescription("From 30 kg on 5 Jan to 40 kg on 2 Mar").assertIsDisplayed()
    }

    @Test fun lowerIsBetterIsAnnounced() {
        compose.setContent { TrendChart(points, WeightUnit.KG, true, Modifier) }
        compose.onNodeWithContentDescription("From 30 kg on 5 Jan to 40 kg on 2 Mar. Lower is better.").assertIsDisplayed()
    }

    @Test fun singlePointShowsHint() {
        compose.setContent { TrendChart(points.take(1), WeightUnit.KG, false, Modifier) }
        compose.onNodeWithText("Log this exercise twice to see a trend").assertIsDisplayed()
    }
}
