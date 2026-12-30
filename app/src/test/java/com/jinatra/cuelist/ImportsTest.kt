package com.jinatra.cuelist

import com.jinatra.cuelist.data.Imports
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reading somebody else's list.
 *
 * The fixtures are trimmed from real exports, with the awkward rows left in on purpose: a title
 * with a comma in it, a quoted field, an episode row, a game, a score of zero. Those are the
 * rows that decide whether an import is worth having, and none of them turn up in a happy-path
 * sample.
 */
class ImportsTest {

    /* ------------------------------------------------------- MyAnimeList */

    private val mal = """
        <?xml version="1.0" encoding="UTF-8" ?>
        <myanimelist>
          <myinfo><user_name>someone</user_name></myinfo>
          <anime>
            <series_animedb_id>52991</series_animedb_id>
            <series_title><![CDATA[Sousou no Frieren]]></series_title>
            <series_type>TV</series_type>
            <series_episodes>28</series_episodes>
            <my_watched_episodes>12</my_watched_episodes>
            <my_score>10</my_score>
            <my_status>Watching</my_status>
          </anime>
          <anime>
            <series_title><![CDATA[Kimi no Na wa.]]></series_title>
            <series_type>Movie</series_type>
            <series_episodes>1</series_episodes>
            <my_watched_episodes>1</my_watched_episodes>
            <my_score>9</my_score>
            <my_status>Completed</my_status>
          </anime>
          <anime>
            <series_title><![CDATA[Fullmetal Alchemist: Brotherhood]]></series_title>
            <series_type>TV</series_type>
            <series_episodes>64</series_episodes>
            <my_watched_episodes>0</my_watched_episodes>
            <my_score>0</my_score>
            <my_status>Plan to Watch</my_status>
          </anime>
          <anime>
            <series_title><![CDATA[Monogatari Series: Second Season]]></series_title>
            <series_type>TV</series_type>
            <series_episodes>26</series_episodes>
            <my_watched_episodes>9</my_watched_episodes>
            <my_score>7</my_score>
            <my_status>On-Hold</my_status>
          </anime>
          <anime>
            <series_title><![CDATA[Tokyo Ghoul &amp; friends]]></series_title>
            <series_type>TV</series_type>
            <series_episodes>12</series_episodes>
            <my_watched_episodes>3</my_watched_episodes>
            <my_score>4</my_score>
            <my_status>Dropped</my_status>
          </anime>
        </myanimelist>
    """.trimIndent()

    @Test
    fun `a MyAnimeList export is recognised as one`() {
        assertEquals(Imports.Format.Mal, Imports.parse(mal).format)
    }

    @Test
    fun `every anime in the export comes through`() {
        assertEquals(5, Imports.parse(mal).items.size)
    }

    @Test
    fun `a watching entry keeps its episode count and its progress`() {
        val t = Imports.parse(mal).items.first()
        assertEquals("Sousou no Frieren", t.name)
        assertEquals(Kind.Anime, t.kind)
        assertEquals(Status.Watching, t.status)
        assertEquals(28, t.episodes)
        assertEquals(12, t.seen)
    }

    @Test
    fun `an anime film is a film, not a one-episode series`() {
        val t = Imports.parse(mal).items[1]
        assertEquals(Kind.Film, t.kind)
        assertEquals(Status.Watched, t.status)
    }

    @Test
    fun `each MyAnimeList status becomes the matching one here`() {
        val byName = Imports.parse(mal).items.associateBy { it.name }
        assertEquals(Status.Wishlist, byName.getValue("Fullmetal Alchemist: Brotherhood").status)
        assertEquals(Status.OnHold, byName.getValue("Monogatari Series: Second Season").status)
        assertEquals(Status.Dropped, byName.getValue("Tokyo Ghoul & friends").status)
    }

    @Test
    fun `an escaped ampersand in a title is turned back into one`() {
        assertTrue(Imports.parse(mal).items.any { it.name == "Tokyo Ghoul & friends" })
    }

    @Test
    fun `a score out of ten becomes stars out of five`() {
        assertEquals(0, Imports.stars(0))
        assertEquals(1, Imports.stars(1))
        assertEquals(1, Imports.stars(2))
        assertEquals(3, Imports.stars(5))
        assertEquals(4, Imports.stars(8))
        assertEquals(5, Imports.stars(10))
    }

    @Test
    fun `an unscored entry is left unrated rather than given one star`() {
        val t = Imports.parse(mal).items.first { it.name.startsWith("Fullmetal") }
        assertEquals(0, t.rating)
    }

    /* -------------------------------------------------------------- IMDb */

    private val imdb = """
        Const,Your Rating,Date Rated,Title,Title Type,IMDb Rating,Runtime (mins),Year
        tt0903747,9,2024-01-05,Breaking Bad,tvSeries,9.5,49,2008
        tt1950186,8,2024-02-11,"Ford v Ferrari",tvMovie,8.1,152,2019
        tt15239678,,,Dune: Part Two,movie,8.5,166,2024
        tt0108052,10,2023-11-02,"Crouching Tiger, Hidden Dragon",movie,8.9,120,2000
        tt4158110,7,2024-03-01,Ozymandias,tvEpisode,10.0,48,2013
        tt0000001,,,Some Game,videoGame,7.0,0,2015
    """.trimIndent()

    @Test
    fun `an IMDb export is recognised by its header`() {
        assertEquals(Imports.Format.Imdb, Imports.parse(imdb).format)
    }

    @Test
    fun `the header row is not imported as a title`() {
        assertFalse(Imports.parse(imdb).items.any { it.name == "Title" })
    }

    @Test
    fun `a title with a comma in it survives the comma`() {
        assertTrue(Imports.parse(imdb).items.any { it.name == "Crouching Tiger, Hidden Dragon" })
    }

    @Test
    fun `an episode and a game are skipped and counted`() {
        val p = Imports.parse(imdb)
        assertFalse(p.items.any { it.name == "Ozymandias" })
        assertFalse(p.items.any { it.name == "Some Game" })
        assertEquals(2, p.skipped)
    }

    @Test
    fun `a rated title is taken as watched and an unrated one as a wish`() {
        val byName = Imports.parse(imdb).items.associateBy { it.name }
        assertEquals(Status.Watched, byName.getValue("Breaking Bad").status)
        assertEquals(5, byName.getValue("Breaking Bad").rating)
        assertEquals(Status.Wishlist, byName.getValue("Dune: Part Two").status)
        assertEquals(0, byName.getValue("Dune: Part Two").rating)
    }

    @Test
    fun `IMDb title types become the right kind`() {
        val byName = Imports.parse(imdb).items.associateBy { it.name }
        assertEquals(Kind.Series, byName.getValue("Breaking Bad").kind)
        assertEquals(Kind.Film, byName.getValue("Dune: Part Two").kind)
        assertEquals(Kind.Film, byName.getValue("Ford v Ferrari").kind)
    }

    /* ------------------------------------------------- everything else */

    @Test
    fun `one title per line is still one title per line`() {
        val p = Imports.parse("Severance\nFrieren\n\n  Arcane  ")
        assertEquals(Imports.Format.Lines, p.format)
        assertEquals(listOf("Severance", "Frieren", "Arcane"), p.items.map { it.name })
        assertTrue(p.items.all { it.status == Status.Wishlist })
    }

    @Test
    fun `a spreadsheet with a name column drops its header`() {
        val p = Imports.parse("Title,Year\nSeverance,2022\nArcane,2021")
        assertEquals(Imports.Format.Table, p.format)
        assertEquals(listOf("Severance", "Arcane"), p.items.map { it.name })
    }

    @Test
    fun `a quoted field holding a newline does not become two rows`() {
        val rows = Imports.rows("a,\"one\ntwo\",c\nd,e,f")
        assertEquals(2, rows.size)
        assertEquals("one\ntwo", rows[0][1])
    }

    @Test
    fun `a doubled quote inside a quoted field is one quote`() {
        // The row is:  x,"say ""hi"""
        val row = Imports.rows("x,\"say \"\"hi\"\"\"\n").first()
        assertEquals("say \"hi\"", row[1])
    }

    @Test
    fun `rubbish is an empty list rather than a crash`() {
        assertEquals(0, Imports.parse("").items.size)
        assertEquals(0, Imports.parse("<myanimelist></myanimelist>").items.size)
    }

    /* ------------------------------------------------- becoming a title */

    @Test
    fun `what you have watched is never more than what the import says exists`() {
        val t = Imports.Incoming("X", Kind.Anime, Status.Watching, episodes = 12, seen = 99)
            .toTitle(emptySet(), "note")
        assertEquals(12, t.episodes)
        assertEquals(12, t.seen)
    }

    @Test
    fun `aired is taken as what you have watched, never less`() {
        // Claiming fewer episodes exist than you have seen would put a negative number of
        // episodes on the road.
        val t = Imports.Incoming("X", Kind.Anime, Status.Watching, episodes = 28, seen = 12)
            .toTitle(emptySet(), "note")
        assertEquals(12, t.aired)
        assertEquals(0, t.ready)
    }

    @Test
    fun `an import with no episode count still has one episode`() {
        val t = Imports.Incoming("X", Kind.Film, Status.Wishlist, episodes = 0)
            .toTitle(emptySet(), "note")
        assertEquals(1, t.episodes)
    }
}
