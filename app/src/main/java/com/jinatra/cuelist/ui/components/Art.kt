package com.jinatra.cuelist.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Posters
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.ui.theme.Cue
import kotlinx.coroutines.delay

/**
 * A title's artwork, drawn rather than fetched.
 *
 * Every title can make its own picture out of three colours and one composition, with no
 * network and no licence attached to it. Each motif is laid out in fractions of the box it is
 * given, which is why the same artwork reads both as a 2:3 poster in a list and as a 16:9 tile
 * two hundred points tall on the road.
 *
 * Titles that came from AniList or TMDB have a real poster as well, and [Cover] puts it on top
 * of this. The painting is not a placeholder for it: it is what shows while the poster loads,
 * what shows offline, what shows for a title typed in by hand, and what shows for anyone who
 * would rather the app fetched nothing.
 */
@Composable
fun TitleArt(
    art: Artwork,
    title: String,
    modifier: Modifier = Modifier,
) {
    // Clipped, because a motif is laid out in fractions of the box it is given and some of
    // those fractions land outside it. [arcs] is the plain case: its rings are centred near
    // the bottom edge with a radius taken from the width, so in a slot far wider than it is
    // tall -- the title page's header is a whole phone across and 330dp deep -- the outer
    // ring reaches hundreds of points below the header and draws its curve straight across
    // the synopsis. Compose does not clip a Canvas to its own bounds unasked.
    Canvas(
        modifier
            .clipToBounds()
            .semantics { contentDescription = "Artwork for $title" }
    ) {
        val tint = Color(art.tint)
        val shape = Color(art.shape)
        val accent = Color(art.accent)
        drawRect(tint)
        when (art.motif) {
            Motif.Split -> split(shape, accent)
            Motif.Arcs -> arcs(shape, accent)
            Motif.Bands -> bands(shape, accent)
            Motif.Sun -> sun(shape, accent)
            Motif.Diag -> diag(shape, accent)
            Motif.Tri -> tri(shape, accent)
            Motif.Grid -> grid(shape, accent)
            Motif.Circle -> circle(shape, accent)
            Motif.Slash -> slash(shape, accent)
        }
    }
}

private fun DrawScope.w(f: Float) = size.width * f
private fun DrawScope.h(f: Float) = size.height * f

private fun DrawScope.split(shape: Color, accent: Color) {
    drawCircle(shape, radius = minOf(w(0.36f), h(0.5f)), center = Offset(w(0.37f), h(0.54f)))
    drawRect(accent, topLeft = Offset(w(0.37f), h(0.1f)), size = Size(w(0.26f), h(0.87f)))
    drawCircle(accent.copy(alpha = 0.5f), radius = minOf(w(0.09f), h(0.16f)), center = Offset(w(0.82f), h(0.3f)))
}

private fun DrawScope.arcs(shape: Color, accent: Color) {
    val c = Offset(w(0.5f), h(0.9f))
    listOf(0.26f, 0.42f, 0.58f, 0.74f).forEachIndexed { i, r ->
        drawCircle(
            color = if (i % 2 == 0) shape else accent,
            radius = minOf(w(r), h(r * 1.5f)),
            center = c,
            style = Stroke(width = minOf(w(0.025f), h(0.04f)).coerceAtLeast(2f)),
        )
    }
}

private fun DrawScope.bands(shape: Color, accent: Color) {
    drawRect(shape, topLeft = Offset(0f, h(0.15f)), size = Size(size.width, h(0.12f)))
    drawRect(accent, topLeft = Offset(0f, h(0.36f)), size = Size(size.width, h(0.22f)))
    drawRect(shape, topLeft = Offset(0f, h(0.68f)), size = Size(size.width, h(0.08f)))
    drawRect(accent, topLeft = Offset(0f, h(0.85f)), size = Size(size.width, h(0.05f)))
}

private fun DrawScope.sun(shape: Color, accent: Color) {
    drawCircle(shape, radius = minOf(w(0.22f), h(0.38f)), center = Offset(w(0.5f), h(0.58f)))
    drawPath(
        Path().apply {
            moveTo(0f, size.height)
            quadraticTo(w(0.25f), h(0.68f), w(0.5f), h(0.83f))
            quadraticTo(w(0.75f), h(0.98f), size.width, h(0.74f))
            lineTo(size.width, size.height)
            close()
        },
        accent,
    )
}

private fun DrawScope.diag(shape: Color, accent: Color) {
    drawPath(
        Path().apply {
            moveTo(0f, size.height); lineTo(size.width, h(0.12f))
            lineTo(size.width, size.height); close()
        },
        shape,
    )
    drawPath(
        Path().apply {
            moveTo(0f, size.height); lineTo(w(0.5f), h(0.5f)); lineTo(0f, h(0.5f)); close()
        },
        accent,
    )
}

private fun DrawScope.tri(shape: Color, accent: Color) {
    drawPath(
        Path().apply {
            moveTo(w(0.5f), h(0.13f)); lineTo(w(0.84f), h(0.95f))
            lineTo(w(0.16f), h(0.95f)); close()
        },
        shape,
    )
    drawPath(
        Path().apply {
            moveTo(w(0.5f), h(0.44f)); lineTo(w(0.68f), h(0.95f))
            lineTo(w(0.32f), h(0.95f)); close()
        },
        accent,
    )
    drawPath(
        Path().apply {
            moveTo(w(0.16f), h(0.61f)); lineTo(w(0.32f), h(0.95f)); lineTo(0f, h(0.95f)); close()
        },
        accent.copy(alpha = 0.7f),
    )
}

private fun DrawScope.grid(shape: Color, accent: Color) {
    val cols = 4
    val rows = 3
    val cw = w(0.17f)
    val ch = h(0.21f)
    val x0 = (size.width - (cols * cw + (cols - 1) * w(0.02f))) / 2f
    val y0 = (size.height - (rows * ch + (rows - 1) * h(0.03f))) / 2f
    for (r in 0 until rows) for (c in 0 until cols) {
        drawRect(
            color = if ((r + c) % 2 == 0) shape else accent,
            topLeft = Offset(x0 + c * (cw + w(0.02f)), y0 + r * (ch + h(0.03f))),
            size = Size(cw, ch),
        )
    }
}

private fun DrawScope.circle(shape: Color, accent: Color) {
    drawCircle(shape, radius = minOf(w(0.2f), h(0.34f)), center = Offset(w(0.5f), h(0.48f)))
    drawCircle(accent, radius = minOf(w(0.083f), h(0.14f)), center = Offset(w(0.5f), h(0.48f)))
    drawRect(accent.copy(alpha = 0.6f), topLeft = Offset(0f, h(0.89f)), size = Size(size.width, h(0.11f)))
}

private fun DrawScope.slash(shape: Color, accent: Color) {
    drawPath(
        Path().apply {
            moveTo(w(0.1f), size.height); lineTo(w(0.44f), h(0.06f))
            lineTo(w(0.59f), h(0.06f)); lineTo(w(0.25f), size.height); close()
        },
        shape,
    )
    drawPath(
        Path().apply {
            moveTo(w(0.47f), size.height); lineTo(w(0.75f), h(0.21f))
            lineTo(w(0.75f), size.height); close()
        },
        accent,
    )
}

/* ---------------------------------------------------------------- posters */

/**
 * Whether a cover may fetch its poster.
 *
 * A composition local rather than a parameter because every list row, road tile and title
 * header would otherwise have to be handed the same setting through four screens that have no
 * other reason to know about it. The theme's colours already travel this way.
 */
val LocalShowPosters = staticCompositionLocalOf { true }

/**
 * A title's picture: its poster if there is one and it arrives, its painting if not.
 *
 * The painting is drawn first and stays underneath, so there is never an empty box waiting and
 * never a jump in layout when the poster lands — it fades in over a picture that was already
 * the right shape. Offline, with posters turned off, or for a title added by hand, this is
 * simply [TitleArt] and costs nothing.
 */
@Composable
fun Cover(
    art: Artwork,
    name: String,
    poster: String,
    modifier: Modifier = Modifier,
    width: Dp = Dp.Unspecified,
) {
    val show = LocalShowPosters.current
    val context = LocalContext.current
    val density = LocalDensity.current
    // The address of the copy that fits this slot. Left unspecified it stays whatever the
    // service gave, which is right for the road's full-width card and wrong for a 48dp row:
    // see [Posters.sized].
    val wanted = remember(poster, width, density) {
        if (width == Dp.Unspecified) poster
        else Posters.sized(poster, with(density) { width.roundToPx() })
    }
    // Three states, not two. A picture that has not arrived yet and a picture that is never
    // going to arrive want different things drawn, and until now they got the same thing:
    // the painted artwork, which looks like an answer rather than like waiting. On a list of
    // search results that reads as the app having found the wrong films.
    var shown by remember(wanted) {
        mutableStateOf(
            when {
                !show || wanted.isBlank() -> Shown.Painted
                Posters.peek(wanted) != null -> Shown.Picture(Posters.peek(wanted)!!.asImageBitmap())
                else -> Shown.Waiting
            },
        )
    }

    LaunchedEffect(wanted, show) {
        if (shown is Shown.Waiting) {
            val bitmap = Posters.load(context, wanted)
            // A picture that cannot be fetched falls back to the painting rather than
            // shimmering for ever. Offline, the list still looks like a list.
            shown = bitmap?.let { Shown.Picture(it.asImageBitmap()) } ?: Shown.Painted

            // Then one more go, quietly, with the painting already up. Ten pictures asked
            // for at the same moment is enough for one of them to lose, and the one that
            // lost should not stay lost until the app is killed and reopened.
            if (bitmap == null) {
                delay(Posters.FORGET_FAILURE_MS + 500)
                Posters.load(context, wanted)?.let { shown = Shown.Picture(it.asImageBitmap()) }
            }
        }
    }

    Box(modifier) {
        when (val state = shown) {
            Shown.Painted -> TitleArt(art, name, Modifier.matchParentSize())
            Shown.Waiting -> Skeleton(Modifier.matchParentSize())
            is Shown.Picture -> {
                val fade = remember(state.image) { Animatable(0f) }
                LaunchedEffect(state.image) { fade.animateTo(1f, tween(200)) }
                // Underneath, so the 200ms the picture takes to come up is not spent over
                // bare background. The painting is already this title's own colours.
                TitleArt(art, name, Modifier.matchParentSize())
                Image(
                    bitmap = state.image,
                    // The painting underneath already carries the description, and a screen
                    // reader announcing the same artwork twice is worse than once.
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = fade.value },
                )
            }
        }
    }
}

/** What a [Cover] has to draw right now. */
private sealed interface Shown {
    /** No picture is coming: none exists, posters are off, or fetching it failed. */
    data object Painted : Shown

    /** A picture is expected and has not arrived. */
    data object Waiting : Shown

    data class Picture(val image: ImageBitmap) : Shown
}

/**
 * The shape of something that is on its way.
 *
 * A sweep rather than a still grey block, because a still block is indistinguishable from a
 * thing that has finished loading and turned out to be empty. It says nothing about what the
 * picture is, which is the point: the painted artwork said something, and what it said was
 * wrong.
 */
@Composable
fun Skeleton(modifier: Modifier = Modifier) {
    val move = rememberInfiniteTransition(label = "skeleton")
    val sweep by move.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_100, easing = LinearEasing)),
        label = "sweep",
    )
    val base = Cue.colors.bg2
    val lift = Cue.colors.hairline
    Box(
        modifier.drawWithCache {
            val span = size.width * 2.2f
            val from = -span + (size.width + span) * sweep
            val brush = Brush.linearGradient(
                0f to base,
                0.5f to lift,
                1f to base,
                start = Offset(from, 0f),
                end = Offset(from + span, 0f),
            )
            onDrawBehind { drawRect(brush) }
        },
    )
}
