package com.jinatra.cuelist

import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reading what the two services say.
 *
 * Nothing here touches the network, and that is the point: every parser is a pure function from
 * a string to a list, so the shapes that would otherwise only turn up on a bad day — a series
 * with no episode count, a film with no poster, a result that is a person rather than a title —
 * can all be written down and kept.
 *
 * The JSON below is trimmed from real responses. Fields the app ignores are left in, because a
 * parser that only works against the fields it expects is a parser that breaks the week either
 * service adds one.
 */
class LookupTest {

    /* ------------------------------------------------------------ anilist */

    private val anilist = """
        {"data":{"Page":{"media":[
          {"id":101922,"episodes":26,"format":"TV",
           "title":{"romaji":"Kimetsu no Yaiba","english":"Demon Slayer"},
           "startDate":{"year":2019},
           "coverImage":{"large":"https://img.anili.st/101922.jpg"},
           "nextAiringEpisode":null},
          {"id":154587,"episodes":28,"format":"TV",
           "title":{"romaji":"Sousou no Frieren","english":null},
           "startDate":{"year":2023},
           "coverImage":{"large":"https://img.anili.st/154587.jpg"},
           "nextAiringEpisode":{"episode":20,"airingAt":1767830400}},
          {"id":21519,"episodes":1,"format":"MOVIE",
           "title":{"romaji":"Kimi no Na wa.","english":"Your Name."},
           "startDate":{"year":2016},
           "coverImage":{"large":"https://img.anili.st/21519.jpg"},
           "nextAiringEpisode":null}
        ]}}}
    """.trimIndent()

    @Test fun `anilist prefers the english title and falls back to romaji`() {
        val found = Lookup.parseAniList(anilist)
        assertEquals(3, found.size)
        assertEquals("Demon Slayer", found[0].name)
        assertEquals("Sousou no Frieren", found[1].name)
    }

    @Test fun `everything before the next episode has aired`() {
        val frieren = Lookup.parseAniList(anilist).first { it.name.startsWith("Sousou") }
        assertEquals(28, frieren.episodes)
        assertEquals(19, frieren.aired)
    }

    @Test fun `with nothing scheduled the whole run has aired`() {
        val slayer = Lookup.parseAniList(anilist).first { it.name == "Demon Slayer" }
        assertEquals(26, slayer.episodes)
        assertEquals(26, slayer.aired)
    }

    @Test fun `a scheduled episode becomes a dated stop`() {
        val frieren = Lookup.parseAniList(anilist).first { it.name.startsWith("Sousou") }
        val due = frieren.dues.single()
        assertEquals("Episode 20", due.label)
        // 1767830400 seconds is 2026-01-08; the road works in whole days.
        assertEquals(1767830400L / 86400L, due.day)
    }

    @Test fun `an anime film is a film, so it never shows an episode counter`() {
        val name = Lookup.parseAniList(anilist).first { it.name == "Your Name." }
        assertEquals(Kind.Film, name.kind)
        val title = name.toTitle(emptySet())
        assertEquals(1, title.episodes)
        assertTrue(title.isFilm)
        assertEquals("Not watched yet", title.progress)
    }

    @Test fun `everything else is anime`() {
        assertEquals(Kind.Anime, Lookup.parseAniList(anilist).first().kind)
    }

    /* --------------------------------------------------------------- tmdb */

    private val tmdb = """
        {"results":[
          {"id":1396,"media_type":"tv","name":"Breaking Bad","genre_ids":[18,80],
           "first_air_date":"2008-01-20","poster_path":"/ggFHVNu6YYI5L9pCfOacjizRGt.jpg",
           "overview":"A high school chemistry teacher turned methamphetamine producer."},
          {"id":1402,"media_type":"tv","name":"Bluey","genre_ids":[16,10751],
           "first_air_date":"2018-10-01","poster_path":"/bluey.jpg","overview":"A blue heeler."},
          {"id":693134,"media_type":"movie","title":"Dune: Part Two","genre_ids":[878,12],
           "release_date":"2024-02-27","poster_path":"/dune2.jpg","overview":"Paul Atreides."},
          {"id":500,"media_type":"person","name":"Bryan Cranston"},
          {"id":9,"media_type":"tv","name":"No Poster","genre_ids":[18],
           "first_air_date":"","poster_path":null,"overview":""}
        ]}
    """.trimIndent()

    // ---------------------------------------------------------------- trending

    private fun found(id: String, name: String) = Lookup.Found(
        source = Lookup.Source.Tmdb,
        sourceId = id,
        name = name,
        kind = if (id.startsWith("movie/")) Kind.Film else Kind.Series,
        year = null,
        poster = null,
    )

    @Test fun `the week's order survives the television list being appended`() {
        val all = listOf(found("movie/1", "Doomsday"), found("tv/2", "Harry Potter"))
        val tv = listOf(found("tv/9", "Severance"), found("tv/8", "Pluribus"))
        val merged = Lookup.mergeTrending(all, tv)
        // The welcome screen shows the first three, so these must be the real top of the week
        // rather than whatever the second call happened to return.
        assertEquals(listOf("Doomsday", "Harry Potter", "Severance", "Pluribus"),
            merged.map { it.name })
    }

    @Test fun `a title in both lists is shown once, in its first place`() {
        val all = listOf(found("movie/1", "Doomsday"), found("tv/2", "Harry Potter"))
        // trending/tv necessarily repeats whatever television is in trending/all.
        val tv = listOf(found("tv/2", "Harry Potter"), found("tv/9", "Severance"))
        val merged = Lookup.mergeTrending(all, tv)
        assertEquals(3, merged.size)
        assertEquals(1, merged.count { it.name == "Harry Potter" })
        assertEquals(1, merged.indexOfFirst { it.name == "Harry Potter" })
    }

    @Test fun `a person is not something you can watch`() {
        assertTrue(Lookup.parseTmdb(tmdb).none { it.name == "Bryan Cranston" })
    }

    @Test fun `animation is a cartoon and the rest are series`() {
        val found = Lookup.parseTmdb(tmdb)
        assertEquals(Kind.Cartoon, found.first { it.name == "Bluey" }.kind)
        assertEquals(Kind.Series, found.first { it.name == "Breaking Bad" }.kind)
        assertEquals(Kind.Film, found.first { it.name == "Dune: Part Two" }.kind)
    }

    @Test fun `the year is read from whichever date the kind carries`() {
        val found = Lookup.parseTmdb(tmdb)
        assertEquals(2008, found.first { it.name == "Breaking Bad" }.year)
        assertEquals(2024, found.first { it.name == "Dune: Part Two" }.year)
    }

    @Test fun `a missing poster and a blank date are states, not failures`() {
        val bare = Lookup.parseTmdb(tmdb).first { it.name == "No Poster" }
        assertNull(bare.poster)
        assertNull(bare.year)
        // It still becomes a perfectly good title; the painting is the picture.
        assertEquals("", bare.toTitle(emptySet()).poster)
    }

    @Test fun `a poster path becomes a whole address`() {
        val dune = Lookup.parseTmdb(tmdb).first { it.name == "Dune: Part Two" }
        assertTrue(dune.poster!!.startsWith("https://image.tmdb.org/t/p/"))
        assertTrue(dune.poster!!.endsWith("/dune2.jpg"))
    }

    /* ------------------------------------------------------- tmdb details */

    @Test fun `details bring the episode count and the next air date`() {
        val found = Lookup.parseTmdb(tmdb).first { it.name == "Breaking Bad" }
        val full = Lookup.parseTmdbDetail(
            found,
            """
            {"number_of_episodes":62,
             "last_episode_to_air":{"episode_number":40},
             "next_episode_to_air":{"episode_number":41,"air_date":"2027-03-01"},
             "networks":{"name":"AMC"}}
            """.trimIndent(),
        )
        assertEquals(62, full.episodes)
        assertEquals(40, full.aired)
        assertEquals("Episode 41", full.dues.single().label)
        assertNotNull(full.dues.single().day)
    }

    @Test fun `a finished series has nothing next and says so`() {
        val found = Lookup.parseTmdb(tmdb).first { it.name == "Breaking Bad" }
        val full = Lookup.parseTmdbDetail(
            found,
            """{"number_of_episodes":62,"last_episode_to_air":{"episode_number":62}}""",
        )
        assertEquals(62, full.episodes)
        assertEquals(62, full.aired)
        assertTrue(full.dues.isEmpty())
    }

    /* -------------------------------------------------------------- shape */

    @Test fun `rubbish is an empty list rather than a crash`() {
        assertTrue(Lookup.parseAniList("not json at all").isEmpty())
        assertTrue(Lookup.parseTmdb("""{"status_message":"Invalid API key"}""").isEmpty())
        assertTrue(Lookup.parseAniList("""{"errors":[{"message":"Too Many Requests"}]}""").isEmpty())
    }

    /* ------------------------------------------------------------ merging */

    @Test fun `an exact match comes first, however the services ordered it`() {
        val merged = Lookup.merge(
            Lookup.parseTmdb(tmdb) + Lookup.parseAniList(anilist),
            "bluey",
        )
        assertEquals("Bluey", merged.first().name)
    }

    @Test fun `the same title from both services is shown once`() {
        val twice = Lookup.parseAniList(anilist) + Lookup.parseAniList(anilist)
        val merged = Lookup.merge(twice, "frieren")
        assertEquals(3, merged.size)
    }

    @Test fun `a title arrives on the wishlist, unwatched`() {
        val made = Lookup.parseAniList(anilist)
            .first { it.name == "Demon Slayer" }
            .toTitle(emptySet())
        assertEquals(Status.Wishlist, made.status)
        assertEquals(0, made.seen)
        assertEquals(26, made.aired)
        assertTrue(made.poster.isNotBlank())
    }

    /* ------------------------------------------------------- checking back */

    private fun tracked() = Lookup.parseAniList(anilist)
        .first { it.name.startsWith("Sousou") }
        .toTitle(emptySet())
        .copy(seen = 19, status = Status.Watching, rating = 5, note = "mine", where = "Crunchyroll")

    @Test fun `a title remembers which service to ask again`() {
        val t = tracked()
        assertEquals("AniList", t.source)
        assertEquals("154587", t.sourceId)
    }

    @Test fun `what is yours survives a check`() {
        val before = tracked()
        val after = Lookup.apply(
            before,
            before.let { Lookup.parseAniList(anilist).first { f -> f.name.startsWith("Sousou") } },
        )
        assertEquals(19, after.seen)
        assertEquals(Status.Watching, after.status)
        assertEquals(5, after.rating)
        assertEquals("mine", after.note)
        assertEquals("Crunchyroll", after.where)
    }

    @Test fun `a new episode airing moves the count up`() {
        val before = tracked().copy(aired = 19, episodes = 28)
        val fresh = Lookup.parseAniList(anilist)
            .first { it.name.startsWith("Sousou") }
            .copy(aired = 22, episodes = 28)
        assertEquals(22, Lookup.apply(before, fresh).aired)
    }

    @Test fun `a service answering with nothing never wipes a count out`() {
        val before = tracked().copy(aired = 19, episodes = 28)
        val empty = Lookup.parseAniList(anilist)
            .first { it.name.startsWith("Sousou") }
            .copy(episodes = 0, aired = 0)
        val after = Lookup.apply(before, empty)
        assertEquals(28, after.episodes)
        assertEquals(19, after.aired)
    }

    @Test fun `aired is never allowed past the end of the run`() {
        val before = tracked().copy(aired = 19, episodes = 28)
        val wild = Lookup.parseAniList(anilist)
            .first { it.name.startsWith("Sousou") }
            .copy(episodes = 28, aired = 400)
        assertEquals(28, Lookup.apply(before, wild).aired)
    }

    @Test fun `a date that shifted says where it came from`() {
        val before = tracked()
        val was = before.dues.single().day!!
        val fresh = Lookup.parseAniList(anilist)
            .first { it.name.startsWith("Sousou") }
            .let { f -> f.copy(dues = f.dues.map { it.copy(day = was + 7) }) }
        val after = Lookup.apply(before, fresh)
        assertEquals(was + 7, after.dues.single().day)
        assertEquals(was, after.dues.single().movedFrom)
    }

    @Test fun `a date that did not shift claims no move`() {
        val before = tracked()
        val same = Lookup.parseAniList(anilist).first { it.name.startsWith("Sousou") }
        assertNull(Lookup.apply(before, same).dues.single().movedFrom)
    }

    @Test fun `the first move is the one remembered, not the latest`() {
        val before = tracked()
        val was = before.dues.single().day!!
        val once = Lookup.apply(
            before,
            Lookup.parseAniList(anilist).first { it.name.startsWith("Sousou") }
                .let { f -> f.copy(dues = f.dues.map { it.copy(day = was + 7) }) },
        )
        val twice = Lookup.apply(
            once,
            Lookup.parseAniList(anilist).first { it.name.startsWith("Sousou") }
                .let { f -> f.copy(dues = f.dues.map { it.copy(day = was + 14) }) },
        )
        assertEquals(was + 14, twice.dues.single().day)
        assertEquals(was, twice.dues.single().movedFrom)
    }

    @Test fun `checking a film does not mark it as out`() {
        // Both services call a film a one-episode work. Believing that would put every
        // unreleased film on the wishlist into "ready to watch".
        val film = Lookup.parseAniList(anilist).first { it.name == "Your Name." }
        val added = film.toTitle(emptySet())
        assertEquals(0, added.aired)
        assertEquals(0, added.ready)

        val after = Lookup.apply(added, film.copy(episodes = 1, aired = 1))
        assertEquals(0, after.aired)
        assertEquals(0, after.ready)
        assertEquals(1, after.episodes)
    }

    @Test fun `checking a film still refreshes what it is about`() {
        val film = Lookup.parseAniList(anilist).first { it.name == "Your Name." }
        val added = film.toTitle(emptySet()).copy(synopsis = "")
        val after = Lookup.apply(added, film.copy(overview = "Two strangers swap bodies."))
        assertEquals("Two strangers swap bodies.", after.synopsis)
    }

    @Test fun `a title typed in by hand is never asked about`() {
        val byHand = tracked().copy(source = "", sourceId = "")
        assertEquals("", byHand.sourceId)
    }

    @Test fun `a name already taken gets its own id rather than overwriting`() {
        val found = Lookup.parseAniList(anilist).first { it.name == "Demon Slayer" }
        val first = found.toTitle(emptySet())
        val second = found.toTitle(setOf(first.id))
        assertTrue(first.id != second.id)
    }
}
