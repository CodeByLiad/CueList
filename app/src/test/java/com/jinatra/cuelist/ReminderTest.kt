package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.data.Due
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Reminders
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * What would ring, and what would not. The scheduling itself needs a device, but the decision
 * about which dates deserve an alarm is ordinary logic and is pinned here, because the screen
 * promises "Remind me the day before" and a promise that quietly rings for a dropped show, or
 * for a date already past, is worse than no promise.
 */
class ReminderTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()

    private fun title(
        id: String, remind: Boolean, status: Status = Status.Watching, dues: List<Due>,
    ) = Title(
        id = id, name = id, kind = Kind.Series, art = art, status = status,
        episodes = 10, aired = 5, seen = 5, remind = remind, dues = dues,
    )

    private fun lib(vararg t: Title) = Library(titles = t.toList())

    @Test
    fun `nothing rings until a title asks for it`() {
        val l = lib(title("a", remind = false, dues = listOf(Due("d", "Ep 2", day = day(2027, 1, 20)))))
        assertTrue(Reminders.due(l, on = true, today = today).isEmpty())
    }

    @Test
    fun `the master switch silences everything at once`() {
        val l = lib(title("a", remind = true, dues = listOf(Due("d", "Ep 2", day = day(2027, 1, 20)))))
        assertEquals(1, Reminders.due(l, on = true, today = today).size)
        assertTrue(Reminders.due(l, on = false, today = today).isEmpty())
    }

    @Test
    fun `a date with no day cannot ring`() {
        val l = lib(title("a", remind = true, dues = listOf(Due("d", "Season 3", day = null))))
        assertTrue(Reminders.due(l, on = true, today = today).isEmpty())
    }

    @Test
    fun `a date whose eve has passed is not set again`() {
        val l = lib(
            title("a", remind = true, dues = listOf(
                Due("past", "Ep 1", day = day(2027, 1, 3)),   // eve was the 2nd
                Due("today", "Ep 2", day = day(2027, 1, 5)),  // eve is today, still fine
                Due("soon", "Ep 3", day = day(2027, 1, 20)),
            ))
        )
        assertEquals(listOf("today", "soon"), Reminders.due(l, true, today).map { it.second.id })
    }

    @Test
    fun `a dropped title stops ringing`() {
        val dues = listOf(Due("d", "Ep 2", day = day(2027, 1, 20)))
        assertTrue(Reminders.due(lib(title("a", true, Status.Dropped, dues)), true, today).isEmpty())
        assertEquals(1, Reminders.due(lib(title("a", true, Status.Watching, dues)), true, today).size)
    }

    @Test
    fun `every dated episode of a title gets its own alarm`() {
        val l = lib(title("a", remind = true, dues = listOf(
            Due("e9", "Ep 9", day = day(2027, 1, 7)),
            Due("e10", "Ep 10", day = day(2027, 1, 14)),
        )))
        assertEquals(2, Reminders.due(l, true, today).size)
    }

    @Test
    fun `the seed asks for no reminders, so a new install is silent`() {
        assertTrue(Reminders.due(Library(), on = true, today = today).isEmpty())
    }

    @Test
    fun `a title you have watched does not ring`() {
        // The alarm outlived the reason for it: a watched film kept its reminder armed for a
        // release that, as far as the user is concerned, has already happened.
        val lib = Library(titles = Catalog.seed).setRemind("severance", true)
        val before = Reminders.due(lib, on = true, today = today)
        assertTrue("nothing was scheduled, so this proves nothing", before.isNotEmpty())

        val done = lib.setStatus("severance", Status.Watched)
        assertTrue(Reminders.due(done, on = true, today = today).none { it.first.id == "severance" })
    }
}
