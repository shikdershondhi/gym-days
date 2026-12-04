package com.gymdays.app.ui.theme

import androidx.compose.ui.graphics.Color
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
                        onSurface to surfaceContainer,
                        onSurface to surfaceContainerHigh,
                        onSurfaceVariant to surfaceContainerHigh,
                        onTertiaryContainer to tertiaryContainer,
                        onErrorContainer to errorContainer,
                        primary to background,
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

    @Test fun controlOutlinesAreVisibleOnCards() {
        for (scheme in listOf(LightColors, DarkColors)) {
            val a = scheme.outline.luminance()
            val b = scheme.surfaceContainer.luminance()
            val ratio = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
            assertTrue("outline on card has contrast $ratio", ratio >= 3.0)
        }
    }

    @Test fun accentIsLimeInBothThemes() {
        for (accent in listOf(DarkColors.primary, LightColors.primary, LightColors.primaryContainer, DarkColors.onPrimary)) {
            val hue = hue(accent)
            assertTrue("$accent hue $hue is not lime (60..95)", hue in 60f..95f)
        }
    }

    private fun hue(color: Color): Float {
        val max = maxOf(color.red, color.green, color.blue)
        val min = minOf(color.red, color.green, color.blue)
        val delta = max - min
        if (delta == 0f) return 0f
        val sector =
            when (max) {
                color.red -> ((color.green - color.blue) / delta).mod(6f)
                color.green -> (color.blue - color.red) / delta + 2f
                else -> (color.red - color.green) / delta + 4f
            }
        return sector * 60f
    }
}
