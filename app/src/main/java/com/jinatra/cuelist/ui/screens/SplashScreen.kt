package com.jinatra.cuelist.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.jinatra.cuelist.ui.theme.Wordmark
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The opening: a C drawn as one travelling line, which then thickens, and the wordmark wiped in
 * from the left.
 *
 * The C is an arc rather than a letter in a typeface, so it is the same shape at any size and
 * owes nothing to a font being present. It is drawn in the accent the person has chosen, which
 * is what keeps this from being a separate piece of branding bolted on the front: the launcher
 * icon, the road and this all move together when the accent changes.
 *
 * Shown on a cold start only -- see [splashPlayed]. Two and a half seconds is a reasonable
 * price once, when the process starts; it is an imposition every time somebody switches back to
 * an app they left thirty seconds ago.
 */
@Composable
fun SplashScreen(
    accent: Color,
    ready: suspend () -> Unit = {},
    onDone: () -> Unit,
) {

    // How far round the arc the line has travelled, 0..1.
    val draw = remember { Animatable(0f) }
    // 0 is the travelling hairline, 1 is the full weight of the mark.
    val weight = remember { Animatable(0f) }
    // How much of the wordmark has been revealed, left to right.
    val wipe = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }

    // How much bloom this accent has earned.
    //
    // The reference this was drawn from glows red on black, and light of a colour reads as
    // light. A near-white accent does not: white on black comes out as a grey smudge, and
    // because the C is a ring the smudge also shows through its counter, which looks like
    // dirt on the screen rather than like a mark that is lit. So the bloom is scaled by how
    // much colour the accent actually carries -- full for Cinnabar or Lagoon, effectively
    // nothing for Graphite, which is the default.
    val bloom = remember(accent) {
        val hi = maxOf(accent.red, accent.green, accent.blue)
        val lo = minOf(accent.red, accent.green, accent.blue)
        val saturation = if (hi <= 0f) 0f else (hi - lo) / hi
        0.44f * saturation
    }
    val out = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        draw.animateTo(1f, tween(880, easing = LinearEasing))
        glow.animateTo(1f, tween(620))
        weight.animateTo(1f, tween(400))
        wipe.animateTo(1f, tween(640))
        // The opening is cover for the first run's fetching as well as a title card, so the
        // finished mark waits here for the screen behind it. Bounded at both ends: a beat long
        // enough to read even when everything is already in hand, and a ceiling, because a logo
        // that will not leave is worse than a screen that fills in a moment late.
        val waited = measureTimeMillis { withTimeoutOrNull(HOLD_MAX) { ready() } }
        if (waited < HOLD_MIN) delay(HOLD_MIN - waited)

        out.animateTo(0f, tween(320))
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF07070A))
            .drawWithContent {
                drawContent()
                // Fading the whole plate rather than each part keeps the hand-off to the app
                // from looking like three separate things leaving at three different times.
                if (out.value < 1f) {
                    drawRect(Color(0xFF07070A), alpha = 1f - out.value)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {

            Box(contentAlignment = Alignment.Center) {
                // The bloom under the mark. Drawn behind and wider than the C so it reads as
                // light coming off it rather than as a circle sitting behind it.
                Canvas(Modifier.size(280.dp)) {
                    val peak = bloom * glow.value
                    if (peak <= 0.01f) return@Canvas
                    val r = size.minDimension / 2f
                    drawCircle(
                        // Several stops, not two. A straight ramp from the accent to nothing
                        // leaves a visible disc edge where the gradient ends; this falls off
                        // the way light does, and the bloom has no border.
                        brush = Brush.radialGradient(
                            0.00f to accent.copy(alpha = peak),
                            0.30f to accent.copy(alpha = peak * 0.58f),
                            0.55f to accent.copy(alpha = peak * 0.24f),
                            0.78f to accent.copy(alpha = peak * 0.07f),
                            1.00f to Color.Transparent,
                            center = center,
                            radius = r,
                        ),
                        radius = r,
                    )
                }

                Canvas(Modifier.size(172.dp)) {
                    // The same geometry the mock settled on: a centreline at 0.315 of the box,
                    // a 268-degree sweep, and the mouth centred on the right.
                    val stroke = size.minDimension * (0.025f + 0.160f * weight.value)
                    val radius = size.minDimension * 0.315f
                    val box = Size(radius * 2, radius * 2)
                    val at = Offset(center.x - radius, center.y - radius)
                    drawArc(
                        color = accent,
                        startAngle = START,
                        sweepAngle = SWEEP * draw.value,
                        useCenter = false,
                        topLeft = at,
                        size = box,
                        style = Stroke(width = stroke),
                    )
                }
            }

            Box(Modifier.height(10.dp))

            Text(
                "CUELIST",
                style = TextStyle(
                    fontFamily = Wordmark,
                    fontWeight = FontWeight.W900,
                    fontSize = 56.sp,
                    letterSpacing = 0.015.em,
                ),
                color = accent,
                modifier = Modifier.drawWithContent {
                    // The wordmark arrives the way the arc did: left to right. A little past
                    // the full width so the last stem is not shaved by a rounding error.
                    clipRect(right = size.width * 1.02f * wipe.value) {
                        this@drawWithContent.drawContent()
                    }
                },
            )
        }
    }
}

/** Where the arc starts, and how far it goes: a 92-degree mouth centred on the right. */
/** The shortest the finished mark is held, and the longest it will wait for the fetch. */
private const val HOLD_MIN = 520L
private const val HOLD_MAX = 1_800L

private const val START = 46f
private const val SWEEP = 268f

/**
 * Whether this process has already played the opening.
 *
 * Deliberately not stored on disk: the question is not "has this person seen it" but "is this a
 * cold start", and a plain process-scoped flag answers exactly that. It resets when Android
 * reclaims the process, which is the moment the opening is worth showing again.
 */
var splashPlayed = false
