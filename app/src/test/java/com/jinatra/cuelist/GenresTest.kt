package com.jinatra.cuelist

import com.jinatra.cuelist.data.Genres
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The genre vocabulary, which exists because two services name the same thing differently and
 * a filter row can only have one set of words.
 */
class GenresTest {

    @Test
    fun `tmdb film numbers become names`() {
        assertEquals(listOf("Action", "Comedy"), Genres.fromTmdb(listOf(35, 28), isFilm = true))
    }

    @Test
    fun `an unknown number is dropped rather than shown`() {
        assertEquals(listOf("Action"), Genres.fromTmdb(listOf(28, 999999), isFilm = true))
    }

    @Test
    fun `names come back in the offered order, whatever order they arrived in`() {
        val out = Genres.fromTmdb(listOf(37, 28, 27), isFilm = true)
        assertEquals(listOf("Action", "Horror", "Western"), out)
    }

    @Test
    fun `the same number can mean different things to film and television`() {
        // 10759 is television's "Action & Adventure" and means nothing to film.
        assertEquals(listOf("Action"), Genres.fromTmdb(listOf(10759), isFilm = false))
        assertTrue(Genres.fromTmdb(listOf(10759), isFilm = true).isEmpty())
    }

    @Test
    fun `television's compound names land on both halves`() {
        assertEquals(
            listOf("Action", "Adventure"),
            Genres.fromNames(listOf("Action & Adventure")),
        )
        assertEquals(
            listOf("Fantasy", "Science Fiction"),
            Genres.fromNames(listOf("Sci-Fi & Fantasy")),
        )
    }

    @Test
    fun `war and politics is war, and kids is family`() {
        assertEquals(listOf("Family", "War"), Genres.fromNames(listOf("Kids", "War & Politics")))
    }

    @Test
    fun `a name this app does not offer is dropped, not invented`() {
        assertTrue(Genres.fromNames(listOf("Ecchi", "Mecha", "Soap")).isEmpty())
    }

    @Test
    fun `anilist's own words are kept where they match, including its Sci-Fi`() {
        assertEquals(
            listOf("Action", "Science Fiction"),
            Genres.fromAniList(listOf("Sci-Fi", "Action", "Slice of Life")),
        )
    }

    @Test
    fun `no repeats when two sources say the same thing twice`() {
        assertEquals(listOf("Comedy"), Genres.fromNames(listOf("Comedy", "Comedy")))
        assertEquals(listOf("Comedy"), Genres.fromTmdb(listOf(35, 35), isFilm = true))
    }

    @Test
    fun `every offered genre can be asked of tmdb as a film`() {
        // The onboarding offers these words, so each has to map back to something discover
        // will accept, or picking it would quietly narrow the suggestions to nothing.
        Genres.offered.forEach { assertNotNull(it, Genres.filmId(it)) }
    }

    @Test
    fun `a genre television has no word for says so rather than guessing`() {
        // There is no Horror series genre at TMDB. Null is the honest answer: the suggestions
        // then come from films alone instead of silently substituting Drama.
        assertNull(Genres.tvId("Horror"))
        assertNotNull(Genres.tvId("Drama"))
    }
}
