package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Band
import com.jinatra.cuelist.data.Due
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Road
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The road is the home screen, and its order is the product decision the whole app turns on:
 * what you can watch now comes first, because most of a watch list is already out. These tests
 * pin that order and the wording of the count, which is the part a careless change would break
 * invisibly.
 */
class RoadTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun series(
        id: String, name: String = id, episodes: Int = 10, aired: Int = 0, seen: Int = 0,
        status: Status = Status.Watching, dues: List<Due> = emptyList(),
    ) = Title(
        id = id, name = name, kind = Kind.Series, art = art, status = status,
        episodes = episodes, aired = aired, seen = seen, dues = dues,
    )

    private fun film(
        id: String, name: String = id,
        status: Status = Status.Wishlist, dues: List<Due> = emptyList(),
    ) = Title(
        id = id, name = name, kind = Kind.Film, art = art, status = status,
        episodes = 1, aired = 0, seen = 0, dues = dues,
    )

    @Test
    fun `the road runs ready, then dated, then undated`() {
        val titles = listOf(
            series("a", aired = 3, seen = 1),
            series("b", dues = listOf(Due("b1", "Episode 2", day = day(2027, 1, 10)))),
            series("c", dues = listOf(Due("c1", "Season 2", day = null))),
        )
        val bands = Road.stops(titles, today).map { it.band }
        assertEquals(listOf(Band.Ready, Band.Coming, Band.Undated), bands)
    }

    @Test
    fun `ready is ordered by how little is left, not alphabetically`() {
        val titles = listOf(
            series("alpha", name = "Alpha", episodes = 20, aired = 20, seen = 5),  // 15 left
            series("zulu", name = "Zulu", episodes = 9, aired = 9, seen = 7),      // 2 left
        )
        assertEquals(listOf("Zulu", "Alpha"), Road.ready(titles, today).map { it.name })
    }

    @Test
    fun `a dropped title is never ready, however much of it is out`() {
        val dropped = series("x", episodes = 8, aired = 8, seen = 3, status = Status.Dropped)
        assertTrue(Road.ready(listOf(dropped), today).isEmpty())
    }

    @Test
    fun `a finished title is not ready either`() {
        val done = series("x", episodes = 8, aired = 8, seen = 8, status = Status.Watched)
        assertTrue(Road.ready(listOf(done), today).isEmpty())
    }

    @Test
    fun `one episode waiting reads in the singular`() {
        val stop = Road.ready(listOf(series("x", name = "X", aired = 8, seen = 7)), today).single()
        assertEquals(1, stop.count)
        assertEquals("episode", stop.unitTop)
        assertEquals("ready", stop.unitBottom)
        assertEquals("X, episode 8 is waiting", stop.what)
        assertEquals("Episode 8", stop.caption)
    }

    @Test
    fun `several waiting read in the plural and name the range`() {
        val stop = Road.ready(listOf(series("x", name = "X", aired = 9, seen = 6)), today).single()
        assertEquals(3, stop.count)
        assertEquals("episodes", stop.unitTop)
        assertEquals("X, from episode 7", stop.what)
        assertEquals("Episodes 7\u20139", stop.caption)
    }

    @Test
    fun `a date counts the days to it, and tomorrow is one day`() {
        val t = series("x", name = "X", dues = listOf(Due("d", "Episode 2", day = day(2027, 1, 5))))
        val stop = Road.coming(listOf(t), today).single()
        assertEquals(1, stop.count)
        assertEquals("day", stop.unitTop)
        assertEquals("until X, Episode 2, Jan 5", stop.what)
    }

    @Test
    fun `today still counts as coming, at zero days`() {
        val t = series("x", dues = listOf(Due("d", "Episode 2", day = today.toEpochDay())))
        assertEquals(0, Road.coming(listOf(t), today).single().count)
    }

    @Test
    fun `a date that has passed leaves the road`() {
        val t = series("x", dues = listOf(Due("d", "Episode 1", day = day(2026, 12, 30))))
        assertTrue(Road.coming(listOf(t), today).isEmpty())
    }

    @Test
    fun `a moved date says so instead of quietly changing`() {
        val t = series(
            "x",
            dues = listOf(
                Due("d", "In cinemas", day = day(2027, 1, 29), movedFrom = day(2026, 12, 12)),
            ),
        )
        assertEquals("Moved from Dec 12", Road.coming(listOf(t), today).single().sub)
    }

    @Test
    fun `undated stops count the band, not themselves`() {
        val titles = listOf(
            series("a", name = "A", dues = listOf(Due("a1", "Season 2", day = null))),
            series("b", name = "B", dues = listOf(Due("b1", "Season 3", day = null))),
        )
        val stops = Road.undated(titles)
        assertEquals(2, stops.size)
        // Both say "2 with no date yet": the number describes the stretch of road, while the
        // line underneath names the one you are looking at.
        assertTrue(stops.all { it.count == 2 })
        assertEquals("A, Season 2 is announced but undated", stops[0].what)
        assertNull(stops[0].days)
    }

    @Test
    fun `episodes waiting and a date ahead are one stop, not two`() {
        val t = series(
            "severance", name = "Severance", episodes = 10, aired = 8, seen = 7,
            dues = listOf(Due("e9", "Episode 9", day = day(2027, 1, 7))),
        )
        val stops = Road.stops(listOf(t), today)
        // One card. Two read as two different shows, and the date is news about the show you
        // could already be watching, so it belongs on its second line.
        assertEquals(listOf(Band.Ready), stops.map { it.band })
        assertEquals(1, stops[0].count)
        assertTrue(stops[0].sub, stops[0].sub.contains("Episode 9, Jan 7"))
    }

    @Test
    fun `only the nearest date of a title is a stop`() {
        val t = series(
            "b", name = "B",
            dues = listOf(
                Due("b2", "Two", day = day(2027, 1, 20)),
                Due("b1", "One", day = day(2027, 1, 7)),
            ),
        )
        val stops = Road.stops(listOf(t), today)
        assertEquals(1, stops.size)
        assertEquals("One", stops.single().caption)
    }

    @Test
    fun `a film whose date has passed is ready to watch`() {
        val f = film("dune", dues = listOf(Due("r", "In cinemas", day = day(2026, 12, 1))))
        assertEquals(listOf(Band.Ready), Road.stops(listOf(f), today).map { it.band })
        assertEquals("1", Road.stops(listOf(f), today).single().count.toString())
    }

    @Test
    fun `a ready film heads the road with Out now, never with a count of one`() {
        val f = film("dune", dues = listOf(Due("r", "In cinemas", day = day(2026, 12, 1))))
        val stop = Road.stops(listOf(f), today).single()
        assertEquals("Out", stop.head)
        assertEquals("now", stop.unitTop)
        assertEquals("", stop.unitBottom)
        // Still one thing waiting, so any total that adds the road up includes it.
        assertEquals(1, stop.count)
    }

    @Test
    fun `a series still heads the road with its number`() {
        val stop = Road.stops(listOf(series("a", aired = 3, seen = 1)), today).single()
        assertEquals("2", stop.head)
        assertEquals("episodes", stop.unitTop)
        assertEquals("ready", stop.unitBottom)
    }

    @Test
    fun `a film still to come is not ready`() {
        val f = film("dune", dues = listOf(Due("r", "In cinemas", day = day(2027, 1, 29))))
        assertEquals(listOf(Band.Coming), Road.stops(listOf(f), today).map { it.band })
    }

    @Test
    fun `a film typed in with no date at all is taken as out`() {
        // Somebody typing a film in is telling you about a film, not announcing one.
        assertEquals(listOf(Band.Ready), Road.stops(listOf(film("x")), today).map { it.band })
    }

    @Test
    fun `a film announced with no date is not out`() {
        val f = film("x", dues = listOf(Due("r", "In cinemas", day = null)))
        assertEquals(listOf(Band.Undated), Road.stops(listOf(f), today).map { it.band })
    }

    @Test
    fun `nothing you have added and not finished falls off the road`() {
        // A series with no episodes out, no date, and nothing announced used to appear
        // nowhere at all, which looked like the app had lost it.
        val stops = Road.stops(listOf(series("quiet", name = "Quiet")), today)
        assertEquals(listOf(Band.Undated), stops.map { it.band })
        assertEquals("Quiet", stops.single().name)
        assertEquals("No date yet", stops.single().caption)
    }

    @Test
    fun `the gap is the wait, floored so it can hold a date, and capped`() {
        // The floor exists because the date and its dot sit in this break.
        assertEquals(64, Road.gapDp(0))
        assertEquals(88, Road.gapDp(10))
        assertEquals(216, Road.gapDp(365))
    }

    @Test
    fun `every gap can hold the date that sits in it`() {
        // Two lines of stamp, two 4dp gaps and a 16dp dot come to 52.
        for (wait in 0..400) assertTrue(Road.gapDp(wait) >= 52)
    }

    @Test
    fun `a longer wait is never a shorter gap`() {
        var last = 0
        for (wait in 0..400) {
            val gap = Road.gapDp(wait)
            assertTrue("wait $wait shrank the gap", gap >= last)
            last = gap
        }
    }

    @Test
    fun `only a long wait is worth saying out loud`() {
        assertNull(Road.gapLabel(Band.Coming, 9))
        assertEquals("10 days of nothing", Road.gapLabel(Band.Coming, 10))
        // The ready band is all one day, so a gap label there would be meaningless.
        assertNull(Road.gapLabel(Band.Ready, 30))
    }

    @Test
    fun `waits are measured from the stop before, and reset at a band edge`() {
        val t = listOf(
            series("a", aired = 3, seen = 1),
            // Two titles, not two dates on one: a title is one stop now, so a second wait
            // has to come from a second title.
            series("b", name = "B", dues = listOf(Due("b1", "One", day = day(2027, 1, 7)))),
            series("c", name = "C", dues = listOf(Due("c1", "Two", day = day(2027, 1, 20)))),
        )
        val stops = Road.stops(t, today)
        // ready(0), then the first date is 3 from the band's own start, then 13 more.
        assertEquals(listOf(0, 3, 13), Road.waits(stops))
    }

    /* ----------------------------------------------- finished titles leave the road */

    @Test
    fun `a title you have watched is not still counting down`() {
        // Marking a film watched used to leave it counting down to its own cinema release,
        // reminder and all, which is the bug this pins.
        val due = Due(id = "d1", label = "In cinemas", day = day(2027, 2, 1))
        val watched = series("done", status = Status.Watched, dues = listOf(due))
        assertTrue(Road.coming(listOf(watched), today).isEmpty())
    }

    @Test
    fun `a watched title with an undated sequel is off the road too`() {
        val due = Due(id = "d1", label = "Season 2", day = null)
        val watched = series("done", status = Status.Watched, dues = listOf(due))
        assertTrue(Road.undated(listOf(watched)).isEmpty())
    }

    @Test
    fun `a watched title offers nothing ready, even with episodes unticked`() {
        // Saying you are done with it beats the arithmetic that says three are unwatched.
        val watched = series("done", episodes = 10, aired = 5, seen = 2, status = Status.Watched)
        assertTrue(Road.ready(listOf(watched), today).isEmpty())
    }

    @Test
    fun `dropped is still off the road, which was already true`() {
        val due = Due(id = "d1", label = "Episode 4", day = day(2027, 2, 1))
        val dropped = series("gone", status = Status.Dropped, dues = listOf(due))
        assertTrue(Road.coming(listOf(dropped), today).isEmpty())
        assertTrue(Road.undated(listOf(dropped)).isEmpty())
    }

    @Test
    fun `a title you are still watching keeps its countdown`() {
        val due = Due(id = "d1", label = "Episode 4", day = day(2027, 2, 1))
        val live = series("live", status = Status.Watching, dues = listOf(due))
        assertEquals(1, Road.coming(listOf(live), today).size)
    }

    @Test
    fun `a stop knows whether its date moved`() {
        // The head's "1 moved" pill scrolls to this stop, so it has to be findable.
        val moved = Due(id = "d1", label = "Episode 4", day = day(2027, 2, 1),
            movedFrom = day(2027, 1, 18))
        val steady = Due(id = "d2", label = "Episode 5", day = day(2027, 2, 8))
        val stops = Road.coming(
            listOf(series("a", dues = listOf(moved)), series("b", dues = listOf(steady))),
            today,
        )
        assertTrue(stops.first { it.titleId == "a" }.moved)
        assertFalse(stops.first { it.titleId == "b" }.moved)
    }
}

/**
 * What the stamp beside a ready stop is allowed to claim.
 *
 * "Out now" is a statement about the whole thing. On a show two episodes into a seven-episode
 * run it is false, and saying it is the quickest way to make a tracker look like it is not
 * paying attention to the thing it is tracking.
 */
class AiringStampTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun series(id: String, episodes: Int, aired: Int, seen: Int = 0, dues: List<Due> = emptyList()) =
        Title(
            id = id, name = id, kind = Kind.Series, art = art, status = Status.Watching,
            episodes = episodes, aired = aired, seen = seen, dues = dues,
        )

    @Test
    fun `a show part-way through its run is airing, not out`() {
        val hp = series("hp", episodes = 7, aired = 2)
        assertTrue(Road.airing(hp))
        val stop = Road.ready(listOf(hp), today).single()
        assertEquals("Still", stop.stampTop)
        assertEquals("airing", stop.stampBottom)
    }

    @Test
    fun `a show whose run has finished is out now`() {
        val done = series("reacher", episodes = 8, aired = 8)
        assertFalse(Road.airing(done))
        val stop = Road.ready(listOf(done), today).single()
        assertEquals("Out", stop.stampTop)
        assertEquals("now", stop.stampBottom)
    }

    @Test
    fun `a film is never airing`() {
        val f = Title(
            id = "f", name = "Dune", kind = Kind.Film, art = art, status = Status.Wishlist,
            episodes = 1, aired = 0, seen = 0,
        )
        assertFalse(Road.airing(f))
        assertEquals("Out", Road.ready(listOf(f), today).single().stampTop)
    }

    @Test
    fun `airing is about the run, not about having a date`() {
        // Between seasons: nothing dated, and still far from finished.
        val between = series("s", episodes = 24, aired = 12)
        assertTrue(Road.airing(between))
    }
}

/**
 * The Upcoming filter.
 *
 * It is not the Coming band with a different name. On the road a title sits in one place only,
 * so a show you can already watch is in Ready even when its next episode is dated -- and a
 * person who taps Upcoming is asking what is still to come, which that episode is.
 */
class UpcomingFilterTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun series(id: String, aired: Int, dues: List<Due> = emptyList(), status: Status = Status.Watching) =
        Title(
            id = id, name = id, kind = Kind.Series, art = art, status = status,
            episodes = 10, aired = aired, seen = 0, dues = dues,
        )

    @Test
    fun `a show you can already watch is still upcoming when its next episode is dated`() {
        val hp = series("hp", aired = 2, dues = listOf(Due(id = "Episode 3", label = "Episode 3", day = day(2027, 1, 12))))
        // On the road it is one stop, in Ready.
        assertEquals(listOf(Band.Ready), Road.stops(listOf(hp), today).map { it.band })
        // Under Upcoming it is the date it still has ahead of it.
        val up = Road.upcoming(listOf(hp), today).single()
        assertEquals(Band.Coming, up.band)
        assertEquals("Episode 3", up.caption)
        assertEquals(8, up.days)
    }

    @Test
    fun `only the nearest date of a title is upcoming`() {
        val t = series(
            "t", aired = 0,
            dues = listOf(
                Due(id = "Episode 1", label = "Episode 1", day = day(2027, 1, 20)),
                Due(id = "Episode 2", label = "Episode 2", day = day(2027, 1, 27)),
            ),
        )
        assertEquals(listOf("Episode 1"), Road.upcoming(listOf(t), today).map { it.caption })
    }

    @Test
    fun `something announced without a date is a promise, so it is upcoming`() {
        val t = series("t", aired = 0, dues = listOf(Due(id = "Season 2", label = "Season 2", day = null)))
        val up = Road.upcoming(listOf(t), today).single()
        assertEquals(Band.Undated, up.band)
    }

    @Test
    fun `an old title carrying no date at all is not upcoming`() {
        val t = series("t", aired = 10)
        assertTrue(Road.upcoming(listOf(t), today).isEmpty())
        // It is released, though, and the road still has it.
        assertEquals(1, Road.ready(listOf(t), today).size)
    }

    @Test
    fun `nothing you are finished with is upcoming`() {
        val t = series("t", aired = 0, dues = listOf(Due(id = "Episode 1", label = "Episode 1", day = day(2027, 2, 1))), status = Status.Watched)
        assertTrue(Road.upcoming(listOf(t), today).isEmpty())
    }

    @Test
    fun `a past date is behind you, not ahead`() {
        val t = series("t", aired = 1, dues = listOf(Due(id = "Episode 1", label = "Episode 1", day = day(2026, 12, 1))))
        assertTrue(Road.upcoming(listOf(t), today).isEmpty())
    }
}

/**
 * The library's badge answers a different question from the road's band: not "can I watch this
 * tonight" but "has this come out". A film you saw last year is still released, and the test
 * that matters most here is the one that keeps those two apart.
 */
class ReleaseBadgeTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun film(dues: List<Due> = emptyList(), status: Status = Status.Wishlist, seen: Int = 0) =
        Title(
            id = "f", name = "A film", kind = Kind.Film, art = art, status = status,
            episodes = 1, aired = 0, seen = seen, dues = dues,
        )

    private fun series(episodes: Int, aired: Int, dues: List<Due> = emptyList()) = Title(
        id = "s", name = "A show", kind = Kind.Series, art = art, status = Status.Watching,
        episodes = episodes, aired = aired, seen = 0, dues = dues,
    )

    @Test
    fun `a film whose date has passed is released`() {
        val t = film(listOf(Due(id = "d", label = "In cinemas", day = day(2026, 11, 1))))
        assertEquals(Road.Release.Out, Road.release(t, today))
        assertEquals("Released", Road.badge(t, today))
    }

    @Test
    fun `a film still to come says when, not just that it is coming`() {
        val t = film(listOf(Due(id = "d", label = "In cinemas", day = day(2027, 3, 9))))
        assertEquals(Road.Release.Coming, Road.release(t, today))
        assertEquals("Mar 9", Road.badge(t, today))
    }

    @Test
    fun `something announced with no date at all is upcoming`() {
        val t = film(listOf(Due(id = "d", label = "Announced", day = null)))
        assertEquals(Road.Release.Coming, Road.release(t, today))
        assertEquals("Upcoming", Road.badge(t, today))
    }

    @Test
    fun `a film typed in by hand counts as out`() {
        assertEquals(Road.Release.Out, Road.release(film(), today))
    }

    @Test
    fun `a show part-way through its run is airing`() {
        assertEquals(Road.Release.Airing, Road.release(series(episodes = 8, aired = 3), today))
        assertEquals("Airing", Road.badge(series(episodes = 8, aired = 3), today))
    }

    @Test
    fun `a show airing has its state read before its dates`() {
        val t = series(
            episodes = 8, aired = 3,
            dues = listOf(Due(id = "d", label = "Episode 4", day = day(2027, 1, 11))),
        )
        assertEquals(Road.Release.Airing, Road.release(t, today))
    }

    @Test
    fun `a show whose run has finished is released`() {
        assertEquals(Road.Release.Out, Road.release(series(episodes = 8, aired = 8), today))
    }

    @Test
    fun `a film you have already watched is still released`() {
        val watched = film(
            dues = listOf(Due(id = "d", label = "In cinemas", day = day(2026, 5, 2))),
            status = Status.Watched, seen = 1,
        )
        // The road would not call this ready, because ready means waiting for you.
        assertEquals(0, Road.readyCount(watched, today))
        assertEquals(Road.Release.Out, Road.release(watched, today))
    }
}
