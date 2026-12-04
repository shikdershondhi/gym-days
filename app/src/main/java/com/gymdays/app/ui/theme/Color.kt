package com.gymdays.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * One accent (electric lime) on neutral olive-tinted surfaces. Lime itself is only used as a fill behind dark text or as
 * the primary colour on dark surfaces; on light surfaces text and buttons use the deeper olive.
 */
internal val LightColors =
    lightColorScheme(
        primary = Color(0xFF3F5A00),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD7F76B),
        onPrimaryContainer = Color(0xFF1A2200),
        secondary = Color(0xFF5B6050),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE1E5D3),
        onSecondaryContainer = Color(0xFF1B1E14),
        tertiary = Color(0xFF5E6154),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE4E6D6),
        onTertiaryContainer = Color(0xFF1C1E14),
        background = Color(0xFFF7F8F2),
        onBackground = Color(0xFF14160F),
        surface = Color.White,
        onSurface = Color(0xFF14160F),
        surfaceVariant = Color(0xFFE4E7DA),
        onSurfaceVariant = Color(0xFF4A4E3F),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF2F4EB),
        surfaceContainer = Color(0xFFEEF0E6),
        surfaceContainerHigh = Color(0xFFE4E7DA),
        surfaceContainerHighest = Color(0xFFDADDCF),
        outline = Color(0xFF7A7E6D),
        outlineVariant = Color(0xFFC8CCBA),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
    )

internal val DarkColors =
    darkColorScheme(
        primary = Color(0xFFC6F432),
        onPrimary = Color(0xFF1A2200),
        primaryContainer = Color(0xFF33440A),
        onPrimaryContainer = Color(0xFFD7F76B),
        secondary = Color(0xFFA9AE9A),
        onSecondary = Color(0xFF21251A),
        secondaryContainer = Color(0xFF3A3E32),
        onSecondaryContainer = Color(0xFFE1E5D3),
        tertiary = Color(0xFFB4B8A8),
        onTertiary = Color(0xFF22251C),
        tertiaryContainer = Color(0xFF33362B),
        onTertiaryContainer = Color(0xFFDDE0CF),
        background = Color(0xFF0E0F0C),
        onBackground = Color(0xFFF2F4EC),
        surface = Color(0xFF161813),
        onSurface = Color(0xFFF2F4EC),
        surfaceVariant = Color(0xFF262922),
        onSurfaceVariant = Color(0xFFB4B8A8),
        surfaceContainerLowest = Color(0xFF0A0B08),
        surfaceContainerLow = Color(0xFF1B1D17),
        surfaceContainer = Color(0xFF20231C),
        surfaceContainerHigh = Color(0xFF262922),
        surfaceContainerHighest = Color(0xFF2D3028),
        outline = Color(0xFF7C8070),
        outlineVariant = Color(0xFF3A3E32),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
    )
