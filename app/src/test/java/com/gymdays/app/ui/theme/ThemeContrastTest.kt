package com.gymdays.app.ui.theme

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    @Test fun textMeetsContrastInBothThemes() {
        for (scheme in listOf(LightColors, DarkColors)) {
            val pairs =
                with(scheme) {
                    listOf(
                        onSurface to surface,
                        onSurfaceVariant to surface,
                        onSurfaceVariant to surfaceVariant,
                        primary to surface,
                        onPrimary to primary,
                        onPrimaryContainer to primaryContainer,
                        onSecondaryContainer to secondaryContainer,
                        onError to error,
                        error to surface,
                    )
                }
            for ((foreground, background) in pairs) {
                val a = foreground.luminance()
                val b = background.luminance()
                val ratio = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
                assertTrue("$foreground on $background has contrast $ratio", ratio >= 4.5)
            }
        }
    }
}
