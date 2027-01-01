package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.data.adult
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two rules that decide what a pasted list turns into.
 *
 * Both are the kind that look obviously right and are wrong at one edge: a name match loose
 * enough to pick the wrong film, and a certificate list that misses the one system somebody's
 * catalogue actually answers with.
 */
class MatchTest {

    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun rated(c: String) = Title(
        id = "a", name = "A", kind = Kind.Film, art = art, status = Status.Wishlist,
        episodes = 1, certificate = c,
    )

    @Test
    fun `a name matches past case, punctuation and spacing`() {
        assertTrue(Lookup.sameName("Blade Runner 2049", "blade runner 2049"))
        assertTrue(Lookup.sameName("Spider-Man: No Way Home", "Spider Man  No Way Home"))
        assertTrue(Lookup.sameName("WALL\u00b7E", "Wall E"))
    }

    @Test
    fun `an article is part of the title, because sometimes it is the whole difference`() {
        assertTrue(Lookup.sameName("the batman", "The Batman"))
        // Heat (1995) and The Heat (2013) are two films. Ignoring the article to let a list
        // saying "Matrix" find "The Matrix" would also put one of these on the other.
        assertFalse(Lookup.sameName("Heat", "The Heat"))
        assertFalse(Lookup.sameName("The Matrix", "Matrix"))
    }

    @Test
    fun `a different title is still a different title`() {
        // The case the loose match would get wrong, and the reason the rule is this strict:
        // a list of someone's own films is full of names no catalogue has.
        assertFalse(Lookup.sameName("Dune", "Dune: Part Two"))
        assertFalse(Lookup.sameName("Avatar", "Avatar: The Way of Water"))
    }

    @Test
    fun `adults only covers the systems the catalogues answer with`() {
        listOf("R", "NC-17", "TV-MA", "18", "A", "R18+", "MA15+").forEach {
            assertTrue(it, rated(it).adult)
        }
    }

    @Test
    fun `a certificate that is not adults only, or missing, is not a claim that it is`() {
        listOf("PG-13", "PG", "U", "TV-14", "15", "").forEach {
            assertFalse(it.ifBlank { "(blank)" }, rated(it).adult)
        }
    }

    @Test
    fun `the certificate is read however it was written`() {
        assertTrue(rated(" tv-ma ").adult)
        assertTrue(rated("r").adult)
    }
}

/**
 * What a library saved by an older build turns into when this one opens it.
 *
 * [Title.looked] decides whether the sweep that fills in posters asks a catalogue about a
 * name again. Every title already on somebody's phone was saved before the field existed, so
 * the answer to "has this been looked up" has to be no for all of them, or the one sweep that
 * would rescue a pasted list skips the whole list on its first run.
 */
class LookedTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun `a title saved before the field existed has not been looked up`() {
        val old = """{"id":"a","name":"Balti","kind":"Film","art":{"tint":0,"shape":0,""" +
            """"accent":0,"motif":"Split"},"status":"Wishlist"}"""
        val t = json.decodeFromString<Title>(old)
        assertFalse(t.looked)
        assertEquals("Balti", t.name)
    }

    @Test
    fun `a title carries the mark back out again`() {
        val t = Title(
            "a", "Balti", Kind.Film,
            Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split),
            Status.Wishlist,
        )
        assertFalse(t.looked)
        val back = json.decodeFromString<Title>(json.encodeToString(t.copy(looked = true)))
        assertTrue(back.looked)
    }
}
