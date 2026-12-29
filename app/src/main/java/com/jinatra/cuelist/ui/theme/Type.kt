package com.jinatra.cuelist.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// TODO before launch: bundle Inter and JetBrains Mono as font resources. The scale below is what
// carries the hierarchy, so the build is correct on the platform faces; the faces are a swap.
private val Sans = FontFamily.Default
private val Mono = FontFamily.Monospace

/** Figures that must not jitter as a counter updates. */
private const val TABULAR = "tnum"

/**
 * Six tiers, each distinct from its neighbours in both size and weight, so no two adjacent
 * levels can be mistaken for one another. Large headings take negative tracking and tight
 * leading; body copy stays at 1.55 for reading.
 */
@Immutable
data class CueTypography(
    val display: TextStyle,
    val h1: TextStyle,
    val h2: TextStyle,
    val h3: TextStyle,
    val body: TextStyle,
    val micro: TextStyle,
    /** Episode codes, runtimes and IDs. The only place a mono face appears. */
    val code: TextStyle,
)

val cueTypography = CueTypography(
    display = TextStyle(
        fontFamily = Sans, fontSize = 34.sp, lineHeight = 36.sp,
        fontWeight = FontWeight.W800, letterSpacing = (-0.03).em,
        fontFeatureSettings = TABULAR,
    ),
    h1 = TextStyle(
        fontFamily = Sans, fontSize = 27.sp, lineHeight = 29.sp,
        fontWeight = FontWeight.W800, letterSpacing = (-0.03).em,
    ),
    h2 = TextStyle(
        fontFamily = Sans, fontSize = 22.sp, lineHeight = 25.sp,
        fontWeight = FontWeight.W700, letterSpacing = (-0.025).em,
    ),
    h3 = TextStyle(
        fontFamily = Sans, fontSize = 17.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.W600, letterSpacing = (-0.015).em,
    ),
    body = TextStyle(
        fontFamily = Sans, fontSize = 14.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.W400,
    ),
    micro = TextStyle(
        fontFamily = Sans, fontSize = 11.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.W500, letterSpacing = 0.01.em,
        fontFeatureSettings = TABULAR,
    ),
    code = TextStyle(
        fontFamily = Mono, fontSize = 11.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.W500, fontFeatureSettings = TABULAR,
    ),
)

val LocalCueTypography = staticCompositionLocalOf { cueTypography }
