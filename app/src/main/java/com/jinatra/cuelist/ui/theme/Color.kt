package com.jinatra.cuelist.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The eight accents. Each carries a different colour per mode rather than one colour dimmed,
 * because a colour that reads at 7:1 on near-black usually fails against white. Lagoon, Saffron
 * and Blush are a step darker in light mode than their origin, which measured 4.0-4.2:1 with
 * white ink and sat under the 4.5:1 body floor.
 *
 * [onAccent] is the ink that sits on top of an accent fill. Every pair across these eight
 * accents and two modes was measured in a browser before it was written here; the lowest is
 * 4.54:1. See Docs/CueList - UI Standards.md.
 *
 * Note what the accent does NOT do: it never colours the road. A title on the road wears its
 * own [Artwork] tint, so the accent and the artwork can never fight over the same pixel.
 */
enum class CueAccent(
    val label: String,
    val onDark: Color,
    val onDarkInk: Color,
    val onLight: Color,
    val onLightInk: Color,
) {
    Porcelain("Porcelain", Color(0xFF6F86FF), Color(0xFF0A0A0A), Color(0xFF3452FF), Color(0xFFFFFFFF)),
    Matcha("Matcha", Color(0xFF6DB36A), Color(0xFF0A0A0A), Color(0xFF2E6A39), Color(0xFFFFFFFF)),
    Lagoon("Lagoon", Color(0xFF2FB3B5), Color(0xFF0A0A0A), Color(0xFF0A7C81), Color(0xFFFFFFFF)),
    Saffron("Saffron", Color(0xFFF59A4D), Color(0xFF0A0A0A), Color(0xFFBC4E09), Color(0xFFFFFFFF)),
    Cinnabar("Cinnabar", Color(0xFFFF6B5E), Color(0xFF0A0A0A), Color(0xFFC4121F), Color(0xFFFFFFFF)),
    Wisteria("Wisteria", Color(0xFFA98BFF), Color(0xFF0A0A0A), Color(0xFF6B46D6), Color(0xFFFFFFFF)),
    Blush("Blush", Color(0xFFFF5FA2), Color(0xFF0A0A0A), Color(0xFFD91068), Color(0xFFFFFFFF)),
    Graphite("Graphite", Color(0xFFE6E6E8), Color(0xFF0A0A0A), Color(0xFF1F1F23), Color(0xFFFFFFFF));

    fun accent(dark: Boolean): Color = if (dark) onDark else onLight
    fun onAccent(dark: Boolean): Color = if (dark) onDarkInk else onLightInk

    companion object {
        /** Graphite, because the road wants white on a tint and Graphite is exactly that. */
        val Default = Graphite

        fun byName(name: String?): CueAccent =
            entries.firstOrNull { it.name == name } ?: Default
    }
}

/**
 * Layers separate by a step in luminance and a one-pixel hairline. There is deliberately no
 * shadow token: nothing in CueList casts a shadow at rest.
 */
@Immutable
data class CueColors(
    val bg0: Color,     // the page
    val bg1: Color,     // raised: sheets, panels
    val bg2: Color,     // highest: a pressed or selected surface
    val fg: Color,      // body text
    val dim: Color,     // secondary text, never below 4.5:1
    val hairline: Color,
    val accent: Color,
    val onAccent: Color,
    val error: Color,
    val isDark: Boolean,
)

fun cueColors(accent: CueAccent, dark: Boolean): CueColors = if (dark) {
    CueColors(
        bg0 = Color(0xFF050507),
        bg1 = Color(0xFF0B0B0F),
        bg2 = Color(0xFF17171F),
        fg = Color(0xFFF5F5F7),
        dim = Color(0xFFB4B4BE),
        hairline = Color(0xFFFFFFFF).copy(alpha = 0.12f),
        accent = accent.accent(true),
        onAccent = accent.onAccent(true),
        error = Color(0xFFFF7A6B),
        isDark = true,
    )
} else {
    CueColors(
        bg0 = Color(0xFFEFEEE9),
        bg1 = Color(0xFFFFFFFF),
        bg2 = Color(0xFFF2F1EC),
        fg = Color(0xFF121216),
        dim = Color(0xFF5B5B64),
        hairline = Color(0xFF000000).copy(alpha = 0.12f),
        accent = accent.accent(false),
        onAccent = accent.onAccent(false),
        error = Color(0xFFB3261E),
        isDark = false,
    )
}

/**
 * Over a title's tint the ink is always white, in both modes: the tint is the artwork's, not the
 * theme's, and every tint in the catalogue was picked to carry white at 7:1 or better. These
 * three derive the lighter and dimmer greys the road needs — the line, the secondary pills, the
 * gap labels — by mixing toward white rather than by stacking alpha, so what is measured is what
 * is drawn.
 */
object OnTint {
    val ink = Color.White

    /** 0f returns the tint itself, 1f returns white. */
    fun mix(tint: Color, toWhite: Float): Color = Color(
        red = tint.red + (1f - tint.red) * toWhite,
        green = tint.green + (1f - tint.green) * toWhite,
        blue = tint.blue + (1f - tint.blue) * toWhite,
    )

    fun line(tint: Color) = mix(tint, 0.45f)
    fun raised(tint: Color) = mix(tint, 0.24f)
    fun edge(tint: Color) = mix(tint, 0.38f)
    fun label(tint: Color) = mix(tint, 0.75f)
}

val LocalCueColors = staticCompositionLocalOf { cueColors(CueAccent.Default, dark = true) }
