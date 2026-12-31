package com.jinatra.cuelist.data

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** One act of marking something watched, kept so Your year can count rather than guess. */
@Serializable
data class Watch(val titleId: String, val day: Long, val episodes: Int)

/**
 * Everything CueList knows. Plain Kotlin with no Android or Compose types, because the rules
 * below — what is ready, what a mark does to a status, what the year adds up to — are the part
 * that has to be right, and they are only testable if nothing here needs a device.
 *
 * Immutable on purpose: the UI holds this in Compose state, so a change has to produce a new
 * value for the screen to recompose. Mutating a list in place would leave the road stale.
 */
@Serializable
data class Library(
    val titles: List<Title> = emptyList(),
    val events: List<Watch> = emptyList(),
) {

    fun byId(id: String): Title? = titles.firstOrNull { it.id == id }

    private fun replace(id: String, f: (Title) -> Title): Library =
        copy(titles = titles.map { if (it.id == id) f(it) else it })

    /**
     * Mark through to episode [n], or back to [n] - 1 when [n] is already the last one watched,
     * so the same tap both sets and unsets. Recorded in [events] only when it moves forward:
     * taking a mark back is a correction, not an evening's watching.
     */
    fun setSeen(id: String, n: Int, today: LocalDate): Library {
        val t = byId(id) ?: return this
        return setSeenTo(id, if (n == t.seen) n - 1 else n, today)
    }

    /**
     * Set the count outright, with none of [setSeen]'s tap-the-same-square-to-undo trick.
     *
     * What marking a whole season needs. Undoing a season is a different target, not the same
     * tap again, so the trick would get in the way rather than help.
     */
    fun setSeenTo(id: String, n: Int, today: LocalDate): Library {
        val t = byId(id) ?: return this
        val target = n
        val next = t.withSeen(target)
        val gained = next.seen - t.seen
        val withTitle = replace(id) { next }
        return if (gained > 0) {
            withTitle.copy(events = events + Watch(id, today.toEpochDay(), gained))
        } else {
            withTitle
        }
    }

    /** For a film: seen or not. */
    fun toggleFilm(id: String, today: LocalDate): Library {
        val t = byId(id) ?: return this
        return setSeen(id, if (t.seen > 0) 0 else 1, today)
    }

    fun setStatus(id: String, status: Status): Library = replace(id) { t ->
        when (status) {
            // Dropping or shelving leaves your progress alone; finishing means all of it.
            Status.Watched -> t.copy(status = status, seen = t.episodes)
            else -> t.copy(status = status)
        }
    }

    /** Tapping the star you already gave clears the rating rather than being a dead tap. */
    fun setRating(id: String, stars: Int): Library = replace(id) { t ->
        t.copy(rating = if (t.rating == stars) 0 else stars)
    }

    /** Whether this title rings the evening before it airs. */
    fun setRemind(id: String, on: Boolean): Library =
        copy(titles = titles.map { if (it.id == id) it.copy(remind = on) else it })

    fun setWhere(id: String, where: String): Library = replace(id) { it.copy(where = where) }

    fun add(title: Title): Library = copy(titles = titles + title)

    /**
     * The genres actually present, with how many titles carry each.
     *
     * Built from the library rather than from [Genres.offered] wholesale, so the filter row
     * never offers a word that would return nothing. In [Genres.offered]'s order, so the row
     * does not reshuffle itself every time a title is added.
     */
    fun genresPresent(): List<Pair<String, Int>> =
        Genres.offered.mapNotNull { g ->
            val n = titles.count { g in it.genres }
            if (n == 0) null else g to n
        }

    fun inGenre(genre: String): List<Title> = titles.filter { genre in it.genres }

    /* ------------------------------------------------------ lists of your own */

    /** Every list you have made, with how many titles are on it, in name order. */
    fun lists(): List<Pair<String, Int>> =
        titles.flatMap { it.lists }
            .groupBy { it.lowercase() }
            .map { (_, spellings) -> spellings.first() to spellings.size }
            .sortedBy { it.first.lowercase() }

    fun inList(name: String): List<Title> =
        titles.filter { t -> t.lists.any { it.equals(name, ignoreCase = true) } }
            .sortedWith(compareBy({ it.status.ordinal }, { it.name }))

    /**
     * Put a title on a list, making the list if it is new.
     *
     * Matching ignores case, so typing "rewatch" when "Rewatch" exists adds to the one you
     * already have rather than quietly making a second list beside it with the same name.
     */
    fun addToList(id: String, raw: String): Library {
        val name = cleanListName(raw)
        if (name.isEmpty()) return this
        val spelling = titles.flatMap { it.lists }
            .firstOrNull { it.equals(name, ignoreCase = true) } ?: name
        return replace(id) { t ->
            if (t.lists.any { it.equals(spelling, ignoreCase = true) }) t
            else t.copy(lists = t.lists + spelling)
        }
    }

    fun removeFromList(id: String, name: String): Library = replace(id) { t ->
        t.copy(lists = t.lists.filterNot { it.equals(name, ignoreCase = true) })
    }

    fun renameList(from: String, raw: String): Library {
        val to = cleanListName(raw)
        if (to.isEmpty()) return this
        return copy(titles = titles.map { t ->
            t.copy(
                lists = t.lists
                    .map { if (it.equals(from, ignoreCase = true)) to else it }
                    .distinctBy { it.lowercase() },
            )
        })
    }

    /** Deleting a list takes the name off every title. Nothing else about them changes. */
    fun deleteList(name: String): Library = copy(titles = titles.map { t ->
        t.copy(lists = t.lists.filterNot { it.equals(name, ignoreCase = true) })
    })

    /**
     * Puts a batch of freshly-looked-up titles back, keeping anything not in the batch.
     *
     * By id rather than by position, because the list may have been edited while the services
     * were being asked — a title removed mid-check simply is not put back.
     */
    fun merge(fresh: Map<String, Title>): Library =
        copy(titles = titles.map { fresh[it.id] ?: it })


    fun remove(id: String): Library =
        copy(titles = titles.filterNot { it.id == id }, events = events.filterNot { it.titleId == id })

    fun countOf(status: Status): Int = titles.count { it.status == status }

    fun filtered(status: Status?): List<Title> =
        (if (status == null) titles else titles.filter { it.status == status })
            .sortedWith(compareBy({ it.status.ordinal }, { it.name }))

    /** Matches on the name only. A search that also matched notes would surprise people. */
    fun search(query: String): List<Title> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return titles.filter { it.dues.isNotEmpty() || it.ready > 0 }
        return titles.filter { it.name.lowercase().contains(q) }
    }

    fun road(today: LocalDate): List<Stop> = Road.stops(titles, today)

    fun stats(today: LocalDate): Stats {
        val episodes = titles.filterNot { it.isFilm }.sumOf { it.seen }
        val films = titles.filter { it.isFilm }.sumOf { it.seen }
        // What you got to the end of, by what it is. A dropped title is not finished however
        // far you got, and marking something Watched sets seen to the full count, so the two
        // tests agree rather than double-counting.
        val done = titles
            .filter { it.status != Status.Dropped && (it.finished || it.status == Status.Watched) }
            .groupingBy { it.kind }
            .eachCount()
        val thisYear = today.year
        val months = events
            .filter { LocalDate.ofEpochDay(it.day).year == thisYear }
            .groupBy { LocalDate.ofEpochDay(it.day).monthValue }
            .mapValues { (_, v) -> v.sumOf { it.episodes } }
            .toSortedMap()
            .map { (m, n) -> MONTH_NAMES[m - 1] to n }
        val services = titles
            .filter { it.where.isNotBlank() && it.seen > 0 }
            .groupBy { it.where }
            .mapValues { (_, v) -> v.sumOf { it.seen } }
            .toList()
            .sortedByDescending { it.second }
        return Stats(
            episodes = episodes,
            films = films,
            done = done,
            wishlist = countOf(Status.Wishlist),
            minutes = titles.sumOf { it.seen * minutesEach(it) },
            // Whether every title you have actually watched came with a real running time. The
            // screen hedges -- "roughly" -- only while something is still being guessed at.
            measured = titles.none { it.seen > 0 && it.runtime <= 0 },
            months = months,
            services = services,
        )
    }

    companion object {
        /**
         * What one episode costs when nobody has said.
         *
         * Both services are now asked for a running time and [Title.runtime] holds the answer,
         * so these are the fallback and not the rule. They still matter: a title typed in by
         * hand has no service to ask, and anything added before the app asked carries nothing
         * until it is refreshed.
         *
         * The usual broadcast slots, less adverts: a half-hour for anime and cartoons, an hour
         * for drama. A rate per kind is a guess, but a far better one than a single number --
         * charging a 24-minute anime episode and an hour-long drama the same was wrong in both
         * directions at once.
         */
        const val EPISODE_MINUTES = 42
        const val ANIME_MINUTES = 24
        const val CARTOON_MINUTES = 22
        const val WEB_MINUTES = 35
        const val FILM_MINUTES = 118

        /** What the service said, or the rate for its kind when it said nothing. */
        fun minutesEach(title: Title): Int =
            if (title.runtime > 0) title.runtime else rateFor(title.kind)

        fun rateFor(kind: Kind): Int = when (kind) {
            Kind.Film -> FILM_MINUTES
            Kind.Anime -> ANIME_MINUTES
            Kind.Cartoon -> CARTOON_MINUTES
            Kind.WebSeries -> WEB_MINUTES
            Kind.Series -> EPISODE_MINUTES
        }

        /**
         * Long enough for "Saturday night with Mum", short enough that a chip never has to
         * wrap or be cut off mid-word on a narrow phone.
         */
        const val LIST_NAME_MAX = 24

        fun cleanListName(raw: String): String =
            raw.trim().replace(Regex("\\s+"), " ").take(LIST_NAME_MAX).trim()

        val MONTH_NAMES = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December",
        )
    }
}

data class Stats(
    val episodes: Int,
    val films: Int,
    /** How many of each kind you got to the end of. A kind you have finished none of is absent. */
    val done: Map<Kind, Int>,
    /** True when every title you have watched carried a real running time, so [hours] is counted. */
    val measured: Boolean,
    val wishlist: Int,
    val minutes: Int,
    val months: List<Pair<String, Int>>,
    val services: List<Pair<String, Int>>,
) {
    val hours: Int get() = minutes / 60
}
