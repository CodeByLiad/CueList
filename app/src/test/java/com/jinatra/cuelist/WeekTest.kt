package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Due
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.data.Week
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The week.
 *
 * Seven days, always all seven, including the empty ones — the shape of the week is the thing
 * someone opens this for, and a view that silently dropped the quiet days would be a list of
 * dates pretending to be a calendar.
 */
class WeekTest {

    // A Monday, so the weekday names below are checkable rather than incidental.
    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun t(
        id: String, status: Status = Status.Watching, dues: List<Due> = emptyList(),
    ) = Title(
        id = id, name = id, kind = Kind.Series, art = art, status = status,
        episodes = 10, aired = 0, seen = 0, dues = dues,
    )

    @Test
    fun `the week is always seven days long`() {
        assertEquals(7, Week.of(emptyList(), today).days.size)
    }

    @Test
    fun `it starts today and the first day says so`() {
        val days = Week.of(emptyList(), today).days
        assertEquals("Today", days[0].name)
        assertEquals("Tomorrow", days[1].name)
        assertTrue(days[0].isToday)
        assertFalse(days[1].isToday)
    }

    @Test
    fun `the days after tomorrow are named as weekdays`() {
        val days = Week.of(emptyList(), today).days
        assertEquals("Wednesday", days[2].name)
        assertEquals("Sunday", days[6].name)
    }

    @Test
    fun `a date inside the window lands on its own day`() {
        val w = Week.of(
            listOf(t("a", dues = listOf(Due("a1", "Episode 9", day = day(2027, 1, 7))))),
            today,
        )
        assertEquals(1, w.count)
        assertEquals(0, w.days[2].items.size)
        assertEquals("Episode 9", w.days[3].items.single().what)
    }

    @Test
    fun `a date just outside the window is not in it`() {
        val w = Week.of(
            listOf(t("a", dues = listOf(Due("a1", "Episode 9", day = day(2027, 1, 11))))),
            today,
        )
        assertTrue(w.isEmpty)
    }

    @Test
    fun `a date already past is not in it either`() {
        val w = Week.of(
            listOf(t("a", dues = listOf(Due("a1", "Episode 1", day = day(2027, 1, 3))))),
            today,
        )
        assertTrue(w.isEmpty)
    }

    @Test
    fun `a date with no day given is left out rather than put on today`() {
        val w = Week.of(listOf(t("a", dues = listOf(Due("a1", "Season 2", day = null)))), today)
        assertTrue(w.isEmpty)
    }

    @Test
    fun `nothing you have finished or dropped is on it`() {
        val due = listOf(Due("x", "Episode 9", day = day(2027, 1, 6)))
        val w = Week.of(
            listOf(
                t("done", status = Status.Watched, dues = due),
                t("gone", status = Status.Dropped, dues = due),
            ),
            today,
        )
        assertTrue(w.isEmpty)
    }

    @Test
    fun `two things on one day are ordered by name`() {
        val d = day(2027, 1, 6)
        val w = Week.of(
            listOf(
                t("Zebra", dues = listOf(Due("z", "Episode 2", day = d))),
                t("Arcane", dues = listOf(Due("a", "Episode 5", day = d))),
            ),
            today,
        )
        assertEquals(listOf("Arcane", "Zebra"), w.days[2].items.map { it.name })
    }

    @Test
    fun `an empty week says what the next dated thing is`() {
        val w = Week.of(
            listOf(t("a", dues = listOf(Due("a1", "Season 2", day = day(2027, 3, 1))))),
            today,
        )
        assertTrue(w.isEmpty)
        val next = w.next
        assertNotNull(next)
        assertEquals("a", next!!.name)
        assertEquals(56, next.away)
    }

    @Test
    fun `a week with something in it does not also point past itself`() {
        // Two lists competing for the same screen is how a calendar stops being one.
        val w = Week.of(
            listOf(
                t("a", dues = listOf(Due("a1", "Episode 9", day = day(2027, 1, 6)))),
                t("b", dues = listOf(Due("b1", "Season 2", day = day(2027, 3, 1)))),
            ),
            today,
        )
        assertFalse(w.isEmpty)
        // next is only ever read when the week is empty, but it should still be the one
        // beyond the window rather than something already shown above.
        assertEquals("b", w.next?.name)
    }

    @Test
    fun `nothing at all gives no next either`() {
        assertNull(Week.of(emptyList(), today).next)
    }

    @Test
    fun `a date that moved is marked as moved`() {
        val w = Week.of(
            listOf(
                t("a", dues = listOf(
                    Due("a1", "Episode 9", day = day(2027, 1, 6), movedFrom = day(2027, 1, 2)),
                )),
            ),
            today,
        )
        assertTrue(w.days[2].items.single().moved)
    }
}
