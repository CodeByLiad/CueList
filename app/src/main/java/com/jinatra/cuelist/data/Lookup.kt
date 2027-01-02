package com.jinatra.cuelist.data

import com.jinatra.cuelist.BuildConfig
import java.util.Locale
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.LocalDate

/**
 * Where a title's name, poster and air dates come from.
 *
 * Two services, because no single one covers what the app tracks. AniList knows anime, counts
 * its episodes properly and says when the next one airs; TMDB knows everything else. Neither
 * is asked for anything but a search term, and nothing about what you watch is ever sent.
 *
 * **AniList needs no key and works in every build.** TMDB needs one, and there are two ways to
 * have it. A key in git-ignored local properties is compiled in and used directly, which is
 * what a build from your own checkout gets. Failing that, the app asks a small proxy function
 * on the project's own server, which holds the key and forwards three request shapes and
 * nothing else — so a shipped APK carries no TMDB key at all, and the key can be rotated
 * without releasing a new version.
 *
 * Direct wins when both are available: it is one hop rather than two, and it keeps a personal
 * build off the shared server entirely. The app says which services answered rather than
 * pretending the gap is "no results": a search that found no films because neither route was
 * configured is a different thing from a search that found none.
 *
 * Searching is cheap and detail is not, so the two are separate calls. [search] returns enough
 * to show a row; [detail] is asked only for the one title a person actually adds, which is
 * where TMDB's episode counts and next-air dates come from.
 */
object Lookup {

    enum class Source(val label: String) { AniList("AniList"), Tmdb("TMDB") }

    /** One result, before it becomes something you track. */
    data class Found(
        val source: Source,
        val sourceId: String,
        val name: String,
        val kind: Kind,
        val year: Int?,
        val poster: String?,
        val overview: String = "",
        val episodes: Int = 0,
        val aired: Int = 0,
        val dues: List<Due> = emptyList(),
        val genres: List<String> = emptyList(),
        /** Minutes for one episode, or for a film the whole thing. Zero means not said. */
        val runtime: Int = 0,
        /** What everyone else made of it, out of a hundred. Zero means nobody has. */
        val score: Int = 0,
        val scoreVotes: Int = 0,
        /** Director, or whoever a series is credited to. */
        val madeBy: String = "",
        val cast: List<Credit> = emptyList(),
        val certificate: String = "",
        val imdbId: String = "",
        /** A YouTube key, or blank. See [pickTrailer]. */
        val trailer: String = "",
        val seasons: List<Season> = emptyList(),
        /**
         * The person whose work this is, when the search was for a name rather than a title.
         * Empty for an ordinary search, which is almost all of them.
         */
        val person: String = "",
    ) {
        /** What the row says under the name: "Anime · 2023 · AniList". */
        val line: String
            get() = listOfNotNull(
                kind.label,
                // What kind of thing it is, in the words someone uses to decide whether to
                // watch it. Two, because the row has one line for all of this on a phone and
                // the first two are the ones the catalogue considers the title's own.
                genres.take(2).joinToString(", ").ifBlank { null },
                year?.toString(),
                source.label,
            ).joinToString(" \u00b7 ")

        /**
         * The title this becomes.
         *
         * Artwork is still painted, because a poster can fail to load, the app can be offline,
         * and a list of grey rectangles is worse than a list of paintings. The poster sits on
         * top of the painting when it arrives; the painting is what is there until it does.
         */
        fun toTitle(taken: Set<String>): Title = Title(
            id = Catalog.idFor(name, taken),
            name = name,
            kind = kind,
            art = Catalog.artFor(name),
            status = Status.Wishlist,
            episodes = if (kind == Kind.Film) 1 else episodes.coerceAtLeast(1),
            aired = if (kind == Kind.Film) 0 else aired.coerceAtLeast(0),
            seen = 0,
            // [Title.note] is the owner's own, so nothing the services say is written into it.
            note = "",
            synopsis = overview,
            source = source.label,
            sourceId = sourceId,
            poster = poster.orEmpty(),
            dues = dues,
            genres = genres,
            runtime = runtime,
            score = score,
            scoreVotes = scoreVotes,
            madeBy = madeBy,
            cast = cast,
            certificate = certificate,
            imdbId = imdbId,
            trailer = trailer,
            seasons = seasons,
        )
    }

    /** What a search came back with, and which services were able to answer it. */
    data class Results(
        val found: List<Found>,
        val asked: List<Source>,
        val failed: List<Source>,
        /**
         * Services that answered, but asked us to slow down. Separate from [failed] because
         * "wait a moment" and "we could not reach it" send somebody to look at two completely
         * different things, and telling a rate-limited person to check their connection is
         * the kind of small lie that wastes an evening.
         */
        val busy: List<Source> = emptyList(),
    ) {
        val tmdbMissing: Boolean get() = Source.Tmdb !in asked
    }

    /** A service said 429. It is up, it is reachable, and it wants us to stop for a minute. */
    class TooMany : Exception("Asked to slow down")

    /** A key of our own, compiled in from local properties. Empty in a published build. */
    private val tmdbKey: String get() = BuildConfig.TMDB_API_KEY

    /**
     * The proxy, when the build knows a server to ask. Needs the publishable key too, because
     * the function is deployed with JWT verification on and will refuse an anonymous caller.
     */
    private val tmdbProxy: String
        get() = if (
            BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_PUBLISHABLE_KEY.isBlank()
        ) {
            ""
        } else {
            BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/tmdb"
        }

    val tmdbConfigured: Boolean get() = tmdbKey.isNotBlank() || tmdbProxy.isNotBlank()

    /**
     * True when film searches go through the project's own server rather than straight to
     * TMDB. The screens that promise where your words go read this, because "only what you
     * type is sent, and only to TMDB" stops being true the moment a server sits in between
     * and it would be a lie of exactly the kind this app is meant not to tell.
     */
    val tmdbViaProxy: Boolean get() = tmdbKey.isBlank() && tmdbProxy.isNotBlank()

    private const val TIMEOUT = 15_000
    private val json = Json { ignoreUnknownKeys = true }

    // ----------------------------------------------------------- searching

    /**
     * Both services at once, merged.
     *
     * They are asked in parallel because one being slow should not hold up the other, and a
     * failure on either side is reported rather than thrown: half an answer is still useful.
     */
    suspend fun search(query: String): Results {
        val q = query.trim()
        if (q.length < 2) return Results(emptyList(), emptyList(), emptyList())

        val asked = mutableListOf(Source.AniList)
        if (tmdbConfigured) asked += Source.Tmdb

        val (anime, films) = coroutineScope {
            val a = async(Dispatchers.IO) { runCatching { aniList(q) } }
            val t = async(Dispatchers.IO) {
                if (tmdbConfigured) runCatching { tmdb(q) } else Result.success(emptyList())
            }
            a.await() to t.await()
        }

        val busy = buildList {
            if (anime.exceptionOrNull() is TooMany) add(Source.AniList)
            if (films.exceptionOrNull() is TooMany) add(Source.Tmdb)
        }
        val failed = buildList {
            if (anime.isFailure && Source.AniList !in busy) add(Source.AniList)
            if (films.isFailure && tmdbConfigured && Source.Tmdb !in busy) add(Source.Tmdb)
        }
        val all = anime.getOrDefault(emptyList()) + films.getOrDefault(emptyList())
        return Results(merge(all, q), asked - failed.toSet() - busy.toSet(), failed, busy)
    }

    /**
     * Interleaves the two services and drops the same title arriving from both.
     *
     * An anime that TMDB also carries would otherwise appear twice under slightly different
     * names. The AniList copy wins for anime because its episode counts are the ones worth
     * having. Ordering puts whatever starts with what was typed first, which is almost always
     * the thing being looked for.
     *
     * Among titles that match the words equally well, how many people have heard of one
     * breaks the tie before how recent it is. Searching "Oppenheimer" used to answer with a
     * 2024 short of the same name, because the only thing separating it from Nolan's film
     * was the year and the year was later. Thirteen thousand votes against none is the
     * difference the person meant.
     */
    internal fun merge(all: List<Found>, query: String): List<Found> {
        val q = query.trim().lowercase()
        val seen = mutableSetOf<String>()
        return all
            .sortedWith(
                // Their work first when the search was for a name. Without this an obscure
                // film actually titled "Tom Cruise" would be an exact match and lead his
                // entire filmography.
                compareByDescending<Found> { it.person.isNotBlank() }
                    .thenByDescending { it.name.lowercase() == q }
                    .thenByDescending { it.name.lowercase().startsWith(q) }
                    .thenByDescending { it.source == Source.AniList }
                    .thenByDescending { known(it.scoreVotes) }
                    .thenByDescending { it.year ?: 0 }
            )
            .filter { seen.add(it.name.lowercase().trim() + "|" + (it.year ?: 0)) }
            .take(25)
    }

    /**
     * How widely known something is, to an order of magnitude.
     *
     * Bucketed rather than compared outright so that thirteen thousand votes and eleven
     * thousand count as the same answer and the newer of the two still wins -- it is the
     * gap between thousands and none that says something, not the gap between neighbours.
     */
    internal fun known(votes: Int): Int = when {
        votes <= 0 -> 0
        else -> floor(log10(votes.toDouble())).toInt() + 1
    }

    /** The episode counts and dates for the one title somebody chose. */
    suspend fun detail(found: Found): Found = withContext(Dispatchers.IO) {
        runCatching {
            when (found.source) {
                // AniList says everything in the search response already.
                Source.AniList -> found
                Source.Tmdb -> tmdbDetail(found)
            }
        }.getOrDefault(found)
    }

    // ------------------------------------------------------------- anilist

    private const val ANILIST = "https://graphql.anilist.co"

    private val QUERY = """
        query (${'$'}search: String) {
          Page(perPage: 20) {
            media(search: ${'$'}search, type: ANIME, sort: SEARCH_MATCH) {
              id episodes duration format description(asHtml: false) genres
              title { romaji english }
              startDate { year }
              coverImage { large }
              nextAiringEpisode { episode airingAt }
              averageScore
              studios(isMain: true) { nodes { name } }
              staff(perPage: 4) { edges { role node { name { full } } } }
              characters(perPage: 6, sort: [ROLE, RELEVANCE]) {
                edges {
                  node { name { full } image { medium } }
                  voiceActors(language: JAPANESE) { name { full } image { medium } }
                }
              }
            }
          }
        }
    """.trimIndent()

    private fun aniList(q: String): List<Found> {
        val body = """{"query":${quote(QUERY)},"variables":{"search":${quote(q)}}}"""
        return parseAniList(post(ANILIST, body))
    }

    internal fun parseAniList(text: String): List<Found> {
        // A service having a bad day answers with an error page, a rate-limit notice, or
        // nothing at all. None of those is JSON, and none of them is worth an exception: the
        // caller's question was "what did you find", and the honest answer is nothing.
        val media = tree(text)
            ?.obj()?.get("data")?.obj()?.get("Page")?.obj()?.get("media")
            ?.let { runCatching { it.jsonArray }.getOrNull() }
            ?: return emptyList()

        return media.mapNotNull { node -> node.obj()?.let(::aniNode) }
    }

    /** The same shape, asked for one title by its id rather than by a name. */
    internal fun parseAniListOne(text: String): Found? =
        tree(text)?.obj()?.get("data")?.obj()?.get("Media")?.obj()?.let(::aniNode)


    /**
     * Who an anime is by: its director where the credits name one, otherwise the studio.
     *
     * The studio is the honest fallback rather than a blank, because for a great deal of
     * anime the studio is what somebody actually recognises -- "Ufotable" says more to a
     * viewer than a director's name they have never read.
     */
    private fun aniMadeBy(m: JsonObject): String {
        val director = runCatching {
            m["staff"].obj()?.get("edges")?.jsonArray.orEmpty()
                .firstOrNull { it.obj()?.get("role").str()?.contains("Director", true) == true }
                ?.obj()?.get("node").obj()?.get("name").obj()?.get("full").str()
        }.getOrNull()
        val studio = runCatching {
            m["studios"].obj()?.get("nodes")?.jsonArray.orEmpty()
                .firstNotNullOfOrNull { it.obj()?.get("name").str() }
        }.getOrNull()
        return (director ?: studio).orEmpty()
    }

    /**
     * The characters, each with the actor who voices them.
     *
     * The other way round from TMDB, and on purpose: in live action you know the face and
     * want the part, in anime you know the character and may want to know who plays them.
     * The picture is the character's for the same reason.
     */
    private fun aniCast(m: JsonObject): List<Credit> = runCatching {
        m["characters"].obj()?.get("edges")?.jsonArray.orEmpty().mapNotNull { edge ->
            val e = edge.obj() ?: return@mapNotNull null
            val who = e["node"].obj()
            val name = who?.get("name").obj()?.get("full").str() ?: return@mapNotNull null
            val actor = e["voiceActors"]?.jsonArray.orEmpty().firstNotNullOfOrNull {
                it.obj()?.get("name").obj()?.get("full").str()
            }
            Credit(
                name = name,
                role = actor.orEmpty(),
                face = who?.get("image").obj()?.get("medium").str().orEmpty(),
            )
        }
    }.getOrNull().orEmpty()

    private fun aniNode(m: JsonObject): Found? {
        val titles = m["title"].obj()
        val name = (titles?.get("english").str() ?: titles?.get("romaji").str())
            ?.takeIf { it.isNotBlank() } ?: return null

        val format = m["format"].str().orEmpty()
        // An anime film is a film: it has a date you saw it, not an episode counter. Giving
        // it Kind.Anime would make the title screen offer "Episode 0 of 1".
        val kind = if (format == "MOVIE") Kind.Film else Kind.Anime
        val total = m["episodes"].int() ?: 0

        val next = m["nextAiringEpisode"].obj()
        val nextNo = next?.get("episode").int()
        val airingAt = next?.get("airingAt").long()
        val id = m["id"].int()?.toString() ?: return null

        return Found(
            source = Source.AniList,
            sourceId = id,
            name = name.trim(),
            kind = kind,
            year = m["startDate"].obj()?.get("year").int(),
            poster = m["coverImage"].obj()?.get("large").str(),
            overview = plain(m["description"].str().orEmpty()),
            genres = Genres.fromAniList(
                runCatching { m["genres"]?.jsonArray?.mapNotNull { it.str() } }
                    .getOrNull().orEmpty()
            ),
            // AniList already scores out of a hundred, so unlike TMDB it needs no arithmetic.
            score = (m["averageScore"].int() ?: 0).coerceIn(0, 100),
            madeBy = aniMadeBy(m),
            cast = aniCast(m),
            // Everything before the one that is next has aired. With nothing scheduled the
            // series is either finished or not started, and the total is the honest answer.
            episodes = total,
            aired = if (nextNo != null) (nextNo - 1).coerceAtLeast(0) else total,
            // AniList measures one episode, and for a film the whole picture, which is
            // exactly the two things a runtime has to mean here.
            runtime = (m["duration"].int() ?: 0).coerceAtLeast(0),
            dues = listOfNotNull(
                if (nextNo != null && airingAt != null) Due(
                    id = "al-$id-e$nextNo",
                    label = "Episode $nextNo",
                    sub = "AniList",
                    day = airingAt / 86_400L,
                ) else null
            ),
        )
    }

    // ---------------------------------------------------------------- tmdb

    private const val TMDB = "https://api.themoviedb.org/3"
    private const val IMAGES = "https://image.tmdb.org/t/p/w500"

    /**
     * A picture address from a TMDB poster path, such as "/ulcAi4dKpAjHwYGS08vNyx9H6I9.jpg".
     *
     * TMDB's image host takes no key, which is why [GenreArt] can hold paths and nothing else.
     * Here so that the one place the size is decided stays the one place.
     */
    fun image(path: String): String = IMAGES + path

    /**
     * The one place a TMDB request is built, so the two routes cannot drift apart.
     *
     * [path] is a TMDB path such as "search/multi" or "movie/693134"; [extra] is any query
     * string, already encoded and starting with "&". Direct calls append the key; proxied
     * calls send the path as a parameter and the publishable key as credentials, and the
     * function rebuilds the upstream URL itself rather than trusting what it was handed.
     */
    /** Rotten Tomatoes and Metacritic, as whole numbers, or nulls where nobody scored it. */
    data class Critics(val tomato: Int, val metacritic: Int)

    /**
     * What the critics made of one title, by its IMDb id.
     *
     * Always through the proxy, never direct, whatever [tmdbKey] is set to: the OMDb key
     * exists only on the server, so the developer shortcut that talks to TMDB from the
     * device would reach OMDb with no key at all and get a refusal that looks like an
     * unscored film.
     *
     * Asked by the catalogue's own id rather than by an IMDb one, because the server keeps a
     * table of answers against that id. The second person to ask about a film -- and the
     * thousandth -- costs nothing, which is the only reason a screen of search results can
     * afford to ask at all on a budget of a thousand a day for everybody.
     *
     * A failure returns null rather than zeroes, so the caller can tell "nobody scored this"
     * from "we could not ask" and only record the first.
     */
    /**
     * The same, for every row of a search at once.
     *
     * One request for the screen rather than one per row. A search for a working actor can
     * return forty titles, and forty separate calls would be forty round trips from the
     * phone and forty chances to trip the ceiling before the screen had finished drawing.
     *
     * A title missing from the answer simply has no score yet; the row draws without one.
     */
    suspend fun criticsFor(sourceIds: List<String>): Map<String, Critics> =
        withContext(Dispatchers.IO) {
            val ids = sourceIds
                .filter { Regex("^(movie|tv)/[0-9]{1,9}$").matches(it) }
                .distinct()
            if (ids.isEmpty()) return@withContext emptyMap()
            runCatching {
                val body = get(
                    "$tmdbProxy?path=${enc("ratings")}&ids=${enc(ids.joinToString(","))}",
                    headers = mapOf(
                        "apikey" to BuildConfig.SUPABASE_PUBLISHABLE_KEY,
                        "Authorization" to "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}",
                    ),
                )
                val o = tree(body).obj() ?: return@runCatching emptyMap()
                o.keys.mapNotNull { key ->
                    val row = o[key].obj() ?: return@mapNotNull null
                    val tomato = (row["tomato"].int() ?: 0).coerceIn(0, 100)
                    val meta = (row["metacritic"].int() ?: 0).coerceIn(0, 100)
                    if (tomato == 0 && meta == 0) null else key to Critics(tomato, meta)
                }.toMap()
            }.getOrDefault(emptyMap())
        }

    suspend fun critics(sourceId: String): Critics? = withContext(Dispatchers.IO) {
        // "movie/27205" or "tv/1396". Anything else -- an AniList id, a title typed in by
        // hand -- has no answer here and is not worth a request to find that out.
        if (!Regex("^(movie|tv)/[0-9]{1,9}$").matches(sourceId)) return@withContext null
        runCatching {
            val body = get(
                "$tmdbProxy?path=${enc("ratings/$sourceId")}",
                headers = mapOf(
                    "apikey" to BuildConfig.SUPABASE_PUBLISHABLE_KEY,
                    "Authorization" to "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}",
                ),
            )
            val o = tree(body).obj() ?: return@runCatching null
            // OMDb answers a miss with 200 and Response:"False", which would otherwise parse
            // as a film nobody has rated.
            // The server has already read OMDb's shape and reduced it to two numbers, so
            // there is nothing to pick apart here any more.
            val tomato = o["tomato"].int() ?: 0
            val meta = o["metacritic"].int() ?: 0
            Critics(tomato.coerceIn(0, 100), meta.coerceIn(0, 100))
        }.getOrNull()
    }

    /**
     * The age question, which the two routes below spell completely differently.
     *
     * Through the proxy it is one word from a fixed set, and the server writes the real
     * parameters: that is how that function keeps the rule it is built on, that nothing a
     * caller sends ever reaches TMDB. Straight to TMDB -- which only a debug build carrying
     * its own key ever does -- the parameters have to be written here instead.
     *
     * Sending the proxy's word to TMDB was the first attempt, and it is worth recording why
     * it was wrong: TMDB ignores a parameter it does not recognise, without a word of
     * complaint. The control changed the heading, changed the pill, sent a request and
     * returned exactly the same films. A filter that looks wired up and is not is worse than
     * no filter, because you believe it.
     */
    private enum class Age { Any, Adult, Family }

    /** The proxy's spelling: one word it checks against a fixed set. */
    private fun proxyAge(age: Age): String = when (age) {
        Age.Any -> ""
        Age.Adult -> "&age=adult"
        Age.Family -> "&age=family"
    }

    /**
     * TMDB's own spelling, which differs by side: G..NC-17 for a film, TV-Y..TV-MA for a
     * series. Only the American ratings are complete enough to filter on, so the country is
     * fixed rather than guessed from the phone.
     */
    private fun tmdbAge(path: String, age: Age): String {
        if (age == Age.Any) return ""
        val tv = path == "discover/tv"
        val op = if (age == Age.Adult) "gte" else "lte"
        val rating = when {
            age == Age.Adult && tv -> "TV-MA"
            age == Age.Adult -> "R"
            tv -> "TV-14"
            else -> "PG-13"
        }
        return "&certification_country=US&certification.$op=${enc(rating)}"
    }

    private fun askTmdb(path: String, extra: String = "", age: Age = Age.Any): String =
        if (tmdbKey.isNotBlank()) {
            get("$TMDB/$path?api_key=$tmdbKey$extra${tmdbAge(path, age)}")
        } else {
            get(
                "$tmdbProxy?path=${enc(path)}$extra${proxyAge(age)}",
                headers = mapOf(
                    "apikey" to BuildConfig.SUPABASE_PUBLISHABLE_KEY,
                    "Authorization" to "Bearer ${BuildConfig.SUPABASE_PUBLISHABLE_KEY}",
                ),
            )
        }

    /**
     * Well-known work in a few genres, for the screen that asks somebody to start a list.
     *
     * Films and series are asked for separately because TMDB numbers the same genre
     * differently on each side, and because somebody who picked Horror and Drama should see
     * both kinds rather than whichever the merge happened to favour. Anything already on the
     * list is left out by the caller, not here.
     *
     * Returns nothing rather than throwing when there is no film route at all: this is a
     * suggestion, and a first screen that fails loudly because a key is missing would be a
     * poor welcome. The screen says so in its own words instead.
     */
    /**
     * What TMDB says is trending this week, for the screens somebody sees before they have a
     * list of their own.
     *
     * Not [popular]. discover sorted by popularity returns the same handful of evergreen
     * blockbusters for months on end, so an opening screen built on it looks identical in
     * March and in September. trending is TMDB's own weekly reckoning and turns over by
     * itself, which is the whole point of putting real work on that screen.
     *
     * The week's trending list is routinely almost all films -- nineteen of twenty on the day
     * this was written -- so the television list is appended behind it. The order is not
     * disturbed: the first few are genuinely the most trending things there are, and the tail
     * exists so the screen that promises "films, series, anime, cartoons" can show more than
     * one of those.
     */
    /**
     * What TMDB says is trending this week, television appended behind it.
     *
     * The two calls go out together. They are independent, and run one after the other they
     * cost most of the budget the opening animation gives the pictures that follow them --
     * which is the whole point of asking this early.
     */
    suspend fun trending(): List<Found> = coroutineScope {
        if (!tmdbConfigured) return@coroutineScope emptyList()
        val all = async(Dispatchers.IO) {
            runCatching { parseTmdb(askTmdb("trending/all/week")) }.getOrDefault(emptyList())
        }
        val tv = async(Dispatchers.IO) {
            runCatching { parseTmdb(askTmdb("trending/tv/week")) }.getOrDefault(emptyList())
        }
        mergeTrending(all.await(), tv.await())
    }

    /**
     * The week's list, with the television list behind it and nothing said twice.
     *
     * Order is the contract: the welcome screen shows the first three, and they have to be
     * the three things that are actually most trending. Anything already in [all] keeps its
     * place there rather than being pushed down by its copy in [tv].
     */
    internal fun mergeTrending(all: List<Found>, tv: List<Found>): List<Found> =
        (all + tv).distinctBy { it.sourceId }

    fun popular(genres: List<String>): List<Found> {
        if (!tmdbConfigured) return emptyList()

        // Skipping the genre step should not mean an empty screen next. Somebody who did not
        // want to answer still wants something to start a list from, so a broad spread stands
        // in for the answer they declined to give.
        val use = genres.ifEmpty { listOf("Action", "Drama", "Comedy", "Science Fiction") }
        return discover(
            films = use.mapNotNull { Genres.filmId(it) }.distinct().take(4),
            series = use.mapNotNull { Genres.tvId(it) }.distinct().take(4),
            adult = null,
        )
    }

    /**
     * What the browse screen shows: the week's trending list, or a narrowed catalogue.
     *
     * Trending is the right opening -- it turns over by itself and looks alive -- but it is
     * a fixed list TMDB publishes and takes no filters at all. So the moment a question is
     * asked of it, the screen stops asking for trending and asks discover instead, which
     * does take them. That is the whole rule: no question, this week; any question, the
     * catalogue.
     *
     * [adult] is null for every age, true for only the 18-rated, false for everything but.
     * It is answered from the certificate TMDB holds, which is a different thing from the
     * `adult` flag it also publishes: that one means pornography and is off everywhere in
     * this app already, which is why the screen had no working age control until now.
     */
    suspend fun browse(genre: String?, adult: Boolean?): List<Found> {
        if (genre == null && adult == null) return trending()
        if (!tmdbConfigured) return emptyList()
        return discover(
            films = listOfNotNull(genre?.let { Genres.filmId(it) }),
            series = listOfNotNull(genre?.let { Genres.tvId(it) }),
            adult = adult,
        )
    }

    /**
     * Well-known work matching whatever constraints there are, films and series interleaved.
     *
     * A side with no genre ids is skipped -- a genre TMDB only keeps for films should not
     * drag in every series there is -- unless neither side has any, which is the browse
     * screen asking about an age alone and means both sides, unconstrained by genre.
     */
    private fun discover(films: List<Int>, series: List<Int>, adult: Boolean?): List<Found> {
        val neither = films.isEmpty() && series.isEmpty()
        val age = when (adult) {
            null -> Age.Any
            true -> Age.Adult
            false -> Age.Family
        }
        // Joined with %7C, which is "|": TMDB reads a comma as AND, so four genres sent
        // that way asks for the one film that is action, comedy, horror and science fiction
        // at once -- which really does return Sharknado, and did.
        fun genres(ids: List<Int>): String =
            if (ids.isEmpty()) "" else "&with_genres=" + ids.joinToString("%7C")

        val got = mutableListOf<Found>()
        if (films.isNotEmpty() || neither) {
            runCatching {
                got += parseTmdb(askTmdb("discover/movie", genres(films), age), assume = "movie")
            }
        }
        if (series.isNotEmpty() || neither) {
            runCatching {
                got += parseTmdb(askTmdb("discover/tv", genres(series), age), assume = "tv")
            }
        }

        // Alternating keeps both kinds visible in the first handful, which a straight
        // concatenation would not: discover returns twenty of each.
        val a = got.filter { it.kind == Kind.Film }
        val b = got.filter { it.kind != Kind.Film }
        return buildList {
            for (i in 0 until maxOf(a.size, b.size)) {
                a.getOrNull(i)?.let(::add)
                b.getOrNull(i)?.let(::add)
            }
        }.distinctBy { it.sourceId }
    }

    private fun tmdb(q: String): List<Found> {
        val text = askTmdb("search/multi", "&include_adult=false&query=${enc(q)}")
        val rows = parseTmdb(text)
        val who = leadPerson(text, q) ?: return rows
        // One extra request, and only for a search that is plainly a name. Their work goes
        // in front; the rows the words themselves matched stay behind it, because somebody
        // who typed an actor's name wants the actor, not a documentary about them.
        val theirs = runCatching {
            credits(askTmdb("person/${who.second}/combined_credits"), who.first)
        }.getOrDefault(emptyList())
        return theirs + rows
    }

    /**
     * The person this search is for, or null where it is for a title.
     *
     * The test is the one TMDB already does for us: a search is for a person when the best
     * answer it can give is a person, and that person's name begins with what was typed.
     * Measured against real queries rather than guessed -- "Tom Cruise", "tom cru",
     * "Rajinikanth", "Shah Rukh Khan", "Nayanthara" and even the bare "Salman" all put the
     * person first, while "Jack" answers with Black Jack and files Jack Lowden nineteenth,
     * and "Reacher" and "Oppenheimer" answer with the series and the film. So a half-typed
     * name finds its way to the right person, and a title that happens to contain somebody's
     * name is still a title.
     *
     * Deliberately not "is there a person anywhere in the results": there is nearly always a
     * person somewhere, and that version turns every title search into an actor search.
     */
    internal fun leadPerson(text: String, query: String): Pair<String, Int>? {
        val first = tree(text)?.obj()?.get("results")
            ?.let { runCatching { it.jsonArray }.getOrNull() }
            ?.firstOrNull()?.obj() ?: return null
        if (first["media_type"].str() != "person") return null
        val name = first["name"].str()?.takeIf { it.isNotBlank() } ?: return null
        if (!name.lowercase().startsWith(query.trim().lowercase())) return null
        val id = first["id"].int() ?: return null
        return name to id
    }

    /**
     * What a person has been in, best known first.
     *
     * Acting credits, plus anything they directed -- both arrive in the one answer, so a
     * search for a director costs no more than a search for an actor and "Christopher Nolan"
     * works as well as "Tom Cruise".
     *
     * Capped, because a working actor has a hundred and forty credits and the back of that
     * list is dubbing work and single episodes. How many people have voted is the honest
     * measure of which ones somebody meant.
     */
    internal fun credits(text: String, who: String): List<Found> {
        val o = tree(text)?.obj() ?: return emptyList()
        val acted = rows(o["cast"])
        val directed = runCatching {
            o["crew"]?.jsonArray.orEmpty()
                .filter { it.obj()?.get("job").str() == "Director" }
                .let { rows(JsonArray(it)) }
        }.getOrDefault(emptyList())
        return (acted + directed)
            .distinctBy { it.sourceId }
            .sortedByDescending { it.scoreVotes }
            .take(CREDIT_ROWS)
            .map { it.copy(person = who) }
    }

    /**
     * A filmography, not a sample of one.
     *
     * This was twenty, on the reasoning that the back of a long credit list is dubbing work
     * and single episodes. That is true of a hundred-credit career and quite wrong for an
     * ordinary one: Dulquer Salmaan has forty-two released features, so twenty cut away more
     * than half of an actor somebody had deliberately searched for, and the rows it cut were
     * real films rather than noise.
     *
     * Sixty keeps the genuinely enormous careers from turning one search into a scroll
     * without end, while leaving anything a normal filmography can throw at it intact. The
     * order is still by how many people voted, so the best known stay at the top whatever
     * the length.
     */
    private const val CREDIT_ROWS = 60

    /**
     * [assume] is the kind to take a result for when it does not say.
     *
     * search/multi tags every result with media_type because it mixes them. discover does
     * not: the caller asked one endpoint for films or series, so TMDB sees no need to repeat
     * it, and without this every discover result would be silently dropped as untyped.
     */
    internal fun parseTmdb(text: String, assume: String? = null): List<Found> =
        rows(tree(text)?.obj()?.get("results"), assume)

    private fun rows(node: JsonElement?, assume: String? = null): List<Found> {
        val results = node?.let { runCatching { it.jsonArray }.getOrNull() } ?: return emptyList()
        return results.mapNotNull { entry ->
            val r = entry.obj() ?: return@mapNotNull null
            val type = r["media_type"].str() ?: assume
            if (type != "movie" && type != "tv") return@mapNotNull null
            val name = (r["title"].str() ?: r["name"].str())?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val date = r["release_date"].str() ?: r["first_air_date"].str()

            val ids = runCatching {
                r["genre_ids"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }
            }.getOrNull().orEmpty()

            // TMDB has no "cartoon" type. Genre 16 is Animation, which is what the brief means
            // by cartoons; anything else scripted is a series. Anime is AniList's job.
            val animated = 16 in ids

            Found(
                source = Source.Tmdb,
                sourceId = (if (type == "movie") "movie/" else "tv/") +
                    (r["id"].int()?.toString() ?: return@mapNotNull null),
                name = name.trim(),
                kind = when {
                    type == "movie" -> Kind.Film
                    animated -> Kind.Cartoon
                    else -> Kind.Series
                },
                year = date?.take(4)?.toIntOrNull(),
                poster = r["poster_path"].str()?.let { IMAGES + it },
                overview = r["overview"].str().orEmpty(),
                // A film's release date was read here and then thrown away, kept only as a
                // year, so a film still a year out arrived carrying no dates at all -- and a
                // title with no dates is taken to be out. That is how a 2027 film could be
                // stamped as released. A series is left alone: first_air_date is where its run
                // began, not where it is going, and the detail call fetches that properly.
                dues = if (type == "movie") filmDue(date) else emptyList(),
                genres = Genres.fromTmdb(ids, isFilm = type == "movie"),
                // Already in the search answer, so a row can carry it without a second
                // request. The same vote floor as the detail call: a 10.0 standing on four
                // votes would be the loudest thing on the row and the least true.
                score = (r["vote_count"].int() ?: 0).let { votes ->
                    if (votes < MIN_VOTES) 0
                    else ((runCatching { r["vote_average"]?.jsonPrimitive?.double }
                        .getOrNull() ?: 0.0) * 10).roundToInt().coerceIn(0, 100)
                },
                scoreVotes = r["vote_count"].int() ?: 0,
            )
        }
    }

    /** The one date a film has. TMDB writes it as yyyy-MM-dd, and sometimes as nothing at all. */
    private fun filmDue(date: String?): List<Due> {
        val day = date?.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }
            ?: return emptyList()
        return listOf(Due(id = "release", label = "Out", day = day))
    }

    /**
     * Everything the title page shows, in one request.
     *
     * append_to_response is TMDB's way of saying "and while you are there": the credits, the
     * IMDb id and the certificates come back inside the same answer rather than as three more
     * round trips on a phone connection.
     */
    private const val CREDITS = "&append_to_response=credits,external_ids,"

    /**
     * Age ratings live under a different name on each side, and TMDB drops an append it does
     * not recognise without a word of complaint -- so asking a series for release_dates is
     * not an error, it is simply a series that never has a certificate.
     */
    private fun extras(kind: Kind) = CREDITS + if (kind == Kind.Film) "release_dates" else "content_ratings"

    private fun tmdbDetail(found: Found): Found =
        if (found.kind == Kind.Film) parseTmdbFilm(found, askTmdb(found.sourceId, extras(found.kind)))
        else parseTmdbDetail(found, askTmdb(found.sourceId, extras(found.kind)))

    /**
     * A film's own detail call.
     *
     * A film used to skip this entirely, because it has no episodes to count and nothing to
     * schedule. It does have a running time and an authoritative release date, and search/multi
     * carries neither properly, so the call is worth making for the one title somebody adds.
     *
     * Deliberately not [parseTmdbDetail]: that one reads a television payload, and run through
     * a film it would find no episodes, no last episode and nothing next, and so quietly wipe
     * the release date the search result had worked out.
     */
    internal fun parseTmdbFilm(found: Found, text: String): Found {
        val o = tree(text)?.obj() ?: return found
        val named = runCatching {
            o["genres"]?.jsonArray?.mapNotNull { it.obj()?.get("name").str() }
        }.getOrNull().orEmpty()
        val dated = filmDue(o["release_date"].str())
        return tmdbPeople(
            o,
            found.copy(
                runtime = (o["runtime"].int() ?: 0).coerceAtLeast(0),
                dues = dated.ifEmpty { found.dues },
                genres = Genres.fromNames(named).ifEmpty { found.genres },
            ),
        )
    }


    /**
     * The people, the score and the certificate, which every TMDB detail answer carries in
     * the same shape whether it is a film or a series.
     *
     * Billing order is TMDB's own and is the right one: it is who the poster would name.
     * Six is what fits a row without becoming a directory.
     */
    private fun tmdbPeople(o: JsonObject, found: Found): Found {
        val credits = o["credits"].obj()
        val cast = runCatching {
            credits?.get("cast")?.jsonArray.orEmpty().take(CAST).mapNotNull { entry ->
                val person = entry.obj() ?: return@mapNotNull null
                val name = person["name"].str() ?: return@mapNotNull null
                Credit(
                    name = name,
                    role = person["character"].str().orEmpty(),
                    face = person["profile_path"].str()?.let { FACES + it }.orEmpty(),
                )
            }
        }.getOrNull().orEmpty()

        // A film has a director in the crew; a series is credited to whoever created it, and
        // its crew list is per-episode and mostly empty on the series call.
        val directors = runCatching {
            credits?.get("crew")?.jsonArray.orEmpty()
                .filter { it.obj()?.get("job").str() == "Director" }
                .mapNotNull { it.obj()?.get("name").str() }
        }.getOrNull().orEmpty()
        val creators = runCatching {
            o["created_by"]?.jsonArray.orEmpty().mapNotNull { it.obj()?.get("name").str() }
        }.getOrNull().orEmpty()

        // Out of ten from TMDB, kept out of a hundred here. A score standing on a handful of
        // votes is not a score, so it is dropped rather than shown as if it meant something.
        val votes = o["vote_count"].int() ?: 0
        val outOfTen = runCatching { o["vote_average"]?.jsonPrimitive?.double }.getOrNull() ?: 0.0
        val score = if (votes >= MIN_VOTES) (outOfTen * 10).roundToInt().coerceIn(0, 100) else 0

        return found.copy(
            cast = cast.ifEmpty { found.cast },
            madeBy = (directors + creators).distinct().take(2).joinToString(", ")
                .ifBlank { found.madeBy },
            score = if (score > 0) score else found.score,
            scoreVotes = if (votes > 0) votes else found.scoreVotes,
            imdbId = o["external_ids"].obj()?.get("imdb_id").str().orEmpty()
                .ifBlank { found.imdbId },
            certificate = tmdbCertificate(o).ifBlank { found.certificate },
            trailer = pickTrailer(o).ifBlank { found.trailer },
        )
    }

    /**
     * The one video worth offering, as a YouTube key.
     *
     * TMDB returns everything anybody uploaded: teasers, clips, featurettes, behind the
     * scenes, and often several trailers in several languages. Somebody tapping "Trailer"
     * wants the trailer, so the choice is made here rather than shown as a list.
     *
     * In order: an official trailer, then any trailer, then an official teaser, then any
     * teaser. Nothing else is offered at all -- a featurette behind a button marked trailer
     * is worse than no button.
     *
     * YouTube only. The other site TMDB carries is Vimeo, and a Vimeo key in a YouTube URL
     * is a broken link, so anything else is passed over.
     */
    internal fun pickTrailer(o: JsonObject): String {
        val all = runCatching { o["videos"].obj()?.get("results")?.jsonArray }
            .getOrNull().orEmpty()
            .mapNotNull { it.obj() }
            .filter { it["site"].str().equals("YouTube", ignoreCase = true) }
            .filter { !it["key"].str().isNullOrBlank() }
        fun official(v: JsonObject): Boolean =
            runCatching { v["official"]?.jsonPrimitive?.content }.getOrNull() == "true"
        fun best(kind: String, officialOnly: Boolean): String? = all.firstOrNull { v ->
            v["type"].str().equals(kind, ignoreCase = true) && (!officialOnly || official(v))
        }?.get("key").str()
        return best("Trailer", true)
            ?: best("Trailer", false)
            ?: best("Teaser", true)
            ?: best("Teaser", false)
            ?: ""
    }

    /**
     * The age rating, from whichever country the phone is set to, falling back to the US.
     *
     * Films list certificates per release; series list them per country directly. An empty
     * answer is normal and is not worth a placeholder on the screen.
     */
    private fun tmdbCertificate(o: JsonObject): String {
        val here = runCatching { Locale.getDefault().country }.getOrNull().orEmpty()
        fun pick(list: List<JsonElement>, country: String): String? = list
            .firstOrNull { it.obj()?.get("iso_3166_1").str() == country }
            ?.obj()
            ?.let { row ->
                row["rating"].str()
                    ?: runCatching {
                        row["release_dates"]?.jsonArray
                            ?.mapNotNull { it.obj()?.get("certification").str() }
                            ?.firstOrNull { it.isNotBlank() }
                    }.getOrNull()
            }

        val rows = runCatching {
            (o["release_dates"].obj()?.get("results") ?: o["content_ratings"].obj()?.get("results"))
                ?.jsonArray.orEmpty()
        }.getOrNull().orEmpty()
        return (pick(rows, here) ?: pick(rows, "US")).orEmpty().trim()
    }

    /** Billed cast kept to what fits a row rather than a directory. */
    private const val CAST = 6

    /** Below this many votes a score says more about who turned up than about the title. */
    private const val MIN_VOTES = 50

    /** Faces are shown in a 72dp circle, so the small copy is the right one to ask for. */
    private const val FACES = "https://image.tmdb.org/t/p/w185"

    /**
     * The seasons the service names, in order, without the specials.
     *
     * Season zero is where the services file Christmas episodes, recaps and behind-the-scenes
     * reels, and they leave it out of the episode total. A grid built from it would disagree
     * with the count printed above it, so it is left out here too.
     */
    internal fun tmdbSeasons(o: JsonObject): List<Season> =
        runCatching {
            o["seasons"]?.jsonArray.orEmpty().mapNotNull { entry ->
                val s = entry.obj() ?: return@mapNotNull null
                val number = s["season_number"].int() ?: return@mapNotNull null
                val episodes = s["episode_count"].int() ?: 0
                if (number <= 0 || episodes <= 0) return@mapNotNull null
                Season(
                    number = number,
                    name = s["name"].str().orEmpty(),
                    episodes = episodes,
                    day = s["air_date"].str()
                        ?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() },
                )
            }.sortedBy { it.number }
        }.getOrDefault(emptyList())

    internal fun parseTmdbDetail(found: Found, text: String): Found {
        val o = tree(text)?.obj() ?: return found
        val total = o["number_of_episodes"].int() ?: 0
        val seasons = tmdbSeasons(o)
        val last = o["last_episode_to_air"].obj()
        val next = o["next_episode_to_air"].obj()

        // The service numbers the last aired episode WITHIN its season, so taking that number
        // as the series' progress is how Reacher came to have aired eight of its thirty-two.
        // With the seasons in hand it is the episodes before that season plus its number.
        val lastSeason = last?.get("season_number").int()
        val lastNo = last?.get("episode_number").int() ?: 0
        val aired = when {
            lastSeason == null -> lastNo
            else -> seasons.takeWhile { it.number < lastSeason }.sumOf { it.episodes } + lastNo
        }

        val due = next?.let { n ->
            val no = n["episode_number"].int() ?: return@let null
            val day = n["air_date"].str()?.let {
                runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull()
            }
            Due(
                id = "tmdb-${found.sourceId.substringAfterLast('/')}-e$no",
                label = "Episode $no",
                sub = o["networks"].obj()?.get("name").str() ?: "TMDB",
                day = day,
            )
        }
        // Named, and fuller than the numbers the search result carried, so they win where
        // the detail call answered at all. Falling back keeps a hand-typed or offline add
        // exactly as it was rather than blanking what search already worked out.
        val named = runCatching {
            o["genres"]?.jsonArray?.mapNotNull { it.obj()?.get("name").str() }
        }.getOrNull().orEmpty()

        // episode_run_time is a list because a show can have had several slot lengths, and it
        // is empty on plenty of newer entries. The last episode that actually aired carries its
        // own runtime and is the better answer when it is there.
        val slots = runCatching {
            o["episode_run_time"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }
        }.getOrNull().orEmpty().filter { it > 0 }
        val aLast = last?.get("runtime").int() ?: 0

        return tmdbPeople(
            o,
            found.copy(
                episodes = if (seasons.isNotEmpty()) seasons.sumOf { it.episodes }
                    else if (total > 0) total else found.episodes,
                aired = aired,
                seasons = seasons,
                dues = listOfNotNull(due),
                genres = Genres.fromNames(named).ifEmpty { found.genres },
                runtime = if (aLast > 0) aLast else slots.firstOrNull() ?: found.runtime,
            ),
        )
    }

    // ------------------------------------------------------------ refresh

    private val ONE = """
        query (${'$'}id: Int) {
          Media(id: ${'$'}id, type: ANIME) {
            id episodes duration format description(asHtml: false) genres
            title { romaji english }
            startDate { year }
            coverImage { large }
            nextAiringEpisode { episode airingAt }
            averageScore
            studios(isMain: true) { nodes { name } }
            staff(perPage: 4) { edges { role node { name { full } } } }
            characters(perPage: 6, sort: [ROLE, RELEVANCE]) {
              edges {
                node { name { full } image { medium } }
                voiceActors(language: JAPANESE) { name { full } image { medium } }
              }
            }
          }
        }
    """.trimIndent()

    /**
     * What the service says about a title today.
     *
     * Only the things that move are taken from the answer — how many episodes there are, how
     * many have aired, and when the next one lands. The name, the artwork, the rating, the
     * note and the status are the owner's business and are left exactly as they are, even if
     * the service has since renamed the thing.
     *
     * Returns the title unchanged when it came from nowhere, when the service cannot be
     * reached, or when nothing it said has altered, so the caller can count what really moved.
     */
    /**
     * Gives a title that came from a pasted list an identity on one of the catalogues.
     *
     * An imported row is a name and nothing else: no poster, no episode count, no dates and,
     * above all, no id to ask about later. [refresh] returns immediately on a title with no
     * id, so a pasted list could never gain a poster however many times it was checked. This
     * is the step that was missing: search for the name, and if a catalogue plainly has it,
     * adopt what it says and become an ordinary tracked title from then on.
     *
     * The match has to be the catalogue's own best answer and carry the same name, letter for
     * letter once case, punctuation and a leading article are set aside. Somebody's list is
     * full of things no catalogue has heard of, and a loose match would quietly turn one of
     * those into a different film, with that film's poster, episodes and dates on it. A row
     * left plain is the better of the two wrong answers, and the only reversible one.
     */
    /**
     * The outcome of one lookup, and whether it is worth asking for the next one.
     *
     * [stop] means nobody answered at all. It is not this title's failure, it is the sweep's:
     * the title after it would get the same non-answer. A loop that carries on here turns one
     * bad minute into sixty wasted requests and a list that looks exactly as though the whole
     * thing never worked.
     *
     * [busy] says which kind of silence it was, because "wait a moment" and "we could not
     * reach it" send somebody to look at two completely different things.
     */
    data class Identified(
        val title: Title,
        val stop: Boolean = false,
        val busy: Boolean = false,
    )

    suspend fun identify(title: Title): Identified = withContext(Dispatchers.IO) {
        if (title.sourceId.isNotBlank() || title.name.isBlank()) {
            return@withContext Identified(title)
        }
        val answer = runCatching { search(title.name) }.getOrNull()
            ?: return@withContext Identified(title)
        // Nobody actually answered -- every service was unreachable or rate-limiting us. That
        // is not this title's answer, so it is not marked as looked at and gets another go.
        // Marking it here is how a single evening without signal would have left a pasted
        // list painted for good: the sweep would skip it on every launch thereafter.
        if (answer.asked.isEmpty()) {
            return@withContext Identified(title, stop = true, busy = answer.busy.isNotEmpty())
        }
        // Somebody answered and had nothing. That is a real answer, so it is recorded; the
        // check in Settings ignores the mark for anyone who wants to try again anyway.
        val hit = answer.found.firstOrNull { sameName(it.name, title.name) }
            ?: return@withContext Identified(title.copy(looked = true))
        // The search answer alone has no episode list, no cast and no certificate; the detail
        // call is what a title added by hand from the Add screen already gets.
        val full = runCatching { detail(hit) }.getOrNull() ?: hit
        Identified(apply(
            title.copy(
                looked = true,
                source = full.source.label,
                sourceId = full.sourceId,
                kind = full.kind,
                // An imported row was taken for a one-episode series with none of them out,
                // which is why a pasted list read as sixty titles all airing. Zeroed here so
                // that [apply], which only ever lets a count rise, takes the catalogue's.
                episodes = if (full.kind == Kind.Film) 1 else 0,
                aired = 0,
                poster = full.poster.orEmpty(),
            ),
            full,
        ))
    }

    /**
     * How long to wait between titles when filling a whole imported list in.
     *
     * AniList allows ninety requests a minute and drops to thirty when it is unhappy, and one
     * title costs a search of both services and then a detail call. Back to back, sixty-six
     * titles are rate-limited within seconds and the rest of the list is left exactly as it
     * was. Slower and finishing beats fast and stopping at the fourth row.
     */
    const val PACE_MS = 400L

    /**
     * Same title, allowing for case, punctuation and spacing, and nothing else.
     *
     * An earlier version also ignored a leading "the", to let a list saying "Matrix" find
     * "The Matrix". It also made Heat and The Heat the same film, which they are not, and
     * silently put the wrong poster and the wrong year on one of them. The article stays.
     */
    internal fun sameName(a: String, b: String): Boolean = bareName(a) == bareName(b)

    private fun bareName(s: String): String = s
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()

    suspend fun refresh(title: Title): Title = withContext(Dispatchers.IO) {
        val source = Source.entries.firstOrNull { it.label == title.source }
        if (source == null || title.sourceId.isBlank()) return@withContext title
        if (source == Source.Tmdb && !tmdbConfigured) return@withContext title

        val fresh = runCatching {
            when (source) {
                Source.AniList -> parseAniListOne(
                    post(
                        ANILIST,
                        """{"query":${quote(ONE)},"variables":{"id":${title.sourceId.toInt()}}}""",
                    )
                )
                Source.Tmdb -> {
                    val bare = Found(source, title.sourceId, title.name, title.kind, null, null)
                    // A film used to be skipped here, having no episode counts to move. It has
                    // a running time, and that is what backfills every film added before the
                    // app asked for one.
                    // The same extras as a first add, so checking for new episodes is also
                    // what fills in the cast and the score on everything added before the app
                    // thought to ask for them.
                    if (title.kind == Kind.Film) {
                        parseTmdbFilm(bare, askTmdb(title.sourceId, extras(title.kind)))
                    } else {
                        parseTmdbDetail(bare, askTmdb(title.sourceId, extras(title.kind)))
                    }
                }
            }
        }.getOrNull() ?: return@withContext title

        apply(title, fresh)
    }

    /**
     * Folds a fresh answer into a title already being tracked.
     *
     * Episode counts only ever go up here. A service that momentarily answers with zero — mid
     * edit, or for a season that has just been split in two — would otherwise wipe out a count
     * somebody is watching against, and seen episodes would suddenly exceed the total.
     */
    internal fun apply(title: Title, fresh: Found): Title {
        // A film has no episodes to count. Both services describe one as a single-episode
        // work, and taking them at their word would mark every film on the wishlist as out
        // and waiting for you, released or not. Whether a film is out is what its date says,
        // which is the [Due] below, so the counters are left exactly where adding it put them.
        val episodes = if (title.isFilm) title.episodes else maxOf(title.episodes, fresh.episodes)
        val aired = if (title.isFilm) {
            title.aired
        } else {
            maxOf(title.aired, fresh.aired.coerceIn(0, episodes))
        }
        return title.copy(
            episodes = episodes,
            aired = aired,
            // A date that has moved is news, and [Due.movedFrom] is how the road says so.
            // A series with nothing scheduled genuinely has no dates left, so an empty answer
            // clears them. A film's one date is its release, and an empty answer there means
            // TMDB did not say -- which is not the same as the film having no release.
            dues = if (title.isFilm && fresh.dues.isEmpty()) title.dues else fresh.dues.map { d ->
                val before = title.dues.firstOrNull { it.id == d.id || it.label == d.label }
                if (before?.day != null && d.day != null && before.day != d.day) {
                    d.copy(movedFrom = before.movedFrom ?: before.day)
                } else {
                    d
                }
            },
            poster = fresh.poster?.takeIf { it.isNotBlank() } ?: title.poster,
            genres = fresh.genres.ifEmpty { title.genres },
            synopsis = fresh.overview.ifBlank { title.synopsis },
            // Only ever written when the service actually said a number. A service having a
            // quiet day must not turn a known running time back into a guess.
            runtime = if (fresh.runtime > 0) fresh.runtime else title.runtime,
            // The same rule for everything the title page shows: a refresh fills a gap in,
            // and a service that answers with nothing leaves what is already known alone.
            // [Title.rating] is not here at all -- it is yours, and no refresh touches it.
            score = if (fresh.score > 0) fresh.score else title.score,
            scoreVotes = if (fresh.scoreVotes > 0) fresh.scoreVotes else title.scoreVotes,
            madeBy = fresh.madeBy.ifBlank { title.madeBy },
            cast = fresh.cast.ifEmpty { title.cast },
            certificate = fresh.certificate.ifBlank { title.certificate },
            imdbId = fresh.imdbId.ifBlank { title.imdbId },
            trailer = fresh.trailer.ifBlank { title.trailer },
            // Asked and answered, whatever the answer was. A catalogue with no trailer for
            // something is a real answer, and re-asking it on every open is how a feature
            // that works becomes a request made a thousand times for nothing.
            detailed = true,
            seasons = fresh.seasons.ifEmpty { title.seasons },
        )
    }

    // ------------------------------------------------------------ plumbing

    private fun get(url: String, headers: Map<String, String> = emptyMap()): String =
        request("GET", url, null, headers)

    private fun post(url: String, body: String): String = request("POST", url, body)

    private fun request(
        method: String,
        url: String,
        body: String?,
        headers: Map<String, String> = emptyMap(),
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = method
            conn.connectTimeout = TIMEOUT
            conn.readTimeout = TIMEOUT
            conn.setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            // 429 is its own thing: the service is fine and is telling us to wait. Our own
            // proxy sends it, and so does AniList at 90 requests a minute.
            if (code == 429) throw TooMany()
            if (code !in 200..299) error("HTTP $code")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    /**
     * AniList's synopses carry markup even when asked for none: `<br>` between paragraphs and
     * the odd `<i>` around a Japanese term. Stripping tags and collapsing the runs of blank
     * lines they leave behind is the whole job; nothing here needs to understand HTML.
     */
    internal fun plain(html: String): String = html
        .replace(Regex("(?i)<br\\s*/?>"), "\n")
        .replace(Regex("(?i)</p>"), "\n\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#039;", "'")
        .replace("&lt;", "<").replace("&gt;", ">")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

    /** The response as JSON, or null when it was never JSON to begin with. */
    private fun tree(text: String): JsonElement? =
        runCatching { json.parseToJsonElement(text) }.getOrNull()

    private fun JsonElement?.obj(): JsonObject? = runCatching { this?.jsonObject }.getOrNull()
    private fun JsonElement?.str(): String? =
        runCatching { this?.jsonPrimitive?.content }.getOrNull()?.takeIf { it != "null" }
    private fun JsonElement?.int(): Int? = runCatching { this?.jsonPrimitive?.intOrNull }.getOrNull()
    private fun JsonElement?.long(): Long? =
        runCatching { this?.jsonPrimitive?.longOrNull }.getOrNull()

    private fun quote(s: String): String = buildString {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
        append('"')
    }
}
