package com.jinatra.cuelist

import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.data.Credit
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Motif
import com.jinatra.cuelist.data.Road
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Due
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Posters
import com.jinatra.cuelist.data.Stub
import com.jinatra.cuelist.data.Title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Marking an episode is the one thing people do in CueList more than anything else, so what it
 * does to progress, to status and to the year's count is pinned here rather than left to the
 * screen that calls it.
 */
class LibraryTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun lib(vararg titles: Title) = Library(titles = titles.toList())

    private fun series(
        id: String = "x", episodes: Int = 10, aired: Int = 10, seen: Int = 0,
        status: Status = Status.Watching, where: String = "", rating: Int = 0,
    ) = Title(
        id = id, name = id, kind = Kind.Series, art = art, status = status,
        episodes = episodes, aired = aired, seen = seen, where = where, rating = rating,
    )

    private fun film(id: String = "f", seen: Int = 0, status: Status = Status.Wishlist) =
        Title(id = id, name = id, kind = Kind.Film, art = art, status = status,
            episodes = 1, aired = 1, seen = seen)

    /* ------------------------------------------------------------- marking */

    @Test
    fun `marking an episode marks everything up to it`() {
        val after = lib(series(seen = 2)).setSeen("x", 5, today)
        assertEquals(5, after.byId("x")!!.seen)
    }

    @Test
    fun `tapping the last episode you watched takes the mark back`() {
        val after = lib(series(seen = 5)).setSeen("x", 5, today)
        assertEquals(4, after.byId("x")!!.seen)
    }

    @Test
    fun `taking a mark back is not an evening's watching`() {
        val forward = lib(series(seen = 4)).setSeen("x", 5, today)
        assertEquals(1, forward.events.size)
        val back = forward.setSeen("x", 5, today)
        assertEquals("a correction records nothing", 1, back.events.size)
    }

    @Test
    fun `a jump forward records every episode it covered`() {
        val after = lib(series(seen = 2)).setSeen("x", 7, today)
        assertEquals(5, after.events.single().episodes)
    }

    @Test
    fun `marking cannot run past the end or below zero`() {
        assertEquals(10, lib(series(seen = 0)).setSeen("x", 99, today).byId("x")!!.seen)
        assertEquals(0, lib(series(seen = 0)).setSeen("x", 0, today).byId("x")!!.seen)
    }

    /* -------------------------------------------------------------- status */

    @Test
    fun `starting something on the wishlist makes it something you are watching`() {
        val after = lib(series(seen = 0, status = Status.Wishlist)).setSeen("x", 1, today)
        assertEquals(Status.Watching, after.byId("x")!!.status)
    }

    @Test
    fun `finishing the last episode marks it watched`() {
        val after = lib(series(episodes = 3, aired = 3, seen = 2)).setSeen("x", 3, today)
        assertEquals(Status.Watched, after.byId("x")!!.status)
    }

    @Test
    fun `unmarking back to nothing returns it to the wishlist`() {
        val after = lib(series(episodes = 3, aired = 3, seen = 1)).setSeen("x", 1, today)
        assertEquals(0, after.byId("x")!!.seen)
        assertEquals(Status.Wishlist, after.byId("x")!!.status)
    }

    @Test
    fun `a dropped title stays dropped even when you finish it`() {
        val after = lib(series(episodes = 3, aired = 3, seen = 2, status = Status.Dropped))
            .setSeen("x", 3, today)
        assertEquals(Status.Dropped, after.byId("x")!!.status)
    }

    @Test
    fun `marking a title watched fills in the episodes`() {
        val after = lib(series(episodes = 8, seen = 2)).setStatus("x", Status.Watched)
        assertEquals(8, after.byId("x")!!.seen)
    }

    @Test
    fun `dropping a title leaves your progress alone`() {
        val after = lib(series(episodes = 8, seen = 3)).setStatus("x", Status.Dropped)
        assertEquals(3, after.byId("x")!!.seen)
    }

    @Test
    fun `a film is seen or not seen`() {
        val once = lib(film()).toggleFilm("f", today)
        assertEquals(1, once.byId("f")!!.seen)
        assertEquals(Status.Watched, once.byId("f")!!.status)
        val twice = once.toggleFilm("f", today)
        assertEquals(0, twice.byId("f")!!.seen)
    }

    /* -------------------------------------------------------------- rating */

    @Test
    fun `tapping the star you already gave clears the rating`() {
        val rated = lib(series(rating = 0)).setRating("x", 4)
        assertEquals(4, rated.byId("x")!!.rating)
        assertEquals(0, rated.setRating("x", 4).byId("x")!!.rating)
        assertEquals(2, rated.setRating("x", 2).byId("x")!!.rating)
    }

    /* ------------------------------------------------------------ the list */

    @Test
    fun `removing a title takes its history with it`() {
        val before = lib(series("a"), series("b")).setSeen("a", 3, today)
        val after = before.remove("a")
        assertNull(after.byId("a"))
        assertTrue(after.events.none { it.titleId == "a" })
        assertEquals(1, after.titles.size)
    }

    @Test
    fun `search matches the name and ignores case`() {
        val l = lib(series("severance"), series("frieren"))
        assertEquals(listOf("severance"), l.search("SEV").map { it.name })
        assertTrue(l.search("zzz").isEmpty())
    }

    @Test
    fun `an empty search offers what is dated or waiting, not everything`() {
        val l = lib(
            series("waiting", aired = 5, seen = 2),
            series("finished", episodes = 5, aired = 5, seen = 5, status = Status.Watched),
        )
        assertEquals(listOf("waiting"), l.search("  ").map { it.name })
    }

    /* ------------------------------------------------------------- the year */

    @Test
    fun `the year counts episodes and films apart`() {
        val l = lib(
            series("a", episodes = 10, aired = 10, seen = 6),
            film("f", seen = 1, status = Status.Watched),
        )
        val s = l.stats(today)
        assertEquals(6, s.episodes)
        assertEquals(1, s.films)
    }

    @Test
    fun `months are empty until something is marked, and are never invented`() {
        val l = lib(series("a", seen = 6))
        assertTrue("seeded progress is not viewing history", l.stats(today).months.isEmpty())
        val after = l.setSeen("a", 7, today)
        assertEquals(listOf("January" to 1), after.stats(today).months)
    }

    @Test
    fun `where you watched counts only what you have actually watched`() {
        val l = lib(
            series("a", seen = 4, where = "Netflix"),
            series("b", seen = 0, where = "Netflix"),
            series("c", seen = 2, where = ""),
        )
        assertEquals(listOf("Netflix" to 4), l.stats(today).services)
    }

    @Test
    fun `hours come from a stated rate, not from nowhere`() {
        val l = lib(series("a", seen = 10))
        assertEquals(10 * Library.EPISODE_MINUTES / 60, l.stats(today).hours)
    }

    /* ------------------------------------------------------------ catalogue */

    @Test
    fun `an added title never takes an id that is in use`() {
        val taken = setOf("severance", "severance-2")
        assertEquals("severance-3", Catalog.idFor("Severance", taken))
        assertEquals("dune-part-two", Catalog.idFor("Dune: Part Two", emptySet()))
    }

    @Test
    fun `a title with no name still gets a usable id`() {
        assertEquals("title", Catalog.idFor("!!!", emptySet()))
    }

    @Test
    fun `artwork for a name is the same on every device and every reinstall`() {
        assertEquals(Catalog.artFor("Blue Eye Samurai"), Catalog.artFor("Blue Eye Samurai"))
        assertNotEquals(Catalog.artFor("Aaa"), Catalog.artFor("Aab"))
    }

    @Test
    fun `the seed fills the road, and puts each title on it once`() {
        val stops = Library(titles = Catalog.seed).road(LocalDate.of(2026, 12, 29))
        assertTrue("something to watch now", stops.any { it.band.name == "Ready" })
        assertTrue("something dated", stops.any { it.band.name == "Coming" })
        // The Undated band is not asserted here any more. Vinland Saga carries the seed's
        // only undated announcement and it also has episodes waiting, so it is one stop in
        // Ready -- which is the rule, not a gap in the seed. RoadTest pins the band itself.
        assertEquals(stops.size, stops.map { it.titleId }.distinct().size)
        assertTrue("every unfinished title is on it", Catalog.seed.none { !it.isDone } ||
            stops.map { it.titleId }.toSet() == Catalog.seed.filter { !it.isDone }.map { it.id }.toSet())
    }

    @Test
    fun `nothing in the seed is both finished and still waiting for you`() {
        assertFalse(Catalog.seed.any { it.finished && it.ready > 0 })
    }
}

/**
 * The ticket's wording. The counts on it are things finished, not episodes, and the one real
 * judgement -- which kinds always get a line and which have to earn one -- is pinned here.
 */
class StubTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun title(id: String, kind: Kind, episodes: Int, seen: Int,
                      status: Status = Status.Watching) =
        Title(id = id, name = id, kind = kind, art = art, status = status,
            episodes = episodes, aired = episodes, seen = seen)

    private fun lib(vararg t: Title) = Library(titles = t.toList())

    private fun rows(l: Library) = Stub.rows(l.stats(today)).toMap()
    private fun labels(l: Library) = Stub.rows(l.stats(today)).map { it.first }

    @Test
    fun `anime, series and films always have a line, in that order`() {
        assertEquals(
            listOf("ANIME", "SERIES", "FILMS", "HOURS, ROUGHLY"),
            labels(lib(title("a", Kind.Series, 8, 8))),
        )
    }

    @Test
    fun `the last line is the hours, whether or not they are hedged`() {
        val guessed = labels(lib(title("a", Kind.Series, 8, 8))).last()
        val counted = labels(lib(title("a", Kind.Series, 8, 8).copy(runtime = 44))).last()
        assertEquals("HOURS, ROUGHLY", guessed)
        assertEquals("HOURS", counted)
    }

    @Test
    fun `cartoons and web series earn their line by being watched`() {
        val without = lib(title("a", Kind.Series, 8, 8))
        assertFalse("CARTOONS" in labels(without))
        val with = lib(title("a", Kind.Series, 8, 8), title("c", Kind.Cartoon, 5, 5))
        assertEquals(
            listOf("ANIME", "SERIES", "CARTOONS", "FILMS", "HOURS, ROUGHLY"),
            labels(with),
        )
    }

    @Test
    fun `the counts are things finished, not episodes`() {
        // Forty episodes watched across two shows, neither of them finished.
        val l = lib(title("a", Kind.Series, 30, 20), title("b", Kind.Anime, 30, 20))
        assertEquals("0", rows(l)["SERIES"])
        assertEquals("0", rows(l)["ANIME"])
        assertEquals("40", "${l.stats(today).episodes}")
    }

    @Test
    fun `finishing one counts it once`() {
        val l = lib(title("a", Kind.Anime, 12, 12), title("b", Kind.Anime, 12, 3))
        assertEquals("1", rows(l)["ANIME"])
    }

    @Test
    fun `a dropped title is not finished however far you got`() {
        val l = lib(title("a", Kind.Series, 8, 8, status = Status.Dropped))
        assertEquals("0", rows(l)["SERIES"])
    }

    @Test
    fun `an empty year shows dashes rather than zeroes`() {
        val l = lib(title("a", Kind.Series, 8, 0))
        assertFalse(Stub.used(l.stats(today)))
        assertEquals("\u2014", rows(l)["SERIES"])
        // An empty year hedges about nothing, because it has guessed at nothing: the last
        // line is "HOURS", not "HOURS, ROUGHLY", and its figure is a dash either way.
        assertEquals(listOf("ANIME", "SERIES", "FILMS", "HOURS"), labels(l))
        assertEquals("\u2014", rows(l)["HOURS"])
        assertEquals("NO BEST MONTH \u00b7 NOWHERE YET", Stub.fine(l.stats(today)))
    }

    @Test
    fun `anime is not charged a drama's running time`() {
        val anime = lib(title("a", Kind.Anime, 50, 50)).stats(today)
        val drama = lib(title("a", Kind.Series, 50, 50)).stats(today)
        assertEquals(50 * Library.ANIME_MINUTES / 60, anime.hours)
        assertEquals(50 * Library.EPISODE_MINUTES / 60, drama.hours)
        assertTrue("a drama hour should outweigh an anime one", drama.hours > anime.hours)
    }

    @Test
    fun `a film is charged a film's running time`() {
        val l = lib(title("f", Kind.Film, 1, 1, status = Status.Watched))
        assertEquals(Library.FILM_MINUTES / 60, l.stats(today).hours)
        assertEquals("1", rows(l)["FILMS"])
    }
}

/**
 * Where the hours come from. A real running time when a service gave one, a rate per kind
 * when nobody did, and the word "roughly" only while something is still being guessed at.
 */
class RuntimeTest {

    private val today: LocalDate = LocalDate.of(2027, 1, 4)
    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    private fun title(kind: Kind, seen: Int, runtime: Int = 0, episodes: Int = 50) =
        Title(id = "t$kind$runtime", name = "t", kind = kind, art = art,
            status = Status.Watching, episodes = episodes, aired = episodes,
            seen = seen, runtime = runtime)

    private fun lib(vararg t: Title) = Library(titles = t.toList())

    @Test
    fun `a stated running time is used instead of the rate`() {
        val said = lib(title(Kind.Series, seen = 10, runtime = 55))
        assertEquals(10 * 55 / 60, said.stats(today).hours)
        val silent = lib(title(Kind.Series, seen = 10))
        assertEquals(10 * Library.EPISODE_MINUTES / 60, silent.stats(today).hours)
    }

    @Test
    fun `a title nobody could be asked about still falls back to its kind`() {
        val byHand = title(Kind.Anime, seen = 20)
        assertEquals(Library.ANIME_MINUTES, Library.minutesEach(byHand))
        assertEquals(30, Library.minutesEach(byHand.copy(runtime = 30)))
    }

    @Test
    fun `a film's runtime is the whole film, not an episode of it`() {
        val l = lib(title(Kind.Film, seen = 1, runtime = 181, episodes = 1))
        assertEquals(3, l.stats(today).hours)
    }

    @Test
    fun `the figure stops being rough once nothing is guessed at`() {
        assertTrue(lib(title(Kind.Series, seen = 5, runtime = 44)).stats(today).measured)
        assertFalse(lib(title(Kind.Series, seen = 5)).stats(today).measured)
    }

    @Test
    fun `a title you have not watched cannot make the figure rough`() {
        // Nothing of it counted towards the hours, so its missing runtime is not a guess.
        val l = lib(
            title(Kind.Series, seen = 5, runtime = 44),
            title(Kind.Film, seen = 0, runtime = 0, episodes = 1),
        )
        assertTrue(l.stats(today).measured)
    }

    @Test
    fun `the stub says roughly only while something is guessed at`() {
        val rough = Stub.rows(lib(title(Kind.Series, seen = 5)).stats(today)).map { it.first }
        assertTrue("HOURS, ROUGHLY" in rough)
        val counted = Stub.rows(
            lib(title(Kind.Series, seen = 5, runtime = 44)).stats(today)
        ).map { it.first }
        assertTrue("HOURS" in counted)
        assertFalse("HOURS, ROUGHLY" in counted)
    }

    @Test
    fun `a mix of stated and guessed adds both up and still says roughly`() {
        val l = lib(
            title(Kind.Anime, seen = 10, runtime = 24),
            title(Kind.Series, seen = 10),
        )
        assertEquals((10 * 24 + 10 * Library.EPISODE_MINUTES) / 60, l.stats(today).hours)
        assertFalse(l.stats(today).measured)
    }
}

/** What the services say about how long a thing runs, and what is done with silence. */
class LookupRuntimeTest {

    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)

    @Test
    fun `anilist duration is one episode`() {
        val one = Lookup.parseAniList(
            """{"data":{"Page":{"media":[{"id":1,"episodes":12,"duration":24,
               "format":"TV","title":{"romaji":"A"},"startDate":{"year":2020}}]}}}"""
        ).single()
        assertEquals(24, one.runtime)
    }

    @Test
    fun `an anime with no duration said carries none`() {
        val one = Lookup.parseAniList(
            """{"data":{"Page":{"media":[{"id":1,"episodes":12,"format":"TV",
               "title":{"romaji":"A"},"startDate":{"year":2020}}]}}}"""
        ).single()
        assertEquals(0, one.runtime)
    }

    private fun bare(kind: Kind) =
        Lookup.Found(Lookup.Source.Tmdb, "tv/1", "A", kind, null, null)

    @Test
    fun `a tmdb series prefers the episode that actually aired`() {
        val f = Lookup.parseTmdbDetail(
            bare(Kind.Series),
            """{"number_of_episodes":10,"episode_run_time":[60],
               "last_episode_to_air":{"episode_number":4,"runtime":52}}"""
        )
        assertEquals(52, f.runtime)
    }

    @Test
    fun `a tmdb series falls back to its slot length`() {
        val f = Lookup.parseTmdbDetail(
            bare(Kind.Series),
            """{"number_of_episodes":10,"episode_run_time":[45],
               "last_episode_to_air":{"episode_number":4}}"""
        )
        assertEquals(45, f.runtime)
    }

    @Test
    fun `a tmdb series that says nothing about length carries none`() {
        val f = Lookup.parseTmdbDetail(
            bare(Kind.Series),
            """{"number_of_episodes":10,"episode_run_time":[]}"""
        )
        assertEquals(0, f.runtime)
    }

    @Test
    fun `a film detail reads its runtime and its real date`() {
        val found = Lookup.Found(
            Lookup.Source.Tmdb, "movie/1", "A", Kind.Film, null, null,
            dues = listOf(Due(id = "release", label = "Out", day = 100L)),
        )
        val f = Lookup.parseTmdbFilm(found, """{"runtime":181,"release_date":"2024-03-01"}""")
        assertEquals(181, f.runtime)
        assertEquals(LocalDate.of(2024, 3, 1).toEpochDay(), f.dues.single().day)
    }

    @Test
    fun `a film detail that gives no date keeps the one search found`() {
        val found = Lookup.Found(
            Lookup.Source.Tmdb, "movie/1", "A", Kind.Film, null, null,
            dues = listOf(Due(id = "release", label = "Out", day = 100L)),
        )
        val f = Lookup.parseTmdbFilm(found, """{"runtime":120}""")
        assertEquals(100L, f.dues.single().day)
    }

    @Test
    fun `a quiet service never turns a known runtime back into a guess`() {
        val known = Title(
            id = "a", name = "A", kind = Kind.Series, art = art, status = Status.Watching,
            episodes = 10, aired = 10, seen = 3, runtime = 52,
        )
        val said = Lookup.apply(known, bare(Kind.Series).copy(episodes = 10, aired = 10))
        assertEquals(52, said.runtime)
    }

    @Test
    fun `an empty answer does not wipe a film's release date`() {
        val film = Title(
            id = "f", name = "F", kind = Kind.Film, art = art, status = Status.Wishlist,
            episodes = 1, dues = listOf(Due(id = "release", label = "Out", day = 900L)),
        )
        val after = Lookup.apply(film, bare(Kind.Film).copy(runtime = 110))
        assertEquals(900L, after.dues.single().day)
        assertEquals(110, after.runtime)
    }
}


/**
 * Asking each service for the size of picture the slot actually needs.
 *
 * The screen cannot be tested here, but the arithmetic that decides what gets pulled down
 * can, and that is where the weight was: a 48dp row was fetching the file the road's
 * full-width card needs.
 */
class PosterSizeTest {

    private val tmdb = "https://image.tmdb.org/t/p/w500/abc123.jpg"

    @Test
    fun `a row asks for the smallest size that still covers it`() {
        // 48dp on a three-times screen is 144 real pixels, and 154 is the bucket above it.
        assertEquals("https://image.tmdb.org/t/p/w154/abc123.jpg", Posters.sized(tmdb, 144))
    }

    @Test
    fun `the size chosen always covers the slot rather than falling short`() {
        assertEquals("https://image.tmdb.org/t/p/w92/abc123.jpg", Posters.sized(tmdb, 92))
        assertEquals("https://image.tmdb.org/t/p/w154/abc123.jpg", Posters.sized(tmdb, 93))
        assertEquals("https://image.tmdb.org/t/p/w342/abc123.jpg", Posters.sized(tmdb, 200))
    }

    @Test
    fun `a slot wider than anything on offer keeps the address it had`() {
        assertEquals(tmdb, Posters.sized(tmdb, 2000))
    }

    @Test
    fun `an address already at another size is rewritten, not doubled up`() {
        val small = "https://image.tmdb.org/t/p/w92/abc123.jpg"
        assertEquals("https://image.tmdb.org/t/p/w342/abc123.jpg", Posters.sized(small, 300))
        val full = "https://image.tmdb.org/t/p/original/abc123.jpg"
        assertEquals("https://image.tmdb.org/t/p/w154/abc123.jpg", Posters.sized(full, 144))
    }

    @Test
    fun `anilist has its own two sizes and its own path`() {
        val large = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1-x.jpg"
        val medium = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx1-x.jpg"
        assertEquals(medium, Posters.sized(large, 144))
        // Past what the medium covers, the large one is the right answer.
        assertEquals(large, Posters.sized(large, 400))
    }

    @Test
    fun `an address of an unfamiliar shape is handed back untouched`() {
        val odd = "https://example.test/posters/one.png"
        assertEquals(odd, Posters.sized(odd, 144))
        assertEquals("", Posters.sized("", 144))
        assertEquals(tmdb, Posters.sized(tmdb, 0))
    }
}

/**
 * The floor that makes a colour taken from a poster safe to put a whole screen on.
 *
 * Without it the road would take whatever the picture happened to be about, and a poster
 * that is mostly pale sky would leave white text on a pale ground.
 */
class GroundContrastTest {

    @Test
    fun `the contrast figure is read the way WCAG defines it`() {
        assertEquals(21.0, Posters.whiteOn(0x000000), 0.01)
        assertEquals(1.0, Posters.whiteOn(0xFFFFFF), 0.01)
    }

    @Test
    fun `the grounds the real posters give all clear the floor`() {
        // Measured off the actual files: Project Hail Mary, Ray Gunn, Reacher.
        listOf(0x7A4F25, 0x854837, 0x9E2F3C).forEach { ground ->
            assertTrue(
                "#%06X only reaches %.2f:1".format(ground, Posters.whiteOn(ground)),
                Posters.whiteOn(ground) >= Posters.GROUND_CONTRAST,
            )
        }
    }

    @Test
    fun `a ground white could not be read on is below the floor`() {
        // A pale sky, which is exactly what an unchecked dominant colour would hand back.
        assertTrue(Posters.whiteOn(0x9EC8F0) < Posters.GROUND_CONTRAST)
    }
}

/**
 * What the title page is made of: the score, who made it, the cast and the certificate.
 *
 * The vote floor gets most of these. A service will hand back a 10.0 standing on three
 * votes without blinking, and shown beside a real 8.1 that is not a score, it is noise
 * wearing a score's clothes.
 */
class CreditsTest {

    private fun film(json: String) =
        Lookup.parseTmdbFilm(Lookup.Found(Lookup.Source.Tmdb, "movie/1", "A", Kind.Film, null, null), json)

    private fun series(json: String) =
        Lookup.parseTmdbDetail(Lookup.Found(Lookup.Source.Tmdb, "tv/1", "A", Kind.Series, null, null), json)

    @Test
    fun `a score out of ten is kept out of a hundred`() {
        assertEquals(81, film("""{"vote_average":8.147,"vote_count":4201}""").score)
    }

    @Test
    fun `a score standing on a handful of votes is no score`() {
        val f = film("""{"vote_average":10.0,"vote_count":3}""")
        assertEquals(0, f.score)
        // The count is still carried, so nothing downstream has to ask twice.
        assertEquals(3, f.scoreVotes)
    }

    @Test
    fun `the vote floor is a floor, not a gap`() {
        assertEquals(74, film("""{"vote_average":7.4,"vote_count":50}""").score)
        assertEquals(0, film("""{"vote_average":7.4,"vote_count":49}""").score)
    }

    @Test
    fun `a film is credited to its director`() {
        val f = film(
            """{"credits":{"crew":[{"job":"Writer","name":"W"},{"job":"Director","name":"Denis Villeneuve"}]}}"""
        )
        assertEquals("Denis Villeneuve", f.madeBy)
    }

    @Test
    fun `a series is credited to whoever created it`() {
        assertEquals("Nick Santora", series("""{"created_by":[{"name":"Nick Santora"}]}""").madeBy)
    }

    @Test
    fun `two directors are both named, a third is not`() {
        val f = film(
            """{"credits":{"crew":[{"job":"Director","name":"A"},{"job":"Director","name":"B"},
               {"job":"Director","name":"C"}]}}"""
        )
        assertEquals("A, B", f.madeBy)
    }

    @Test
    fun `the cast keeps billing order and stops at six`() {
        val people = (1..9).joinToString(",") {
            """{"name":"P$it","character":"C$it","profile_path":"/$it.jpg"}"""
        }
        val f = film("""{"credits":{"cast":[$people]}}""")
        assertEquals(6, f.cast.size)
        assertEquals("P1", f.cast.first().name)
        assertEquals("C1", f.cast.first().role)
        assertEquals("https://image.tmdb.org/t/p/w185/1.jpg", f.cast.first().face)
    }

    @Test
    fun `a credit with no photograph carries no face rather than half a url`() {
        val f = film("""{"credits":{"cast":[{"name":"P","character":"C"}]}}""")
        assertEquals("", f.cast.single().face)
    }

    @Test
    fun `a film takes its certificate from the us release where the phone has no match`() {
        val f = film(
            """{"release_dates":{"results":[{"iso_3166_1":"US",
               "release_dates":[{"certification":""},{"certification":"PG-13"}]}]}}"""
        )
        assertEquals("PG-13", f.certificate)
    }

    @Test
    fun `a series takes its certificate from content ratings`() {
        assertEquals(
            "TV-MA",
            series("""{"content_ratings":{"results":[{"iso_3166_1":"US","rating":"TV-MA"}]}}""").certificate,
        )
    }

    @Test
    fun `nothing said is nothing claimed`() {
        val f = film("{}")
        assertEquals(0, f.score)
        assertEquals("", f.madeBy)
        assertEquals("", f.certificate)
        assertEquals("", f.imdbId)
        assertEquals(emptyList<Credit>(), f.cast)
    }

    @Test
    fun `the imdb id comes back in the same answer`() {
        assertEquals("tt0816692", film("""{"external_ids":{"imdb_id":"tt0816692"}}""").imdbId)
    }

    @Test
    fun `anilist scores out of a hundred already`() {
        val one = Lookup.parseAniList(
            """{"data":{"Page":{"media":[{"id":1,"episodes":12,"format":"TV","averageScore":87,
               "title":{"romaji":"A"},"startDate":{"year":2020}}]}}}"""
        ).single()
        assertEquals(87, one.score)
    }

    @Test
    fun `an anime falls back to its studio where no director is named`() {
        val one = Lookup.parseAniList(
            """{"data":{"Page":{"media":[{"id":1,"format":"TV","title":{"romaji":"A"},
               "studios":{"nodes":[{"name":"Ufotable"}]},
               "staff":{"edges":[{"role":"Character Design","node":{"name":{"full":"X"}}}]}}]}}}"""
        ).single()
        assertEquals("Ufotable", one.madeBy)
    }

    @Test
    fun `an anime names its director over its studio`() {
        val one = Lookup.parseAniList(
            """{"data":{"Page":{"media":[{"id":1,"format":"TV","title":{"romaji":"A"},
               "studios":{"nodes":[{"name":"Ufotable"}]},
               "staff":{"edges":[{"role":"Director","node":{"name":{"full":"Haruo Sotozaki"}}}]}}]}}}"""
        ).single()
        assertEquals("Haruo Sotozaki", one.madeBy)
    }

    @Test
    fun `an anime credit is the character, with the actor who voices them`() {
        val one = Lookup.parseAniList(
            """{"data":{"Page":{"media":[{"id":1,"format":"TV","title":{"romaji":"A"},
               "characters":{"edges":[{"node":{"name":{"full":"Tanjiro"},
                 "image":{"medium":"http://x/t.jpg"}},
                 "voiceActors":[{"name":{"full":"Natsuki Hanae"}}]}]}}]}}}"""
        ).single()
        val who = one.cast.single()
        assertEquals("Tanjiro", who.name)
        assertEquals("Natsuki Hanae", who.role)
        assertEquals("http://x/t.jpg", who.face)
    }

    @Test
    fun `a refresh fills gaps in and never blanks what is known`() {
        val known = Lookup.Found(Lookup.Source.Tmdb, "movie/1", "A", Kind.Film, null, null)
            .toTitle(emptySet())
            .copy(score = 81, madeBy = "D", certificate = "PG", rating = 2)
        // A quiet day at the service: nothing said about any of it.
        val quiet = Lookup.apply(known, Lookup.Found(Lookup.Source.Tmdb, "movie/1", "A", Kind.Film, null, null))
        assertEquals(81, quiet.score)
        assertEquals("D", quiet.madeBy)
        assertEquals("PG", quiet.certificate)
        // And your own stars are yours: no refresh has any business touching them.
        assertEquals(2, quiet.rating)
    }
}

/**
 * Which of several titles with the same name the search puts first.
 *
 * The case that made this a test: searching "Oppenheimer" answered with a 2024 short film,
 * because the only thing separating it from Nolan's 2023 film was the year.
 */
class SearchOrderTest {

    private fun found(name: String, year: Int, votes: Int, source: Lookup.Source = Lookup.Source.Tmdb) =
        Lookup.Found(source, "movie/$year", name, Kind.Film, year, null, scoreVotes = votes)

    @Test
    fun `the one people have heard of comes first`() {
        val order = Lookup.merge(
            listOf(found("Oppenheimer", 2024, 0), found("Oppenheimer", 2023, 13302)),
            "Oppenheimer",
        )
        assertEquals(2023, order.first().year)
    }

    @Test
    fun `among comparably known titles the newer still wins`() {
        val order = Lookup.merge(
            listOf(found("Dune", 1984, 11000), found("Dune", 2021, 13000)),
            "Dune",
        )
        assertEquals(2021, order.first().year)
    }

    @Test
    fun `an exact match still beats a better known near miss`() {
        val order = Lookup.merge(
            listOf(found("Reacher: The Movie", 2016, 99999), found("Reacher", 2022, 3698)),
            "Reacher",
        )
        assertEquals("Reacher", order.first().name)
    }

    @Test
    fun `anilist still wins for anime, votes or no votes`() {
        val order = Lookup.merge(
            listOf(
                found("Frieren", 2023, 5000),
                found("Frieren", 2023, 0, Lookup.Source.AniList),
            ),
            "Frieren",
        )
        assertEquals(Lookup.Source.AniList, order.first().source)
    }

    @Test
    fun `how known something is is measured by order of magnitude`() {
        assertEquals(0, Lookup.known(0))
        assertEquals(1, Lookup.known(1))
        assertEquals(1, Lookup.known(9))
        assertEquals(2, Lookup.known(10))
        assertEquals(5, Lookup.known(13302))
    }
}

/**
 * A film's own page, which has nothing to count.
 *
 * The road's counters are shared with this screen so the two never disagree, and the cost of
 * that was "1 film ready now" in the largest type on the page -- a number that is one for
 * every film there has ever been.
 */
class FilmCountTest {

    private val art = Artwork(0xFF123A63, 0xFFFFFFFF, 0xFF5FA3D8, Motif.Split)
    private val today = LocalDate.of(2026, 12, 31)

    private fun out(kind: Kind, episodes: Int, aired: Int) = Title(
        id = "t", name = "A", kind = kind, art = art, status = Status.Wishlist,
        episodes = episodes, aired = aired, seen = 0,
        dues = if (kind == Kind.Film) {
            listOf(Due(id = "d", label = "In cinemas", sub = "", day = today.minusDays(7).toEpochDay()))
        } else {
            emptyList()
        },
    )

    @Test
    fun `a film that is out is ready, and the count is always one`() {
        val ready = Road.ready(listOf(out(Kind.Film, 1, 0)), today).single()
        // Which is the whole point: nothing about this number is worth the largest type on
        // the screen, so the screen does not draw it. The road still does, where it is
        // counting films across the whole list and the number can be more than one.
        assertEquals(1, ready.count)
    }

    @Test
    fun `a series counts the episodes waiting, which is worth saying`() {
        val ready = Road.ready(listOf(out(Kind.Series, 10, 4)), today).single()
        assertEquals(4, ready.count)
    }
}

/**
 * Seasons, and the arithmetic that was wrong before them.
 *
 * Reacher is the case that started it: four seasons of eight, all of them out, and the app
 * said eight of thirty-two with twenty-four locked.
 */
class SeasonTest {

    private val reacher = """
        {"number_of_episodes": 32, "number_of_seasons": 4,
         "last_episode_to_air": {"season_number": 4, "episode_number": 8, "runtime": 56},
         "seasons": [
           {"season_number": 0, "episode_count": 3, "name": "Specials", "air_date": "2022-01-01"},
           {"season_number": 1, "episode_count": 8, "name": "Season 1", "air_date": "2022-02-03"},
           {"season_number": 2, "episode_count": 8, "name": "Season 2", "air_date": "2023-12-14"},
           {"season_number": 3, "episode_count": 8, "name": "Season 3", "air_date": "2025-02-20"},
           {"season_number": 4, "episode_count": 8, "name": "Season 4", "air_date": "2026-08-12"}
         ]}
    """.trimIndent()

    private fun found() =
        Lookup.Found(Lookup.Source.Tmdb, "tv/108978", "Reacher", Kind.Series, null, null)

    private fun watched(seen: Int) = Lookup.parseTmdbDetail(found(), reacher)
        .toTitle(emptySet()).copy(seen = seen, status = Status.Watching)

    @Test
    fun `every episode of every finished season counts as aired`() {
        // The whole bug in one line: 24 episodes before season 4, plus its 8.
        assertEquals(32, Lookup.parseTmdbDetail(found(), reacher).aired)
    }

    @Test
    fun `the episode total is the seasons added up`() {
        assertEquals(32, Lookup.parseTmdbDetail(found(), reacher).episodes)
    }

    @Test
    fun `specials are left out, because the total leaves them out`() {
        val seasons = Lookup.parseTmdbDetail(found(), reacher).seasons
        assertEquals(listOf(1, 2, 3, 4), seasons.map { it.number })
    }

    @Test
    fun `a season in progress counts only what has aired before it`() {
        val mid = """
            {"number_of_episodes": 20, "last_episode_to_air":
               {"season_number": 2, "episode_number": 4},
             "seasons": [{"season_number": 1, "episode_count": 10, "name": "One"},
                         {"season_number": 2, "episode_count": 10, "name": "Two"}]}
        """.trimIndent()
        assertEquals(14, Lookup.parseTmdbDetail(found(), mid).aired)
    }

    @Test
    fun `a show with no seasons listed is left exactly as it was`() {
        val bare = """{"number_of_episodes": 12,
            "last_episode_to_air": {"season_number": 1, "episode_number": 7}}"""
        val out = Lookup.parseTmdbDetail(found(), bare)
        assertEquals(7, out.aired)
        assertEquals(12, out.episodes)
        assertEquals(emptyList<com.jinatra.cuelist.data.Season>(), out.seasons)
    }

    @Test
    fun `a season reads its own progress out of the running count`() {
        val t = watched(20)          // all of 1 and 2, four of 3
        assertEquals(8, t.seenIn(0))
        assertEquals(8, t.seenIn(1))
        assertEquals(4, t.seenIn(2))
        assertEquals(0, t.seenIn(3))
    }

    @Test
    fun `episodes before a season turn its own numbering into the running one`() {
        val t = watched(0)
        assertEquals(0, t.before(0))
        assertEquals(16, t.before(2))
    }

    @Test
    fun `the season you are in the middle of is the one that opens`() {
        assertEquals(0, watched(0).currentSeason)
        assertEquals(2, watched(20).currentSeason)
        // Finished: the last one, not a season that does not exist.
        assertEquals(3, watched(32).currentSeason)
    }

    @Test
    fun `marking a season watched takes the count to the end of it`() {
        val t = watched(3)
        val lib = Library(titles = listOf(t))
        val after = lib.setSeenTo(t.id, t.before(1) + 8, LocalDate.of(2026, 12, 31))
        assertEquals(16, after.byId(t.id)!!.seen)
        assertEquals(8, after.byId(t.id)!!.seenIn(1))
    }

    @Test
    fun `unmarking a season takes it back to where that season began`() {
        val t = watched(20)
        val lib = Library(titles = listOf(t))
        val after = lib.setSeenTo(t.id, t.before(2), LocalDate.of(2026, 12, 31))
        assertEquals(16, after.byId(t.id)!!.seen)
        assertEquals(0, after.byId(t.id)!!.seenIn(2))
    }

    @Test
    fun `a bulk mark records what it added, so your year counts it`() {
        val t = watched(0)
        val lib = Library(titles = listOf(t))
        val after = lib.setSeenTo(t.id, 8, LocalDate.of(2026, 12, 31))
        assertEquals(8, after.events.sumOf { it.episodes })
    }

    @Test
    fun `a refresh that names no seasons leaves the ones already known alone`() {
        val t = watched(4)
        assertEquals(4, Lookup.apply(t, found()).seasons.size)
    }
}

/**
 * Searching by the name of whoever is in it.
 *
 * The rule under test is the one TMDB's own ranking gives us: a search is for a person when
 * the best answer it can offer is a person whose name begins with what was typed.
 */
class PersonSearchTest {

    private fun top(vararg rows: String) =
        """{"results": [${rows.joinToString(",")}]}"""

    private val cruise =
        """{"media_type": "person", "id": 500, "name": "Tom Cruise", "popularity": 17.5}"""
    private val reacher =
        """{"media_type": "tv", "id": 108978, "name": "Reacher", "vote_count": 3700,
            "vote_average": 8.1, "first_air_date": "2022-02-03"}"""

    @Test
    fun `a name at the top of the answer is the person being looked for`() {
        assertEquals("Tom Cruise" to 500, Lookup.leadPerson(top(cruise), "Tom Cruise"))
    }

    @Test
    fun `a half-typed name still finds them`() {
        assertEquals("Tom Cruise" to 500, Lookup.leadPerson(top(cruise), "tom cru"))
    }

    @Test
    fun `a title at the top is a title, even with people further down`() {
        assertNull(Lookup.leadPerson(top(reacher, cruise), "Reacher"))
    }

    @Test
    fun `a person who does not begin with what was typed is somebody else`() {
        val alan =
            """{"media_type": "person", "id": 1, "name": "Alan Oppenheimer"}"""
        assertNull(Lookup.leadPerson(top(alan), "Oppenheimer"))
    }

    @Test
    fun `an empty answer names nobody`() {
        assertNull(Lookup.leadPerson("""{"results": []}""", "Tom Cruise"))
        assertNull(Lookup.leadPerson("not json at all", "Tom Cruise"))
    }

    private val filmography = """
        {"cast": [
           {"media_type": "movie", "id": 137113, "title": "Edge of Tomorrow",
            "vote_count": 15986, "vote_average": 7.6, "release_date": "2014-05-27"},
           {"media_type": "movie", "id": 68718, "title": "A Minor Part",
            "vote_count": 12, "vote_average": 6.0, "release_date": "2001-01-01"}],
         "crew": [
           {"media_type": "movie", "id": 999, "title": "A Film He Directed", "job": "Director",
            "vote_count": 400, "vote_average": 7.0, "release_date": "2010-01-01"},
           {"media_type": "movie", "id": 998, "title": "A Film He Produced", "job": "Producer",
            "vote_count": 9000, "vote_average": 7.0, "release_date": "2011-01-01"}]}
    """.trimIndent()

    @Test
    fun `their work comes back best known first`() {
        val out = Lookup.credits(filmography, "Tom Cruise")
        assertEquals("Edge of Tomorrow", out.first().name)
        assertEquals(listOf(15986, 400, 12), out.map { it.scoreVotes })
    }

    @Test
    fun `what they directed counts, what they produced does not`() {
        val names = Lookup.credits(filmography, "Tom Cruise").map { it.name }
        assertTrue("A Film He Directed" in names)
        assertFalse("A Film He Produced" in names)
    }

    @Test
    fun `every row says whose work it is`() {
        assertTrue(Lookup.credits(filmography, "Tom Cruise").all { it.person == "Tom Cruise" })
    }

    @Test
    fun `their work leads, over a title that happens to carry their name`() {
        val theirs = Lookup.credits(filmography, "Tom Cruise")
        // A real and obscure TMDB entry: a film actually called "Tom Cruise".
        val sameName = Lookup.Found(
            Lookup.Source.Tmdb, "movie/1318960", "Tom Cruise", Kind.Film, 2023, null,
        )
        val merged = Lookup.merge(listOf(sameName) + theirs, "Tom Cruise")
        assertEquals("Edge of Tomorrow", merged.first().name)
    }

    @Test
    fun `an ordinary title search is not reordered by any of this`() {
        val a = Lookup.Found(Lookup.Source.Tmdb, "tv/1", "Reacher", Kind.Series, 2022, null,
            scoreVotes = 3700)
        val b = Lookup.Found(Lookup.Source.Tmdb, "tv/2", "Reacher Something", Kind.Series,
            2026, null, scoreVotes = 2)
        assertEquals("Reacher", Lookup.merge(listOf(b, a), "Reacher").first().name)
    }
}
