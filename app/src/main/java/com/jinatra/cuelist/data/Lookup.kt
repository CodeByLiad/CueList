package com.jinatra.cuelist.data

import com.jinatra.cuelist.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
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
    ) {
        /** What the row says under the name: "Anime · 2023 · AniList". */
        val line: String
            get() = listOfNotNull(kind.label, year?.toString(), source.label)
                .joinToString(" \u00b7 ")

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
     */
    internal fun merge(all: List<Found>, query: String): List<Found> {
        val q = query.trim().lowercase()
        val seen = mutableSetOf<String>()
        return all
            .sortedWith(
                compareByDescending<Found> { it.name.lowercase() == q }
                    .thenByDescending { it.name.lowercase().startsWith(q) }
                    .thenByDescending { it.source == Source.AniList }
                    .thenByDescending { it.year ?: 0 }
            )
            .filter { seen.add(it.name.lowercase().trim() + "|" + (it.year ?: 0)) }
            .take(25)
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
    private fun askTmdb(path: String, extra: String = ""): String =
        if (tmdbKey.isNotBlank()) {
            get("$TMDB/$path?api_key=$tmdbKey$extra")
        } else {
            get(
                "$tmdbProxy?path=${enc(path)}$extra",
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

        // Joined with %7C, which is "|": TMDB reads a comma as AND, so four genres sent
        // that way asks for the one film that is action, comedy, horror and science fiction
        // at once -- which really does return Sharknado, and did.
        val films = use.mapNotNull { Genres.filmId(it) }.distinct().take(4)
        val series = use.mapNotNull { Genres.tvId(it) }.distinct().take(4)

        val got = mutableListOf<Found>()
        if (films.isNotEmpty()) {
            runCatching {
                got += parseTmdb(
                    askTmdb("discover/movie", "&with_genres=" + films.joinToString("%7C")),
                    assume = "movie",
                )
            }
        }
        if (series.isNotEmpty()) {
            runCatching {
                got += parseTmdb(
                    askTmdb("discover/tv", "&with_genres=" + series.joinToString("%7C")),
                    assume = "tv",
                )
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

    private fun tmdb(q: String): List<Found> =
        parseTmdb(askTmdb("search/multi", "&include_adult=false&query=${enc(q)}"))

    /**
     * [assume] is the kind to take a result for when it does not say.
     *
     * search/multi tags every result with media_type because it mixes them. discover does
     * not: the caller asked one endpoint for films or series, so TMDB sees no need to repeat
     * it, and without this every discover result would be silently dropped as untyped.
     */
    internal fun parseTmdb(text: String, assume: String? = null): List<Found> {
        val results = tree(text)?.obj()?.get("results")
            ?.let { runCatching { it.jsonArray }.getOrNull() } ?: return emptyList()

        return results.mapNotNull { node ->
            val r = node.obj() ?: return@mapNotNull null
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

    private fun tmdbDetail(found: Found): Found =
        if (found.kind == Kind.Film) parseTmdbFilm(found, askTmdb(found.sourceId))
        else parseTmdbDetail(found, askTmdb(found.sourceId))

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
        return found.copy(
            runtime = (o["runtime"].int() ?: 0).coerceAtLeast(0),
            dues = dated.ifEmpty { found.dues },
            genres = Genres.fromNames(named).ifEmpty { found.genres },
        )
    }

    internal fun parseTmdbDetail(found: Found, text: String): Found {
        val o = tree(text)?.obj() ?: return found
        val total = o["number_of_episodes"].int() ?: 0
        val last = o["last_episode_to_air"].obj()?.get("episode_number").int() ?: 0
        val next = o["next_episode_to_air"].obj()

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
        val aLast = o["last_episode_to_air"].obj()?.get("runtime").int() ?: 0

        return found.copy(
            episodes = if (total > 0) total else found.episodes,
            aired = last,
            dues = listOfNotNull(due),
            genres = Genres.fromNames(named).ifEmpty { found.genres },
            runtime = if (aLast > 0) aLast else slots.firstOrNull() ?: found.runtime,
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
                    if (title.kind == Kind.Film) parseTmdbFilm(bare, askTmdb(title.sourceId))
                    else parseTmdbDetail(bare, askTmdb(title.sourceId))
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
