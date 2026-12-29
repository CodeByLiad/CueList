package com.jinatra.cuelist

import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Now Watching bar is on screen at all times, so every state it can reach has to be covered
 * here rather than discovered on a device.
 */
class LibraryTest {

    @Test
    fun `starts on the next unwatched aired episode`() {
        val next = Library().nextUp()
        assertNotNull(next)
        assertEquals("Severance", next!!.title.name)
        assertEquals(8, next.episode.number)
        assertEquals("Sweet Vitriol", next.episode.title)
        assertTrue("an aired episode must be markable", next.markable)
    }

    @Test
    fun `marking the last aired episode leaves an unmarkable next`() {
        var library = Library()
        val first = library.nextUp()!!
        library = library.toggle(first.title, first.episode)

        val next = library.nextUp()!!
        assertEquals(9, next.episode.number)
        assertFalse("an unaired episode must not be markable", next.markable)
        assertEquals("Airs Thu 1 Jan", next.episode.meta)
    }

    @Test
    fun `nothing left to watch reports no next episode rather than a fabricated one`() {
        var library = Library()
        library.titles.filter { it.status == Status.Watching }.forEach { title ->
            title.episodes.forEach { ep -> library = library.setWatched(title, ep, true) }
        }
        assertNull(library.nextUp())
    }

    @Test
    fun `unmarking an episode moves the bar back to it`() {
        val library = Library()
        val severance = Catalog.severance
        val episodeSeven = severance.seasons.getValue(2).first { it.number == 7 }
        val rolledBack = library.setWatched(severance, episodeSeven, false)

        assertEquals(7, rolledBack.nextUp()!!.episode.number)
    }

    @Test
    fun `episode codes carry a season only where the title has seasons`() {
        val library = Library()
        assertEquals("S2 E8", library.nextUp()!!.code())

        val frieren = library.titles.first { it.id == "frieren" }
        assertFalse("one season numbered 1 needs no season in the code", frieren.showSeason)

        val arcane = library.titles.first { it.id == "arcane" }
        assertTrue("two seasons means the code carries one", arcane.showSeason)
        assertEquals("S2 E7", library.nextEpisode(arcane)!!.let {
            "S${it.season} E${it.number}"
        })
    }

    @Test
    fun `season progress counts only that season`() {
        val library = Library()
        assertEquals(9 to 9, library.seasonProgress(Catalog.severance, 1))
        assertEquals(7 to 10, library.seasonProgress(Catalog.severance, 2))
    }

    @Test
    fun `toggling does not mutate the original library`() {
        val original = Library()
        val next = original.nextUp()!!
        original.toggle(next.title, next.episode)

        assertEquals(
            "toggle must return a new value, not mutate in place",
            8, original.nextUp()!!.episode.number,
        )
    }
}
