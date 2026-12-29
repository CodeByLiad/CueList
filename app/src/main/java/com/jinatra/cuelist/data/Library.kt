package com.jinatra.cuelist.data

/**
 * What the user has actually watched, and what the Now Watching bar should therefore offer.
 *
 * This is deliberately plain Kotlin with no Android or Compose types, because the next-up rule
 * is the one piece of logic the whole design rests on and it needs to be unit-testable: a bar
 * that is on screen at all times has to be right in every state, including the one where the
 * next episode has not aired and the one where nothing is left.
 */
data class Library(
    val titles: List<Title> = Catalog.all,
    val watched: Set<String> = defaultWatched(),
) {
    fun key(title: Title, episode: Episode) = "${title.id}:${episode.season}-${episode.number}"

    fun isWatched(title: Title, episode: Episode) = key(title, episode) in watched

    /**
     * Immutable on purpose: the UI holds this in Compose state, so a change has to produce a new
     * value for the screen to recompose. Mutating a set in place would leave the bar stale.
     */
    fun setWatched(title: Title, episode: Episode, value: Boolean): Library {
        val k = key(title, episode)
        return copy(watched = if (value) watched + k else watched - k)
    }

    fun toggle(title: Title, episode: Episode): Library =
        setWatched(title, episode, !isWatched(title, episode))

    fun watchedCount(title: Title, season: Int): Int =
        title.seasons[season].orEmpty().count { isWatched(title, it) }

    /** The next episode in running order that has not been watched, aired or not. */
    fun nextEpisode(title: Title): Episode? =
        title.episodes.firstOrNull { !isWatched(title, it) }

    /**
     * What the bar shows. Null when the title is finished — the caller renders that state rather
     * than being handed a fabricated episode.
     */
    fun nextUp(): NextUp? {
        val title = titles.firstOrNull { it.status == Status.Watching && nextEpisode(it) != null }
            ?: return null
        val episode = nextEpisode(title) ?: return null
        return NextUp(title, episode, markable = episode.aired)
    }

    /** Progress through the season the next unwatched episode belongs to. */
    fun seasonProgress(title: Title, season: Int): Pair<Int, Int> =
        watchedCount(title, season) to title.seasons[season].orEmpty().size

    companion object {
        /**
         * Severance is seven episodes into a ten-episode season with two still unaired, so the
         * bar runs out of markable episodes part-way through. That is the state worth starting
         * in: it is the one that is easy to get wrong.
         */
        fun defaultWatched(): Set<String> = buildSet {
            (1..9).forEach { add("severance:1-$it") }
            (1..7).forEach { add("severance:2-$it") }
            (1..22).forEach { add("frieren:1-$it") }
            (1..9).forEach { add("arcane:1-$it") }
            (1..6).forEach { add("arcane:2-$it") }
        }
    }
}

data class NextUp(val title: Title, val episode: Episode, val markable: Boolean) {
    /** "S2 E8" where the title carries seasons, "E23" where it does not. */
    fun code(): String =
        if (title.showSeason) "S${episode.season} E${episode.number}" else "E${episode.number}"
}
