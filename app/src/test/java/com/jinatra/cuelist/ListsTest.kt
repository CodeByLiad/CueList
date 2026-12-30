package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Sync
import com.jinatra.cuelist.data.Title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lists of your own.
 *
 * There is no store of lists anywhere: a list exists exactly as long as some title names it.
 * That is what these tests are mostly about — making the last title leave a list has to take
 * the list with it, and nothing may be left behind pointing at a name nothing holds.
 */
class ListsTest {

    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)
    private fun t(id: String, lists: List<String> = emptyList()) = Title(
        id = id, name = id, kind = Kind.Series, art = art, status = Status.Watching,
        episodes = 10, lists = lists,
    )

    private val lib = Library(titles = listOf(t("a"), t("b"), t("c")), events = emptyList())

    @Test
    fun `a title starts on no lists`() {
        assertTrue(lib.titles.all { it.lists.isEmpty() })
        assertTrue(lib.lists().isEmpty())
    }

    @Test
    fun `naming a list makes it`() {
        val next = lib.addToList("a", "Rewatch")
        assertEquals(listOf("Rewatch" to 1), next.lists())
        assertEquals(listOf("a"), next.inList("Rewatch").map { it.id })
    }

    @Test
    fun `a second title joins the list rather than making another`() {
        val next = lib.addToList("a", "Rewatch").addToList("b", "Rewatch")
        assertEquals(listOf("Rewatch" to 2), next.lists())
    }

    @Test
    fun `a different spelling of the same name is the same list`() {
        val next = lib.addToList("a", "Rewatch").addToList("b", "rewatch")
        assertEquals(1, next.lists().size)
        // The spelling you used first is the one that is kept.
        assertEquals("Rewatch", next.lists().single().first)
        assertEquals(2, next.lists().single().second)
    }

    @Test
    fun `adding the same title twice does not put it on twice`() {
        val next = lib.addToList("a", "Rewatch").addToList("a", "Rewatch")
        assertEquals(listOf("Rewatch"), next.byId("a")!!.lists)
    }

    @Test
    fun `a title can be on several lists at once`() {
        val next = lib.addToList("a", "Rewatch").addToList("a", "With my sister")
        assertEquals(2, next.byId("a")!!.lists.size)
        assertEquals(2, next.lists().size)
    }

    @Test
    fun `a list of your own does not touch the status`() {
        val next = lib.addToList("a", "Rewatch")
        assertEquals(Status.Watching, next.byId("a")!!.status)
    }

    @Test
    fun `the last title leaving a list takes the list with it`() {
        val next = lib.addToList("a", "Rewatch").removeFromList("a", "Rewatch")
        assertTrue(next.lists().isEmpty())
    }

    @Test
    fun `deleting a list leaves every title where it was`() {
        val next = lib.addToList("a", "Rewatch").addToList("b", "Rewatch").deleteList("Rewatch")
        assertTrue(next.lists().isEmpty())
        assertEquals(3, next.titles.size)
        assertEquals(Status.Watching, next.byId("a")!!.status)
    }

    @Test
    fun `renaming a list renames it everywhere at once`() {
        val next = lib.addToList("a", "Rewatch").addToList("b", "Rewatch")
            .renameList("Rewatch", "Comfort watches")
        assertEquals(listOf("Comfort watches" to 2), next.lists())
    }

    @Test
    fun `renaming onto a name that exists merges the two`() {
        val next = lib.addToList("a", "Rewatch").addToList("a", "Later")
            .renameList("Later", "Rewatch")
        assertEquals(listOf("Rewatch"), next.byId("a")!!.lists)
    }

    @Test
    fun `a name that is only spaces makes nothing`() {
        assertTrue(lib.addToList("a", "   ").lists().isEmpty())
        assertTrue(lib.addToList("a", "").lists().isEmpty())
    }

    @Test
    fun `a name is tidied rather than taken as typed`() {
        assertEquals("With my sister", Library.cleanListName("  With   my  sister  "))
    }

    @Test
    fun `a very long name is cut to something a chip can hold`() {
        val long = "a".repeat(100)
        assertEquals(Library.LIST_NAME_MAX, Library.cleanListName(long).length)
    }

    @Test
    fun `lists are listed in name order whatever order they were made in`() {
        val next = lib.addToList("a", "Zebra").addToList("b", "arcane").addToList("c", "Monday")
        assertEquals(listOf("arcane", "Monday", "Zebra"), next.lists().map { it.first })
    }

    @Test
    fun `naming a list on a title that is not there changes nothing`() {
        assertEquals(lib, lib.addToList("nope", "Rewatch"))
    }

    @Test
    fun `putting a title on a list is something the backup has to notice`() {
        // Without this the fingerprint would match and Back up would say there was nothing to
        // send, which is the quietest kind of data loss.
        val before = Sync.fingerprint(lib)
        val after = Sync.fingerprint(lib.addToList("a", "Rewatch"))
        assertNotEquals(before, after)
    }

    @Test
    fun `the order you added lists in does not change the fingerprint`() {
        val one = lib.addToList("a", "Rewatch").addToList("a", "Later")
        val two = lib.addToList("a", "Later").addToList("a", "Rewatch")
        assertEquals(Sync.fingerprint(one), Sync.fingerprint(two))
    }
}
