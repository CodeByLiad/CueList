package com.jinatra.cuelist.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Motif

/**
 * A title's artwork, drawn rather than fetched.
 *
 * CueList ships no network layer and no images, so every title has to make its own picture out
 * of three colours and one composition. Each motif is laid out in fractions of the box it is
 * given, which is why the same artwork reads both as a 2:3 poster in a list and as a 16:9 tile
 * two hundred points tall on the road.
 *
 * This is honestly a stand-in for real stills. It is here because a grey rectangle is worse,
 * and because it means the app has no reason to talk to anyone about what you are watching.
 */
@Composable
fun TitleArt(
    art: Artwork,
    title: String,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.semantics { contentDescription = "Artwork for $title" }) {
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
