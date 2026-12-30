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
 * **AniList needs no key and works in every build.** TMDB needs one, and a key compiled into a
 * release APK is a key given away, so `TMDB_API_KEY` is filled from git-ignored local
 * properties for debug builds and is deliberately empty in a release. The app says which
 * services answered rather than pretending the gap is "no results": a search that found no
 * films because nobody supplied a TMDB key is a different thing from a search that found none.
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
            poster = poster.orEmpty(),
            dues = dues,
        )
    }

    /** What a search came back with, and which services were able to answer it. */
    data class Results(
        val found: List<Found>,
        val asked: List<Source>,
        val failed: List<Source>,
    ) {
        val tmdbMissing: Boolean get() = Source.Tmdb !in asked
    }

    val tmdbConfigured: Boolean get() = BuildConfig.TMDB_API_KEY.isNotBlank()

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

        val failed = buildList {
            if (anime.isFailure) add(Source.AniList)
            if (films.isFailure && tmdbConfigured) add(Source.Tmdb)
        }
        val all = anime.getOrDefault(emptyList()) + films.getOrDefault(emptyList())
        return Results(merge(all, q), asked - failed.toSet(), failed)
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
              id episodes format description(asHtml: false)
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

        return media.mapNotNull { node ->
            val m = node.obj() ?: return@mapNotNull null
            val titles = m["title"].obj()
            val name = (titles?.get("english").str() ?: titles?.get("romaji").str())
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null

            val format = m["format"].str().orEmpty()
            // An anime film is a film: it has a date you saw it, not an episode counter. Giving
            // it Kind.Anime would make the title screen offer "Episode 0 of 1".
            val kind = if (format == "MOVIE") Kind.Film else Kind.Anime
            val total = m["episodes"].int() ?: 0

            val next = m["nextAiringEpisode"].obj()
            val nextNo = next?.get("episode").int()
            val airingAt = next?.get("airingAt").long()

            Found(
                source = Source.AniList,
                sourceId = m["id"].int()?.toString() ?: return@mapNotNull null,
                name = name.trim(),
                kind = kind,
                year = m["startDate"].obj()?.get("year").int(),
                poster = m["coverImage"].obj()?.get("large").str(),
                overview = plain(m["description"].str().orEmpty()),
                // Everything before the one that is next has aired. With nothing scheduled the
                // series is either finished or not started, and the total is the honest answer.
                episodes = total,
                aired = if (nextNo != null) (nextNo - 1).coerceAtLeast(0) else total,
                dues = listOfNotNull(
                    if (nextNo != null && airingAt != null) Due(
                        id = "al-${m["id"].int()}-e$nextNo",
                        label = "Episode $nextNo",
                        sub = "AniList",
                        day = airingAt / 86_400L,
                    ) else null
                ),
            )
        }
    }

    // ---------------------------------------------------------------- tmdb

    private const val TMDB = "https://api.themoviedb.org/3"
    private const val IMAGES = "https://image.tmdb.org/t/p/w500"

    private fun tmdb(q: String): List<Found> {
        val url = "$TMDB/search/multi?api_key=${BuildConfig.TMDB_API_KEY}" +
            "&include_adult=false&query=${enc(q)}"
        return parseTmdb(get(url))
    }

    internal fun parseTmdb(text: String): List<Found> {
        val results = tree(text)?.obj()?.get("results")
            ?.let { runCatching { it.jsonArray }.getOrNull() } ?: return emptyList()

        return results.mapNotNull { node ->
            val r = node.obj() ?: return@mapNotNull null
            val type = r["media_type"].str()
            if (type != "movie" && type != "tv") return@mapNotNull null
            val name = (r["title"].str() ?: r["name"].str())?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val date = r["release_date"].str() ?: r["first_air_date"].str()

            // TMDB has no "cartoon" type. Genre 16 is Animation, which is what the brief means
            // by cartoons; anything else scripted is a series. Anime is AniList's job.
            val animated = runCatching {
                r["genre_ids"]?.jsonArray?.any { it.jsonPrimitive.intOrNull == 16 }
            }.getOrNull() ?: false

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
            )
        }
    }

    private fun tmdbDetail(found: Found): Found {
        if (found.kind == Kind.Film) return found
        val text = get("$TMDB/${found.sourceId}?api_key=${BuildConfig.TMDB_API_KEY}")
        return parseTmdbDetail(found, text)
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
        return found.copy(
            episodes = if (total > 0) total else found.episodes,
            aired = last,
            dues = listOfNotNull(due),
        )
    }

    // ------------------------------------------------------------ plumbing

    private fun get(url: String): String = request("GET", url, null)

    private fun post(url: String, body: String): String = request("POST", url, body)

    private fun request(method: String, url: String, body: String?): String {
        val conn = (URL(url).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = method
            conn.connectTimeout = TIMEOUT
            conn.readTimeout = TIMEOUT
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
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
