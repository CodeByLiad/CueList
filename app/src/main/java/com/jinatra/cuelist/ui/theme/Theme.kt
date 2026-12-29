package com.jinatra.cuelist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Reads the CueList palette and scale. Use these instead of [MaterialTheme] directly: the M3
 * scheme below exists only so stock Material components inherit sane colours, and it is not
 * where the design lives.
 */
object Cue {
    val colors: CueColors
        @Composable @ReadOnlyComposable get() = LocalCueColors.current
    val type: CueTypography
        @Composable @ReadOnlyComposable get() = LocalCueTypography.current
}

@Composable
fun CueListTheme(
    accent: CueAccent = CueAccent.Default,
    dark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = cueColors(accent, dark)
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent,
            background = colors.bg0, onBackground = colors.fg,
            surface = colors.bg1, onSurface = colors.fg,
            surfaceVariant = colors.bg2, onSurfaceVariant = colors.dim,
            outline = colors.hairline, error = colors.error,
        )
    } else {
        lightColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent,
            background = colors.bg0, onBackground = colors.fg,
            surface = colors.bg1, onSurface = colors.fg,
            surfaceVariant = colors.bg2, onSurfaceVariant = colors.dim,
            outline = colors.hairline, error = colors.error,
        )
    }
    CompositionLocalProvider(
        LocalCueColors provides colors,
        LocalCueTypography provides cueTypography,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography(
                headlineLarge = cueTypography.h1,
                headlineMedium = cueTypography.h2,
                titleMedium = cueTypography.h3,
                bodyMedium = cueTypography.body,
                labelSmall = cueTypography.micro,
            ),
            content = content,
        )
    }
}

/** Transparent is never a hairline; this keeps the one-pixel rule in one place. */
internal val Color.Companion.NoTint: Color get() = Transparent
