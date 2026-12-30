package com.jinatra.cuelist.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The 8-point grid. Every margin, padding, gap and component dimension in CueList is one of
 * these. [fine] is the single exception the standards allow, and it is only for the gap between
 * an icon and its label or a hairline offset — never for layout.
 *
 * Named by step rather than by use, so a screen cannot quietly invent a seventh spacing value.
 */
object Space {
    val fine = 4.dp
    val s1 = 8.dp
    val s2 = 16.dp
    val s3 = 24.dp
    val s4 = 32.dp
    val s5 = 48.dp
    val s6 = 64.dp
    val s7 = 80.dp
    val s8 = 96.dp
}

/**
 * Corner radii. The nested-radius rule is inner = outer - padding: a 12dp card padded by 8dp
 * holds 4dp children, which is why these four values exist and no others.
 */
object Radius {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
}

/** Fixed sizes that recur. All multiples of 8. */
object Size {
    val hairline = 1.dp
    val touch = 48.dp        // the floor for any primary action
    val mark = 32.dp         // the visible tick inside a 48dp touch target
    val rowArt = 48.dp       // 2:3 poster in a list row
    val heroArt = 88.dp
    val bar = 64.dp          // the Now Watching bar and the navigation bar
    val progress = 4.dp
    val mike = 24.dp         // the tick on a grid tile, where 32 would crowd it
}
