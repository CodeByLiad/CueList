package com.jinatra.cuelist.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.jinatra.cuelist.R

/**
 * Two faces and no more. Both are variable fonts, declared once per weight: from API 26 Compose
 * sets the wght axis from the declared [FontWeight], so one file serves every weight CueList
 * uses. minSdk is 26, so there is no static fallback to carry.
 *
 * Unbounded is the display face: the road's count, the headings, the names on the tiles. Onest
 * is everything you read a sentence of. Both are SIL Open Font Licence 1.1; the licences ship
 * in app/licenses/ and are named on the About screen.
 *
 * Big Shoulders is the third, and it sets exactly one word: CUELIST, on the opening and at the
 * top of the welcome screen. A face this compressed is wrong for anything you have to read --
 * it is drawn to be recognised at a glance, not followed across a line -- so it is kept off
 * every heading and every sentence in the app. Same licence, same shelf.
 */
private val Unbounded = FontFamily(
    Font(R.font.unbounded, FontWeight.W500),
    Font(R.font.unbounded, FontWeight.W700),
    Font(R.font.unbounded, FontWeight.W800),
)

/**
 * The wordmark's face, and nothing else's. See the note above.
 *
 * The weight axis is set by hand here, unlike the two faces above. Big Shoulders declares its
 * wght axis as 100..900 with the **default at 100**, so a plain `Font(res, W900)` renders the
 * Thin master -- hairlines, which is what the first build on a phone showed. Naming the axis
 * value explicitly is the fix; the declared [FontWeight] alone is not enough when a font's
 * default instance is not the weight you asked for.
 */
@OptIn(ExperimentalTextApi::class)
val Wordmark = FontFamily(
    Font(
        R.font.bigshoulders,
        FontWeight.W900,
        variationSettings = FontVariation.Settings(FontVariation.weight(900)),
    ),
)

private val Onest = FontFamily(
    Font(R.font.onest, FontWeight.W400),
    Font(R.font.onest, FontWeight.W500),
    Font(R.font.onest, FontWeight.W600),
    Font(R.font.onest, FontWeight.W700),
)

/** Figures that must not jitter as a count changes while the road scrolls. */
private const val TABULAR = "tnum"

/**
 * The road's count is trimmed flush top and bottom. Without this, an 80sp numeral carries the
 * font's own leading and will not sit on the same line as the two-line unit beside it.
 */
private val Flush = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both,
)

/**
 * Seven tiers, each distinct from its neighbours in size and in weight, so no two adjacent
 * levels can be mistaken for one another. [road] exists only once per screen and is the whole
 * reason the home screen reads from across a room.
 */
@Immutable
data class CueTypography(
    /** The road's count. One per screen, never anywhere else. */
    val road: TextStyle,
    /** The two-line unit beside it: "days / to go". */
    val roadUnit: TextStyle,
    /** A number inside a screen: days on the detail, totals in Your year. */
    val display: TextStyle,
    val h1: TextStyle,
    val h2: TextStyle,
    val h3: TextStyle,
    val body: TextStyle,
    val micro: TextStyle,
    /** The road's date column, and nothing else. */
    val stamp: TextStyle,
)

val cueTypography = CueTypography(
    road = TextStyle(
        fontFamily = Unbounded, fontSize = 80.sp, lineHeight = 72.sp,
        fontWeight = FontWeight.W800, letterSpacing = (-0.04).em,
        fontFeatureSettings = TABULAR, lineHeightStyle = Flush,
    ),
    roadUnit = TextStyle(
        fontFamily = Onest, fontSize = 18.sp, lineHeight = 21.sp,
        fontWeight = FontWeight.W700,
    ),
    display = TextStyle(
        fontFamily = Unbounded, fontSize = 30.sp, lineHeight = 32.sp,
        fontWeight = FontWeight.W800, letterSpacing = (-0.03).em,
        fontFeatureSettings = TABULAR, lineHeightStyle = Flush,
    ),
    h1 = TextStyle(
        fontFamily = Unbounded, fontSize = 28.sp, lineHeight = 33.sp,
        fontWeight = FontWeight.W800, letterSpacing = (-0.01).em,
    ),
    h2 = TextStyle(
        fontFamily = Unbounded, fontSize = 20.sp, lineHeight = 24.sp,
        fontWeight = FontWeight.W800,
    ),
    h3 = TextStyle(
        fontFamily = Unbounded, fontSize = 17.sp, lineHeight = 21.sp,
        fontWeight = FontWeight.W700,
    ),
    body = TextStyle(
        fontFamily = Onest, fontSize = 15.sp, lineHeight = 23.sp,
        fontWeight = FontWeight.W400,
    ),
    micro = TextStyle(
        fontFamily = Onest, fontSize = 13.sp, lineHeight = 19.sp,
        fontWeight = FontWeight.W500, fontFeatureSettings = TABULAR,
    ),
    stamp = TextStyle(
        fontFamily = Unbounded, fontSize = 11.sp, lineHeight = 14.sp,
        fontWeight = FontWeight.W500, letterSpacing = 0.02.em,
        fontFeatureSettings = TABULAR,
    ),
)

val LocalCueTypography = staticCompositionLocalOf { cueTypography }
