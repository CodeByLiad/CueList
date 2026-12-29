package com.jinatra.cuelist.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The five themes. Each carries a different accent per mode rather than one colour dimmed,
 * because a colour that reads at 7:1 on near-black usually fails against white: #FF6A45 is
 * 6.98:1 on the dark page and only 3.0:1 on the light one, which is below the 4.5:1 floor for
 * body text. [onAccent] is the colour that sits on top of an accent fill.
 *
 * All forty-two pairs across these five themes and two modes were measured before use. The
 * lowest is 4.84:1, so every pair clears the body floor and not merely the 3:1 large-text one.
 * See Docs/CueList — UI Standards.md.
 */
enum class CueAccent(
    val label: String,
    val onDark: Color,
    val onDarkInk: Color,
    val onLight: Color,
    val onLightInk: Color,
) {
    Ember("Ember", Color(0xFFFF6A45), Color(0xFF0A0A0A), Color(0xFFC8391A), Color(0xFFFFFFFF)),
    Cobalt("Cobalt", Color(0xFF5C9BFF), Color(0xFF0A0A0A), Color(0xFF1A5BD0), Color(0xFFFFFFFF)),
    Moss("Moss", Color(0xFF4ECB8D), Color(0xFF0A0A0A), Color(0xFF107A47), Color(0xFFFFFFFF)),
    Plum("Plum", Color(0xFFC08CF5), Color(0xFF0A0A0A), Color(0xFF8233C9), Color(0xFFFFFFFF)),
    Slate("Slate", Color(0xFFE9E9ED), Color(0xFF0A0A0A), Color(0xFF26262C), Color(0xFFFFFFFF));

    fun accent(dark: Boolean): Color = if (dark) onDark else onLight
    fun onAccent(dark: Boolean): Color = if (dark) onDarkInk else onLightInk
}

/**
 * Layers separate by a step in luminance and a one-pixel hairline. There is deliberately no
 * shadow token: nothing in CueList casts a shadow at rest.
 */
@Immutable
data class CueColors(
    val bg0: Color,     // the page
    val bg1: Color,     // raised: the Now Watching bar, panels
    val bg2: Color,     // highest: a pressed or selected surface
    val fg: Color,      // body text, 18.2:1 dark / 19.4:1 light
    val dim: Color,     // secondary text, never below 5.5:1
    val hairline: Color,
    val accent: Color,
    val onAccent: Color,
    val error: Color,
    val isDark: Boolean,
)

fun cueColors(accent: CueAccent, dark: Boolean): CueColors = if (dark) {
    CueColors(
        bg0 = Color(0xFF0A0A0A),
        bg1 = Color(0xFF111111),
        bg2 = Color(0xFF1A1A1A),
        fg = Color(0xFFF5F5F7),
        dim = Color(0xFFA3A3AA),
        hairline = Color(0xFFFFFFFF).copy(alpha = 0.08f),
        accent = accent.accent(true),
        onAccent = accent.onAccent(true),
        error = Color(0xFFFF7B72),
        isDark = true,
    )
} else {
    CueColors(
        bg0 = Color(0xFFFFFFFF),
        bg1 = Color(0xFFF7F7F8),
        bg2 = Color(0xFFEFEFF1),
        fg = Color(0xFF0D0D0F),
        dim = Color(0xFF5F5F67),
        hairline = Color(0xFF000000).copy(alpha = 0.08f),
        accent = accent.accent(false),
        onAccent = accent.onAccent(false),
        error = Color(0xFFC0261F),
        isDark = false,
    )
}

val LocalCueColors = staticCompositionLocalOf { cueColors(CueAccent.Ember, dark = true) }
