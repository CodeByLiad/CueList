package com.jinatra.cuelist.data

/**
 * The words on the ticket.
 *
 * Kept out of the screen so the one judgement here -- which counts earn a line, and what the
 * stub says when there is nothing to say -- can be tested without a device, the same way the
 * road's wording is.
 */
object Stub {

    /**
     * The order the kinds are billed in, and the words for them.
     *
     * Anime, series and films always have a line, because a ticket with a different number of
     * rows every time you open it is not a ticket. The other two kinds earn theirs by being
     * watched: most people have no cartoons, and a permanent "CARTOONS 0" is a reproach.
     */
    private val ALWAYS = listOf(Kind.Anime, Kind.Series, Kind.Film)

    private val ORDER = listOf(Kind.Anime, Kind.Series, Kind.WebSeries, Kind.Cartoon, Kind.Film)

    private fun label(kind: Kind): String = when (kind) {
        Kind.Anime -> "ANIME"
        Kind.Series -> "SERIES"
        Kind.WebSeries -> "WEB SERIES"
        Kind.Cartoon -> "CARTOONS"
        Kind.Film -> "FILMS"
    }

    /** Whether anything at all has happened this year, which decides figures or dashes. */
    fun used(stats: Stats): Boolean = stats.done.values.sum() > 0 || stats.minutes > 0

    /**
     * The stub's lines, in order, ending with the hours.
     *
     * The counts are things finished, not episodes: an episode tally is the smaller
     * achievement wearing the bigger number, and the episodes are already drawn as the barcode.
     */
    fun rows(stats: Stats): List<Pair<String, String>> {
        val live = used(stats)
        val kinds = ORDER.filter { it in ALWAYS || (stats.done[it] ?: 0) > 0 }
        val counts = kinds.map { label(it) to if (live) "${stats.done[it] ?: 0}" else "\u2014" }
        // The hedge is dropped the moment nothing is being guessed at. Saying "roughly" over a
        // figure that was actually counted is its own small dishonesty, and the word is what
        // tells somebody which of the two they are looking at.
        val hours = if (stats.measured) "HOURS" else "HOURS, ROUGHLY"
        return counts + (hours to if (live) "${stats.hours}" else "\u2014")
    }

    /** The small print under the counts. */
    fun fine(stats: Stats): String {
        if (!used(stats)) return "NO BEST MONTH \u00b7 NOWHERE YET"
        val best = stats.months.maxByOrNull { it.second }
        val where = stats.services.firstOrNull()?.first
        return listOfNotNull(
            best?.let { "BEST MONTH ${it.first.uppercase()}" },
            where?.let { "MOSTLY ON ${it.uppercase()}" },
        ).joinToString(" \u00b7 ").ifBlank { "NO BEST MONTH \u00b7 NOWHERE YET" }
    }
}
