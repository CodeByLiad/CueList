package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.ui.screens.whichAreMine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which search results are already yours.
 *
 * This was decided by the name alone, and a name is not a film. One "Art of Love" added by
 * hand marked four different films and three different series as already on the list, so the
 * only one the screen offered to add was the one called something else. The rule is pinned
 * here because the failure looks exactly like the screen working.
 */
class MineTest {

    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun mine(name: String, sourceId: String = "") =
        Title("id-$name-$sourceId", name, Kind.Film, art, Status.Wishlist, sourceId = sourceId)

    private fun found(name: String, sourceId: String, year: Int) = Lookup.Found(
        source = Lookup.Source.Tmdb, sourceId = sourceId, name = name,
        kind = Kind.Film, year = year, poster = null,
    )

    @Test
    fun `one added by hand claims one result, not every film sharing its name`() {
        val results = listOf(
            found("Art of Love", "movie/1", 2021),
            found("Art of Love", "movie/2", 1983),
            found("Art of Love", "movie/3", 1928),
            found("Art of Falling in Love", "movie/4", 2019),
        )
        val got = whichAreMine(listOf(mine("Art of Love")), results)
        assertEquals("only one result is mine", 1, got.size)
        assertEquals("movie/1", got.keys.single())
        assertNull("a different film is not mine", got["movie/4"])
    }

    @Test
    fun `two added by hand claim two results, one each`() {
        val results = listOf(
            found("Art of Love", "movie/1", 2021),
            found("Art of Love", "movie/2", 1983),
            found("Art of Love", "movie/3", 1928),
        )
        val got = whichAreMine(listOf(mine("Art of Love"), mine("Art of Love")), results)
        assertEquals(2, got.size)
        assertEquals(setOf("movie/1", "movie/2"), got.keys)
    }

    @Test
    fun `a title from a catalogue matches its own id and nothing else`() {
        val results = listOf(
            found("Art of Love", "movie/1", 2021),
            found("Art of Love", "movie/2", 1983),
        )
        val got = whichAreMine(listOf(mine("Art of Love", "movie/2")), results)
        assertEquals(setOf("movie/2"), got.keys)
    }

    @Test
    fun `an id beats a name, so the hand-typed one still finds a result of its own`() {
        val results = listOf(
            found("Art of Love", "movie/1", 2021),
            found("Art of Love", "movie/2", 1983),
        )
        val got = whichAreMine(
            listOf(mine("Art of Love", "movie/2"), mine("Art of Love")),
            results,
        )
        assertEquals(2, got.size)
        assertEquals("movie/2", got["movie/2"]?.sourceId)
        assertEquals("", got["movie/1"]?.sourceId)
    }

    @Test
    fun `nothing of yours means nothing is claimed`() {
        val results = listOf(found("Dunkirk", "movie/9", 2017))
        assertEquals(emptyMap<String, Title>(), whichAreMine(emptyList(), results))
    }
}
