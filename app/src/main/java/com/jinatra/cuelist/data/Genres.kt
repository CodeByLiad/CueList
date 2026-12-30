package com.jinatra.cuelist.data

/**
 * The genre names the app knows, and how to get them out of what the services send.
 *
 * TMDB sends numbers, not names, and the mapping lives in an endpoint of its own. That
 * endpoint is not worth a network call: the lists below are TMDB's published ones and have
 * not changed in years, they are the same for everybody, and hardcoding them means a title
 * added with no connection still knows what it is. If TMDB ever adds one, an unknown number
 * is dropped rather than shown as a number, which is the right failure.
 *
 * AniList is simpler: it sends names already, and they are close enough to these that no
 * translation table is needed.
 *
 * One list, not one per medium. TMDB splits film and television genres and gives them
 * different numbers for near-identical things -- 28 "Action" against 10759 "Action &
 * Adventure", 878 "Science Fiction" against 10765 "Sci-Fi & Fantasy". Keeping that split
 * would mean a person who picked Action saw no series, which is not what they asked for, so
 * both sides map onto the same handful of words.
 */
object Genres {

    /** What the onboarding offers, in the order it offers them. */
    val offered: List<String> = listOf(
        "Action", "Adventure", "Animation", "Comedy", "Crime", "Documentary",
        "Drama", "Family", "Fantasy", "History", "Horror", "Music",
        "Mystery", "Romance", "Science Fiction", "Thriller", "War", "Western",
    )

    /** TMDB's film genres. */
    private val film: Map<Int, String> = mapOf(
        28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy",
        80 to "Crime", 99 to "Documentary", 18 to "Drama", 10751 to "Family",
        14 to "Fantasy", 36 to "History", 27 to "Horror", 10402 to "Music",
        9648 to "Mystery", 10749 to "Romance", 878 to "Science Fiction",
        53 to "Thriller", 10752 to "War", 37 to "Western",
    )

    /** TMDB's television genres, folded onto the same words. */
    private val tv: Map<Int, String> = mapOf(
        10759 to "Action", 16 to "Animation", 35 to "Comedy", 80 to "Crime",
        99 to "Documentary", 18 to "Drama", 10751 to "Family", 10762 to "Family",
        9648 to "Mystery", 10765 to "Science Fiction", 10768 to "War", 37 to "Western",
    )

    /**
     * The id to ask TMDB's discover endpoint for, when offering suggestions in a genre.
     *
     * Film and television number the same word differently, and a few of this app's words
     * have no television genre at all (there is no "Horror" series genre, only Drama and
     * Mystery). Null for those: the suggestions then come from films alone, which is better
     * than quietly substituting a genre the person did not pick.
     */
    fun filmId(name: String): Int? = film.entries.firstOrNull { it.value == name }?.key

    fun tvId(name: String): Int? = tv.entries.firstOrNull { it.value == name }?.key

    /** Names for a set of TMDB ids, in the order [offered] lists them, without repeats. */
    fun fromTmdb(ids: List<Int>, isFilm: Boolean): List<String> {
        val table = if (isFilm) film else tv
        val names = ids.mapNotNull { table[it] }.toSet()
        return offered.filter { it in names }
    }

    /**
     * Names as a service writes them, folded onto the words this app offers.
     *
     * TMDB's detail endpoint sends names rather than the numbers search sends, and they are
     * richer: six genres for a film where the search result carried three. They also carry
     * television's compound labels, so "Sci-Fi & Fantasy" has to land on Science Fiction and
     * "Action & Adventure" on both of its halves, or a series would answer to neither word.
     */
    fun fromNames(names: List<String>): List<String> {
        val out = mutableSetOf<String>()
        for (raw in names) {
            when (val n = raw.trim()) {
                "Sci-Fi & Fantasy" -> { out += "Science Fiction"; out += "Fantasy" }
                "Action & Adventure" -> { out += "Action"; out += "Adventure" }
                "War & Politics" -> out += "War"
                "Kids" -> out += "Family"
                "Sci-Fi" -> out += "Science Fiction"
                else -> if (n in offered) out += n
            }
        }
        return offered.filter { it in out }
    }

    /**
     * AniList's names, kept only where this app offers the same word.
     *
     * AniList carries genres this app has no column for -- "Ecchi", "Mecha", "Slice of Life".
     * Dropping them keeps the filter to one vocabulary rather than two that overlap, which is
     * the difference between a filter row you can read and a list of thirty chips.
     */
    fun fromAniList(names: List<String>): List<String> {
        val said = names.map { it.trim() }.toSet()
        return offered.filter { it in said || (it == "Science Fiction" && "Sci-Fi" in said) }
    }
}
