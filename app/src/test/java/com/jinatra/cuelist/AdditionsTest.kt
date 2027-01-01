package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Imports
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Season
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private val ART = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

private fun title(
    name: String,
    kind: Kind = Kind.Series,
    episodes: Int = 12,
    aired: Int = 12,
    seen: Int = 0,
    status: Status = Status.Watching,
    runtime: Int = 0,
    seasons: List<Season> = emptyList(),
    rating: Int = 0,
    addedOn: Long = 0L,
) = Title(
    id = "id-$name", name = name, kind = kind, art = ART, status = status,
    episodes = episodes, aired = aired, seen = seen, runtime = runtime,
    seasons = seasons, rating = rating, addedOn = addedOn,
)

/** Which episode to put on. "8 ready" is a count; this is an answer. */
class NextUpTest {

    @Test
    fun `a film has no next episode`() {
        assertNull(title("Dunkirk", Kind.Film, episodes = 1, aired = 1).nextUp)
    }

    @Test
    fun `nothing waiting means nothing to name`() {
        assertNull(title("Severance", episodes = 9, aired = 9, seen = 9).nextUp)
    }

    @Test
    fun `one season counts straight through, with the runtime where it is known`() {
        assertEquals("Episode 4 \u00b7 42 min", title("Dark", seen = 3, runtime = 42).nextUp)
    }

    @Test
    fun `no runtime means no runtime, not nought minutes`() {
        assertEquals("Episode 4", title("Dark", seen = 3, runtime = 0).nextUp)
    }

    @Test
    fun `several seasons are counted into a season and an episode`() {
        val t = title(
            "Vinland", episodes = 48, aired = 48, seen = 27, runtime = 24,
            seasons = listOf(Season(1, "", 24), Season(2, "", 24)),
        )
        // 27 watched, so the 28th is next: season one ends at 24, making it the fourth of two.
        assertEquals("S2 E4 \u00b7 24 min", t.nextUp)
    }

    @Test
    fun `the last episode of a season is still in that season`() {
        val t = title(
            "Vinland", episodes = 48, aired = 48, seen = 23,
            seasons = listOf(Season(1, "", 24), Season(2, "", 24)),
        )
        assertEquals("S1 E24", t.nextUp)
    }

    @Test
    fun `dropped has nothing waiting however much is left`() {
        assertNull(title("Lost", seen = 2, status = Status.Dropped).nextUp)
    }
}

/** Sorting a list you can actually find things in. */
class OrderTest {

    private val lib = Library(
        titles = listOf(
            title("Banshee", addedOn = 100, rating = 2, seen = 6, episodes = 12),
            title("Arrival", addedOn = 300, rating = 5, seen = 1, episodes = 1),
            title("Chernobyl", addedOn = 200, rating = 4, seen = 5, episodes = 5),
            title("Dune", addedOn = 0, rating = 0, seen = 0, episodes = 10),
        )
    )

    private fun names(o: Library.Order) = lib.sorted(lib.titles, o).map { it.name }

    @Test
    fun `recently added puts the newest first`() {
        assertEquals(listOf("Arrival", "Chernobyl", "Banshee", "Dune"), names(Library.Order.Added))
    }

    @Test
    fun `a title from before the stamp existed sorts last, not first`() {
        assertEquals("Dune", names(Library.Order.Added).last())
    }

    @Test
    fun `by name ignores case`() {
        assertEquals(listOf("Arrival", "Banshee", "Chernobyl", "Dune"), names(Library.Order.Name))
    }

    @Test
    fun `your rating puts the best first and the unrated last`() {
        assertEquals(listOf("Arrival", "Chernobyl", "Banshee", "Dune"), names(Library.Order.Rated))
    }

    @Test
    fun `how far in is a share, not a count`() {
        // Chernobyl and Arrival are finished; Banshee is half; Dune is untouched.
        assertEquals("Dune", names(Library.Order.Progress).last())
        assertEquals("Banshee", names(Library.Order.Progress)[2])
    }

    @Test
    fun `your order is still the old one, so nothing moved under anybody`() {
        val shelf = lib.sorted(lib.titles, Library.Order.Shelf).map { it.name }
        assertEquals(lib.filtered(null).map { it.name }, shelf)
    }
}

/** A title knows the day it arrived. */
class AddedOnTest {

    @Test
    fun `adding stamps today`() {
        val day = LocalDate.of(2027, 1, 1).toEpochDay()
        val lib = Library().add(title("Dune", addedOn = 0), day)
        assertEquals(day, lib.titles.single().addedOn)
    }

    @Test
    fun `a title that already knows its day keeps it`() {
        val lib = Library().add(title("Dune", addedOn = 55), 900)
        assertEquals(55, lib.titles.single().addedOn)
    }
}

/** Somebody else's list, with the days they watched on. */
class LetterboxdTest {

    private val diary = """
        Date,Name,Year,Letterboxd URI,Rating,Rewatch,Tags,Watched Date
        2024-03-20,Sicario,2015,https://boxd.it/aaa,4.5,No,,2024-03-17
        2024-03-21,Arrival,2016,https://boxd.it/bbb,5,No,,2024-03-19
    """.trimIndent()

    private val watchlist = """
        Date,Name,Year,Letterboxd URI
        2024-01-02,Memento,2000,https://boxd.it/ccc
    """.trimIndent()

    @Test
    fun `a diary is recognised as Letterboxd, not as a plain spreadsheet`() {
        assertEquals(Imports.Format.Letterboxd, Imports.parse(diary).format)
    }

    @Test
    fun `it reads the names and rounds the half stars up`() {
        val items = Imports.parse(diary).items
        assertEquals(listOf("Sicario", "Arrival"), items.map { it.name })
        assertEquals(5, items[0].rating)      // 4.5 rounds up
        assertEquals(5, items[1].rating)
    }

    @Test
    fun `the watched date wins over the day the entry was written`() {
        val items = Imports.parse(diary).items
        assertEquals(LocalDate.of(2024, 3, 17).toEpochDay(), items[0].watchedOn)
        assertEquals(LocalDate.of(2024, 3, 19).toEpochDay(), items[1].watchedOn)
    }

    @Test
    fun `a diary entry counts as watched`() {
        assertTrue(Imports.parse(diary).items.all { it.status == Status.Watched })
        assertTrue(Imports.parse(diary).items.all { it.kind == Kind.Film })
    }

    @Test
    fun `a watchlist is things you have not seen, and carries no day`() {
        val items = Imports.parse(watchlist).items
        assertEquals(1, items.size)
        assertEquals(Status.Wishlist, items[0].status)
        assertEquals(0, items[0].seen)
        assertNull(items[0].watchedOn)
    }

    @Test
    fun `a row with no name is skipped rather than added as a blank`() {
        val holed = "Date,Name,Year,Letterboxd URI,Rating,Watched Date\n" +
            "2024-03-20,,2015,https://boxd.it/aaa,4,2024-03-17\n" +
            "2024-03-21,Arrival,2016,https://boxd.it/bbb,5,2024-03-19"
        val p = Imports.parse(holed)
        assertEquals(1, p.items.size)
        assertEquals(1, p.skipped)
        assertNotNull(p.items[0].watchedOn)
    }
}
