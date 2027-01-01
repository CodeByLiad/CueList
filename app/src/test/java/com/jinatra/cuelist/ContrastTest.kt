package com.jinatra.cuelist

import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.ui.theme.CueAccent
import com.jinatra.cuelist.ui.theme.cueColors
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The standards set a floor of 4.5:1 for body text and 3:1 for large text and icons. Two claims
 * in this codebase depend on it being met, and both are checked here rather than trusted:
 *
 *  - every accent carries its own ink, in both modes (Color.kt);
 *  - every title's tint carries white, because the road floods the whole screen with it and
 *    draws the count, the band markers and the date column on top in white (Model.kt).
 *
 * Measured, not eyeballed. A colour that looks fine on one monitor is the commonest way an
 * accessibility floor gets broken by accident.
 */
class ContrastTest {

    private fun channel(c: Int): Double {
        val s = c / 255.0
        return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }

    private fun luminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    private fun ratio(a: Long, b: Long): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private fun argb(c: androidx.compose.ui.graphics.Color): Long =
        (c.value shr 32).toLong() and 0xFFFFFFFFL

    private val WHITE = 0xFFFFFFFFL

    @Test
    fun `every accent carries its ink in both modes`() {
        val failures = buildList {
            CueAccent.entries.forEach { a ->
                listOf(
                    Triple("${a.label} dark", argb(a.onDark), argb(a.onDarkInk)),
                    Triple("${a.label} light", argb(a.onLight), argb(a.onLightInk)),
                ).forEach { (name, bg, ink) ->
                    val r = ratio(bg, ink)
                    if (r < 4.5) add("$name is %.2f:1".format(r))
                }
            }
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    @Test
    fun `a danger button carries its ink, whichever way round the theme is`() {
        // The error colour is light on a dark page and dark on a light one, so BigButton puts
        // the opposite ink on it rather than the page's own fg. That inversion is easy to get
        // backwards, and backwards means pale salmon text on pale salmon.
        val failures = buildList {
            listOf(true, false).forEach { dark ->
                val c = cueColors(CueAccent.Default, dark)
                val ink = if (dark) c.bg0 else androidx.compose.ui.graphics.Color.White
                val r = ratio(argb(c.error), argb(ink))
                if (r < 4.5) add("${if (dark) "dark" else "light"} is %.2f:1".format(r))
            }
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    @Test
    fun `a danger row stands off the panel it sits on`() {
        // "Erase everything" and "Sign out" are error-coloured body text on bg2, not on a
        // fill. Body text, so the 4.5:1 floor applies to the text colour itself.
        val failures = buildList {
            listOf(true, false).forEach { dark ->
                val c = cueColors(CueAccent.Default, dark)
                val r = ratio(argb(c.error), argb(c.bg2))
                if (r < 4.5) add("${if (dark) "dark" else "light"} is %.2f:1".format(r))
            }
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    @Test
    fun `every seed tint carries white, because the road floods the screen with it`() {
        val failures = Catalog.seed.mapNotNull { t ->
            val r = ratio(t.art.tint, WHITE)
            if (r < 4.5) "${t.name} is %.2f:1".format(r) else null
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    @Test
    fun `tints clear the body floor with room to spare, not by a hair`() {
        // 7:1 is the AAA floor. Nothing here needs AAA, but the tint sits behind an 80sp
        // numeral AND 11sp date stamps, and the small type is what a thin margin would fail.
        val worst = Catalog.seed.minOf { ratio(it.art.tint, WHITE) }
        assertTrue("the worst tint is only %.2f:1".format(worst), worst >= 7.0)
    }

    @Test
    fun `artwork given to a title added by hand is as readable as the seed`() {
        val names = listOf("Blue Eye Samurai", "Andor", "Delhi Crime", "Pluto", "Scavengers Reign")
        val failures = names.mapNotNull { n ->
            val r = ratio(Catalog.artFor(n).tint, WHITE)
            if (r < 7.0) "$n is %.2f:1".format(r) else null
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }

    @Test
    fun `a title's shapes stand off its own tint`() {
        // Artwork is not text, so 3:1 is the right floor here. Below it the composition
        // disappears and the tile reads as a flat rectangle.
        val failures = Catalog.seed.mapNotNull { t ->
            val shape = ratio(t.art.tint, t.art.shape)
            val accent = ratio(t.art.tint, t.art.accent)
            when {
                shape < 3.0 -> "${t.name} shape is %.2f:1".format(shape)
                accent < 3.0 -> "${t.name} accent is %.2f:1".format(accent)
                else -> null
            }
        }
        assertTrue(failures.joinToString("; "), failures.isEmpty())
    }
}
