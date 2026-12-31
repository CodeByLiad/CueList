package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Due
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.data.WidgetView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The widget.
 *
 * It is read from across the room, so its wording has less room to be wrong than anything in
 * the app: one figure, one phrase, three lines. These pin all five of the states it can be in,
 * the empty one included, because an empty widget is the state most likely to ship broken.
 */
class WidgetTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun t(
        id: String, episodes: Int = 10, aired: Int = 0, seen: Int = 0,
        kind: Kind = Kind.Series, status: Status = Status.Watching,
        dues: List<Due> = emptyList(),
    ) = Title(
        id = id, name = id, kind = kind, art = art, status = status,
        episodes = episodes, aired = aired, seen = seen, dues = dues,
    )

    private fun lib(vararg titles: Title) = Library(titles = titles.toList(), events = emptyList())

    @Test
    fun `an empty library says so instead of showing a zero`() {
        val v = WidgetView.of(lib(), today)
        assertEquals("", v.headline)
        assertEquals("Nothing waiting", v.sub)
        assertTrue(v.isEmpty)
    }

    @Test
    fun `episodes you can watch are the figure`() {
        val v = WidgetView.of(lib(t("a", aired = 3, seen = 1), t("b", aired = 5, seen = 5)), today)
        assertEquals("2", v.headline)
        assertEquals("ready to watch", v.sub)
    }

    @Test
    fun `with nothing ready it counts down to the next date instead`() {
        val v = WidgetView.of(
            lib(t("a", dues = listOf(Due("a1", "Episode 9", day = day(2027, 1, 7))))),
            today,
        )
        assertEquals("3", v.headline)
        assertEquals("days to go", v.sub)
    }

    @Test
    fun `one day away is a day, not days`() {
        val v = WidgetView.of(
            lib(t("a", dues = listOf(Due("a1", "Episode 9", day = day(2027, 1, 5))))),
            today,
        )
        assertEquals("1", v.headline)
        assertEquals("day to go", v.sub)
    }

    @Test
    fun `what is out comes before what is dated`() {
        val v = WidgetView.of(
            lib(
                t("dated", dues = listOf(Due("d", "Episode 9", day = day(2027, 1, 5)))),
                t("ready", aired = 2, seen = 0),
            ),
            today,
        )
        assertEquals("ready", v.lines.first().name)
    }

    @Test
    fun `a ready line says how many episodes`() {
        val v = WidgetView.of(lib(t("a", aired = 3, seen = 1)), today)
        assertEquals("2 episodes ready", v.lines.single().what)
    }

    @Test
    fun `one episode is singular`() {
        val v = WidgetView.of(lib(t("a", aired = 1, seen = 0)), today)
        assertEquals("1 episode ready", v.lines.single().what)
    }

    @Test
    fun `a film ready to watch says it is out, not that there is one of it`() {
        val v = WidgetView.of(lib(t("a", kind = Kind.Film, episodes = 1, aired = 1)), today)
        assertEquals("Out now", v.lines.single().what)
    }

    @Test
    fun `a film is still one of the things the headline counts`() {
        val v = WidgetView.of(
            lib(t("a", kind = Kind.Film, episodes = 1, aired = 1), t("b", aired = 3, seen = 0)),
            today,
        )
        assertEquals("4", v.headline)
        assertEquals("ready to watch", v.sub)
    }

    @Test
    fun `a dated line says when in words someone can read at a glance`() {
        val v = WidgetView.of(
            lib(
                t("a", dues = listOf(Due("a1", "Episode 9", day = day(2027, 1, 4)))),
                t("b", dues = listOf(Due("b1", "Episode 2", day = day(2027, 1, 5)))),
                t("c", dues = listOf(Due("c1", "Season 2", day = day(2027, 1, 9)))),
            ),
            today,
        )
        assertEquals(listOf("Episode 9 \u00b7 today", "Episode 2 \u00b7 tomorrow", "Season 2 \u00b7 in 5 days"),
            v.lines.map { it.what })
    }

    @Test
    fun `it never shows more than three lines`() {
        val many = (1..9).map { t("t$it", aired = 1) }
        assertEquals(3, WidgetView.of(Library(titles = many, events = emptyList()), today).lines.size)
    }

    @Test
    fun `a title with no date at all is not on it`() {
        // Undated things fill the widget with rows that answer nothing.
        val v = WidgetView.of(lib(t("a", dues = listOf(Due("a1", "Season 2", day = null)))), today)
        assertTrue(v.isEmpty)
    }

    @Test
    fun `something you finished or dropped is not on it`() {
        val v = WidgetView.of(
            lib(
                t("done", aired = 5, seen = 5, status = Status.Watched),
                t("gone", aired = 5, seen = 0, status = Status.Dropped),
            ),
            today,
        )
        assertTrue(v.isEmpty)
    }

    @Test
    fun `one title never takes two of the three lines`() {
        // A series with an episode waiting and its next one dated is two stops on the road.
        // On a widget that is the same name twice and one fewer thing you learn.
        val v = WidgetView.of(
            lib(
                t("a", aired = 1, dues = listOf(Due("a1", "Episode 9", day = day(2027, 1, 8)))),
                t("b", aired = 1),
            ),
            today,
        )
        assertEquals(listOf("a", "b"), v.lines.map { it.name })
    }

    @Test
    fun `when a title is both out and dated, the one you can watch now wins`() {
        val v = WidgetView.of(
            lib(t("a", aired = 2, dues = listOf(Due("a1", "Episode 9", day = day(2027, 1, 8))))),
            today,
        )
        assertEquals("2 episodes ready", v.lines.single().what)
    }

    @Test
    fun `every line carries the id its tap should open`() {
        val v = WidgetView.of(lib(t("a", aired = 1)), today)
        assertEquals("a", v.lines.single().titleId)
    }
}
