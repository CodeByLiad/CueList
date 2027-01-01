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

/**
 * How things move.
 *
 * One rule, stated once: nothing in this app jumps from one state to another, and nothing
 * eases on a fixed clock either. Every change is a spring, because a spring is the only
 * curve that carries its own momentum -- it knows how fast the thing was already going, so
 * an interruption halfway through looks like a change of mind rather than a restart. A
 * tween, given the same interruption, snaps back to the start of a new curve.
 *
 * The numbers are the whole vocabulary. Three of them, chosen so that two elements moving
 * for the same reason move at the same rate whatever screen they are on.
 */
object Motion {

    /**
     * The house damping. Under 1.0 a spring overshoots and comes back, which is what gives
     * the motion its weight -- the thing arrives, leans past the mark, and settles.
     *
     * 0.78 was picked by eye against the alternatives: at 1.0 there is no overshoot at all
     * and the movement reads as a slide rather than something with mass behind it; below
     * about 0.65 the wobble is visible as a wobble, which on a button that changes its word
     * looks like a fault rather than a flourish.
     */
    const val DAMPING = 0.78f

    /**
     * For a width, a height or a position: anything where the eye is following an edge.
     *
     * Deliberately slower than the colour. A shape that resizes in under about 200ms does
     * not read as having moved, it reads as having been replaced, which is the exact thing
     * this is here to prevent.
     */
    const val STIFF_SHAPE = 380f

    /**
     * For a colour, an opacity or a press: anything where the eye is following a value
     * rather than an edge. Faster, because a control that answers a thumb slowly feels
     * broken however pretty the curve is.
     */
    const val STIFF_QUICK = 700f

    /** How far a label sinks or rises as it is replaced, and how far a press presses. */
    const val TRAVEL = 0.35f
    const val PRESSED = 0.96f
}
