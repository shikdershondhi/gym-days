package com.gymdays.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val LightColors =
    lightColorScheme(
        primary = Color(0xFF971D2B),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDADB),
        onPrimaryContainer = Color(0xFF40000B),
        secondaryContainer = Color(0xFFF6DDDE),
        onSecondaryContainer = Color(0xFF35191C),
    )

internal val DarkColors =
    darkColorScheme(
        primary = Color(0xFFFFB2B8),
        onPrimary = Color(0xFF5D0013),
        primaryContainer = Color(0xFF790C1F),
        onPrimaryContainer = Color(0xFFFFDADB),
        secondaryContainer = Color(0xFF553E40),
        onSecondaryContainer = Color(0xFFF6DDDE),
    )
