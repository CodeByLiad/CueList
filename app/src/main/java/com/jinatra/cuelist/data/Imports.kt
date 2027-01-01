package com.jinatra.cuelist.data

/**
 * Reading a list someone already keeps somewhere else.
 *
 * Pasting one title per line always worked, but nobody keeps their list that way: they keep it
 * on MyAnimeList or IMDb, and what those give you is a file. So the same entry point now takes
 * the file itself and works out what it is, rather than asking somebody to flatten an export
 * into a column of names by hand and lose their episode counts doing it.
 *
 * Plain Kotlin, no Android XML or CSV classes, so every rule below is unit-testable.
 */
object Imports {

    enum class Format(val label: String) {
        Mal("a MyAnimeList export"),
        Imdb("an IMDb export"),
        Letterboxd("a Letterboxd export"),
        Table("a spreadsheet export"),
        Lines("a plain list"),
    }

    /** One row of somebody else's list, before it becomes a [Title]. */
    data class Incoming(
        val name: String,
        val kind: Kind,
        val status: Status,
        val episodes: Int = 1,
        val seen: Int = 0,
        val rating: Int = 0,
        /**
         * The day you watched it, as an epoch day, where the export says.
         *
         * Letterboxd's diary keeps one, and it is the only export that does. Carrying it
         * through is what lets somebody arrive with years of history already on the diary
         * rather than an empty calendar that only starts filling from today.
         */
        val watchedOn: Long? = null,
    ) {
        fun toTitle(taken: Set<String>, note: String): Title {
            val total = episodes.coerceAtLeast(1)
            val watched = seen.coerceIn(0, total)
            return Title(
                id = Catalog.idFor(name, taken),
                name = name,
                kind = kind,
                art = Catalog.artFor(name),
                status = status,
                episodes = total,
                // What has aired is not in anybody's export. Taking what you have watched as
                // the floor is the one safe reading: it cannot claim an episode exists that
                // you have not already seen, and "Check for new episodes" fixes the rest for
                // any title the services recognise.
                aired = watched,
                seen = watched,
                rating = rating,
                note = note,
            )
        }
    }

    data class Parsed(val format: Format, val items: List<Incoming>, val skipped: Int)

    fun parse(text: String): Parsed = when {
        looksLikeMal(text) -> mal(text)
        looksLikeImdb(text) -> imdb(text)
        looksLikeLetterboxd(text) -> letterboxd(text)
        text.lineSequence().any { it.contains(',') } -> table(text)
        else -> lines(text)
    }

    /* ------------------------------------------------------------- detection */

    private fun looksLikeMal(text: String): Boolean =
        text.take(2000).contains("<myanimelist", ignoreCase = true)

    private fun looksLikeImdb(text: String): Boolean {
        val head = text.lineSequence().firstOrNull()?.lowercase() ?: return false
        return head.contains("title type") || (head.contains("const") && head.contains("title"))
    }

    /* ---------------------------------------------------------- MyAnimeList */

    private val ANIME = Regex("<anime>(.*?)</anime>", RegexOption.DOT_MATCHES_ALL)

    private fun tag(block: String, name: String): String? =
        Regex("<$name>(.*?)</$name>", RegexOption.DOT_MATCHES_ALL)
            .find(block)?.groupValues?.get(1)
            ?.removeSurrounding("<![CDATA[", "]]>")
            ?.let(::unescape)
            ?.trim()

    private fun mal(text: String): Parsed {
        var skipped = 0
        val items = ANIME.findAll(text).mapNotNull { m ->
            val block = m.groupValues[1]
            val name = tag(block, "series_title")?.takeIf { it.isNotBlank() }
            if (name == null) { skipped++; return@mapNotNull null }
            Incoming(
                name = name,
                // An anime film is a film: it gets a watched date rather than an episode
                // counter, which is the same rule the services are read with.
                kind = if (tag(block, "series_type").equals("Movie", true)) Kind.Film else Kind.Anime,
                status = malStatus(tag(block, "my_status")),
                episodes = tag(block, "series_episodes")?.toIntOrNull() ?: 1,
                seen = tag(block, "my_watched_episodes")?.toIntOrNull() ?: 0,
                rating = stars(tag(block, "my_score")?.toIntOrNull() ?: 0),
            )
        }.toList()
        return Parsed(Format.Mal, items, skipped)
    }

    /** Every Letterboxd export carries its own URI column, which nothing else does. */
    private fun looksLikeLetterboxd(text: String): Boolean =
        text.lineSequence().firstOrNull()?.lowercase()?.contains("letterboxd uri") == true

    /* ---------------------------------------------------------- Letterboxd */

    private fun letterboxd(text: String): Parsed {
        val rows = rows(text)
        if (rows.isEmpty()) return Parsed(Format.Letterboxd, emptyList(), 0)
        val head = rows.first().map { it.trim().lowercase() }
        val nameAt = head.indexOf("name").takeIf { it >= 0 } ?: 1
        val rateAt = head.indexOf("rating")
        // diary.csv carries both: "Date" is when the entry was written, "Watched Date" is
        // when you actually saw it, and they differ whenever somebody logs a film days later.
        // The second is the true one, so it wins where the file has it.
        val dayAt = head.indexOf("watched date").takeIf { it >= 0 } ?: head.indexOf("date")

        var skipped = 0
        val items = rows.drop(1).mapNotNull { row ->
            val name = row.getOrNull(nameAt)?.trim().orEmpty()
            if (name.isBlank()) { skipped++; return@mapNotNull null }
            // Letterboxd rates out of five in halves. Rounding up is the kinder reading of a
            // half star and keeps a 0.5 from becoming a nought, which would read as unrated.
            val raw = row.getOrNull(rateAt)?.trim()?.toDoubleOrNull()
            val rating = raw?.let { Math.ceil(it).toInt().coerceIn(1, 5) } ?: 0
            val day = dayOf(row.getOrNull(dayAt)?.trim())
            // watchlist.csv is things you have not seen; everything else is a log of things
            // you have. A date or a rating is what tells them apart, since only the watchlist
            // has neither beyond the day it was added -- and for that file the column is
            // "Date", which is why a rating alone is enough to count as watched.
            val seen = rating > 0 || head.contains("watched date") || head.contains("rewatch")
            Incoming(
                name = name,
                kind = Kind.Film,                  // Letterboxd is films, and only films
                status = if (seen) Status.Watched else Status.Wishlist,
                episodes = 1,
                seen = if (seen) 1 else 0,
                rating = rating,
                watchedOn = if (seen) day else null,
            )
        }
        return Parsed(Format.Letterboxd, items, skipped)
    }

    /** "2024-03-17" as an epoch day, or null for anything else. */
    private fun dayOf(s: String?): Long? {
        val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(s?.trim().orEmpty()) ?: return null
        return runCatching {
            java.time.LocalDate.of(
                m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(),
            ).toEpochDay()
        }.getOrNull()
    }

    private fun malStatus(s: String?): Status = when (s?.trim()?.lowercase()) {
        "watching" -> Status.Watching
        "completed" -> Status.Watched
        "on-hold", "on hold" -> Status.OnHold
        "dropped" -> Status.Dropped
        else -> Status.Wishlist           // "Plan to Watch", and anything unrecognised
    }

    /* ----------------------------------------------------------------- IMDb */

    private fun imdb(text: String): Parsed {
        val rows = rows(text)
        if (rows.isEmpty()) return Parsed(Format.Imdb, emptyList(), 0)
        val head = rows.first().map { it.trim().lowercase() }
        val nameAt = head.indexOf("title").takeIf { it >= 0 } ?: 0
        val typeAt = head.indexOf("title type")
        val rateAt = head.indexOf("your rating")

        var skipped = 0
        val items = rows.drop(1).mapNotNull { row ->
            val name = row.getOrNull(nameAt)?.trim().orEmpty()
            if (name.isBlank()) { skipped++; return@mapNotNull null }
            val kind = imdbKind(row.getOrNull(typeAt)?.trim())
            // A single episode is not a title you track; a game is not one at all.
            if (kind == null) { skipped++; return@mapNotNull null }
            val rating = stars(row.getOrNull(rateAt)?.trim()?.toIntOrNull() ?: 0)
            Incoming(
                name = name,
                kind = kind,
                // IMDb does not record whether you watched something, only whether you rated
                // it. A rating is the closest thing to a statement that you have seen it.
                status = if (rating > 0) Status.Watched else Status.Wishlist,
                episodes = 1,
                seen = if (rating > 0) 1 else 0,
                rating = rating,
            )
        }
        return Parsed(Format.Imdb, items, skipped)
    }

    private fun imdbKind(type: String?): Kind? = when (type?.lowercase()) {
        "movie", "short", "tvmovie", "tv movie", "video", "tvshort", "tv short" -> Kind.Film
        "tvseries", "tv series", "tvminiseries", "tv mini series" -> Kind.Series
        "tvspecial", "tv special" -> Kind.Film
        null, "" -> Kind.Series                // no type column at all: assume a series
        else -> null                            // tvEpisode, videoGame, podcast and the rest
    }

    /* -------------------------------------------------- anything else tabular */

    private fun table(text: String): Parsed {
        val rows = rows(text)
        val names = rows.mapNotNull { it.firstOrNull()?.trim()?.takeIf { n -> n.isNotBlank() } }
        // A spreadsheet almost always opens with a header. Dropping it when it looks like one
        // is better than adding a title called "Name".
        val body = if (names.firstOrNull()?.lowercase() in HEADERS) names.drop(1) else names
        return Parsed(Format.Table, body.map { plain(it) }, 0)
    }

    private val HEADERS = setOf("title", "name", "titles", "names", "show", "movie", "film")

    private fun lines(text: String): Parsed =
        Parsed(Format.Lines, text.lines().map { it.trim() }.filter { it.isNotBlank() }.map(::plain), 0)

    private fun plain(name: String) = Incoming(name, Kind.Series, Status.Wishlist)

    /* ---------------------------------------------------------------- helpers */

    /** 1..10 as every one of these keeps it, to the 1..5 CueList shows. */
    internal fun stars(outOfTen: Int): Int =
        if (outOfTen <= 0) 0 else ((outOfTen + 1) / 2).coerceIn(1, 5)

    /**
     * A comma-separated file, read properly.
     *
     * Splitting on commas is what the paste box did, and it truncates every title with a comma
     * in it — "Crouching Tiger, Hidden Dragon" became "Crouching Tiger". Quotes are the whole
     * reason the format works, so they are honoured here, newlines inside them included.
     */
    internal fun rows(text: String): List<List<String>> {
        val out = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    cell.append('"'); i++
                }
                c == '"' -> quoted = !quoted
                !quoted && c == ',' -> { row.add(cell.toString()); cell.setLength(0) }
                !quoted && c == '\n' -> {
                    row.add(cell.toString()); cell.setLength(0)
                    out.add(row); row = mutableListOf()
                }
                !quoted && c == '\r' -> Unit
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); out.add(row) }
        return out.filterNot { it.size == 1 && it[0].isBlank() }
    }

    internal fun unescape(s: String): String = s
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#039;", "'")
        .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">")
}
