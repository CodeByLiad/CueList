package com.jinatra.cuelist.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.Composable
import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Motif

/**
 * Poster artwork, drawn rather than fetched, so the app has real covers before a TMDB key exists.
 *
 * Composed in a 100 x 150 space and scaled to cover whatever box it is given, the same rule as
 * object-fit: cover — the aspect ratio is locked by the caller, so nothing stretches and nothing
 * shifts once a real poster replaces it.
 */
@Composable
fun PosterArt(art: Artwork, modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val scale = maxOf(size.width / 100f, size.height / 150f)
            val dx = (size.width - 100f * scale) / 2f
            val dy = (size.height - 150f * scale) / 2f
            clipRect {
                translate(dx, dy) {
                    drawRect(Color(art.bg), Offset.Zero, Size(100f * scale, 150f * scale))
                    drawMotif(art.motif, Color(art.fg), Color(art.accent), scale)
                }
            }
        }
    }
}

private fun DrawScope.drawMotif(motif: Motif, fg: Color, accent: Color, s: Float) {
    fun rect(x: Float, y: Float, w: Float, h: Float, c: Color) =
        drawRect(c, Offset(x * s, y * s), Size(w * s, h * s))

    fun circle(cx: Float, cy: Float, r: Float, c: Color, stroke: Float? = null) = drawCircle(
        color = c, radius = r * s, center = Offset(cx * s, cy * s),
        style = stroke?.let { Stroke(width = it * s) } ?: androidx.compose.ui.graphics.drawscope.Fill,
    )

    fun poly(points: List<Pair<Float, Float>>, c: Color) {
        val p = Path().apply {
            moveTo(points[0].first * s, points[0].second * s)
            points.drop(1).forEach { lineTo(it.first * s, it.second * s) }
            close()
        }
        drawPath(p, c)
    }

    when (motif) {
        Motif.Split -> {
            circle(50f, 58f, 30f, fg)
            rect(50f, 28f, 34f, 60f, accent)
            rect(46f, 20f, 2f, 76f, accent)
        }
        Motif.Arcs -> listOf(12f, 21f, 30f).forEachIndexed { i, r ->
            circle(50f, 62f, r, if (i % 2 == 0) fg else accent, stroke = 3f)
        }
        Motif.Bands -> {
            rect(0f, 30f, 100f, 13f, fg)
            rect(0f, 50f, 100f, 22f, accent)
            rect(0f, 79f, 100f, 8f, fg)
        }
        Motif.Sun -> {
            circle(50f, 66f, 31f, fg)
            rect(0f, 80f, 100f, 22f, accent)
        }
        Motif.Diag -> {
            poly(listOf(0f to 100f, 100f to 24f, 100f to 100f), fg)
            poly(listOf(0f to 100f, 62f to 58f, 0f to 58f), accent)
        }
        Motif.Tri -> {
            poly(listOf(50f to 24f, 84f to 94f, 16f to 94f), fg)
            poly(listOf(50f to 54f, 68f to 94f, 32f to 94f), accent)
        }
        Motif.Grid -> for (row in 0..2) for (col in 0..2) {
            rect(22f + col * 20f, 32f + row * 20f, 14f, 14f,
                if ((row + col) % 2 == 0) fg else accent)
        }
        Motif.Circle -> {
            circle(50f, 60f, 27f, fg)
            circle(50f, 60f, 11f, accent)
        }
        Motif.Slash -> {
            poly(listOf(14f to 96f, 62f to 22f, 82f to 22f, 34f to 96f), fg)
            poly(listOf(50f to 96f, 86f to 40f, 86f to 96f), accent)
        }
    }
}
