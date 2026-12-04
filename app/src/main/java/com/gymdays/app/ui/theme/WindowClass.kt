package com.gymdays.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

/** Width buckets that follow the Material 3 window size classes (600 and 840 dp breakpoints). */
enum class WindowClass {
    Compact,
    Medium,
    Expanded,
    ;

    companion object {
        fun of(widthDp: Int): WindowClass =
            when {
                widthDp >= 840 -> Expanded
                widthDp >= 600 -> Medium
                else -> Compact
            }
    }
}

@Composable
fun rememberWindowClass(): WindowClass {
    val widthPx = LocalWindowInfo.current.containerSize.width
    val density = LocalDensity.current.density
    return WindowClass.of((widthPx / density).toInt())
}
