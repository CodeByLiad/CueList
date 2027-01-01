package com.jinatra.cuelist.data

import kotlinx.serialization.Serializable

/** The flat compositions the artwork is drawn from. Identical in every theme and every mode. */
enum class Motif { Split, Arcs, Bands, Sun, Diag, Tri, Grid, Circle, Slash }

/**
 * A title's own colours. [tint] is the one that floods the whole screen when this title is the
 * one in focus on the road, so every tint in the catalogue carries white at 7:1 or better; that
 * is checked by ArtworkTest rather than trusted.
 */
@Serializable
data class Artwork(val tint: Long, val shape: Long, val accent: Long, val motif: Motif)

enum class Kind(val label: String) {
    Film("Film"), Series("Series"), Anime("Anime"),
    Cartoon("Cartoon"), WebSeries("Web series");

    companion object { fun byName(n: String?) = entries.firstOrNull { it.name == n } ?: Series }
}

enum class Status(val label: String) {
    Wishlist("Wishlist"), Watching("Watching"), Watched("Watched"),
    OnHold("On hold"), Dropped("Dropped");

    companion object { fun byName(n: String?) = entries.firstOrNull { it.name == n } ?: Wishlist }
}

/**
 * Somebody who made a title, or appeared in it.
 *
 * [role] is the character for a cast member and empty for crew, because "Alan Ritchson as
 * Reacher" and "Directed by Denis Villeneuve" want the same shape and only one of them has a
 * part to name. [face] is a picture of the person and may well be blank -- plenty of credits
 * carry no photograph, and a row of grey circles would be worse than a row of names.
 */
/**
 * One season of a series, as the service that supplied it counts them.
 *
 * Kept as a list on the title rather than as a tree of episodes, because the thing the owner
 * actually tracks is a count: how far through. A season carries how many episodes it holds and
 * when it began, and that is enough to number a grid, to say "6 of 8", and -- the reason this
 * exists at all -- to work out how many episodes of the whole series have really aired.
 *
 * Before this, a series took the number of the last episode to air straight from the service,
 * which counts within its own season. Reacher, four seasons of eight, had aired all thirty-two
 * and the app unlocked eight.
 *
 * Specials (season zero) are left out: the services do not count them in the episode total, and
 * a grid that disagrees with the total is worse than one that is missing a Christmas episode.
 */
@Serializable
data class Season(
    val number: Int,
    val name: String = "",
    val episodes: Int = 0,
    /** The day the season began, or null where nobody has said. */
    val day: Long? = null,
)

@Serializable
data class Credit(
    val name: String,
    val role: String = "",
    val face: String = "",
)

/**
 * A dated moment belonging to a title: an episode, a premiere, a cinema release.
 *
 * [day] is an epoch day rather than a date object so the whole library serialises without a
 * custom serialiser. A null [day] means announced with no date given, which is a real state and
 * not an error — it closes the road rather than being hidden.
 */
@Serializable
data class Due(
    val id: String,
    val label: String,          // "Episode 9", "In cinemas", "Season 2 begins"
    val sub: String = "",       // "Apple TV+ \u00b7 Thursday"
    val day: Long? = null,
    /** Set when the date moved, so the app can say so instead of quietly changing. */
    val movedFrom: Long? = null,
)

/**
 * One thing you follow.
 *
 * [episodes] is how many there will be, [aired] how many are out, [seen] how many you have
 * watched. Keeping aired separate from episodes is what lets the road tell "two episodes are
 * waiting for you" apart from "two episodes have not been made yet" — the distinction the
 * whole home screen turns on.
 */
@Serializable
data class Title(
    val id: String,
    val name: String,
    val kind: Kind,
    val art: Artwork,
    val status: Status,
    val episodes: Int = 1,
    val aired: Int = 0,
    val seen: Int = 0,
    val season: Int = 1,
    /**
     * The seasons, where the service named them. Empty is ordinary and always has been: a title
     * typed in by hand has none, anime from AniList has none, and anything added before this
     * field existed has none. Where it is empty the episodes are one flat run, which is what
     * the whole app did until now.
     *
     * [seen] stays a single count across the whole series rather than one per season, because
     * that is how watching a series goes and because two places that can disagree about how far
     * through you are is worse than one place that is occasionally blunt about it. A season's
     * own progress is read out of it by [seenIn].
     */
    val seasons: List<Season> = emptyList(),
    val note: String = "",
    /** Your own stars, 1..5. Zero means you have not rated it. Not [score], which is theirs. */
    val rating: Int = 0,
    val where: String = "",
    /**
     * Lists of your own this title is on: "Rewatch", "With my sister", "Saturday night".
     *
     * Deliberately not a [Status]. A status answers "where am I with this one" and a title has
     * exactly one; a list of your own answers "what is this one for", and a title can be on
     * several or none. Folding the two together would mean choosing between marking something
     * watched and keeping it on your rewatch list.
     *
     * The lists themselves are not stored anywhere — a list exists exactly as long as a title
     * names it, so there is no second place that can disagree with this one about which lists
     * there are.
     */
    val lists: List<String> = emptyList(),
    /**
     * What kind of thing this is, in [Genres]' vocabulary.
     *
     * Service-derived like [synopsis] and [poster], not something anybody types: a title
     * added by hand has none and the filter simply never offers it one. Empty is ordinary.
     */
    val genres: List<String> = emptyList(),
    /**
     * A poster URL from whichever service the title came from, or empty.
     *
     * Empty is the normal state, not a failure: a title added by hand has no poster and
     * never will, and the painted [art] is what every title falls back to. Only the URL is
     * kept, so the picture is fetched and cached by the device rather than carried around
     * inside the library or pushed to the backup.
     */
    val poster: String = "",
    /**
     * What the title is about, as the service that supplied it tells it.
     *
     * Separate from [note], which is yours. This one is replaced whenever the title is looked
     * up again; a note never is.
     */
    val synopsis: String = "",
    /**
     * How long one episode runs, in minutes -- or for a film, the whole thing.
     *
     * Zero means nobody has said, which is the ordinary state for a title typed in by hand and
     * for anything added before this field existed. Your year falls back to a rate per kind
     * when it is zero and says the figure is rough; with a real runtime on every title it has
     * watched, it stops hedging. Service-derived like [poster] and [genres], so a refresh
     * fills it in rather than the owner being asked for it.
     */
    val runtime: Int = 0,
    /**
     * What everyone else made of it, out of a hundred. Zero means nobody has scored it.
     *
     * Deliberately not [rating], which is yours: a title you gave two stars that the world
     * gave ninety is a thing worth seeing on a page, and one field could not hold both.
     *
     * Out of a hundred rather than out of ten so it is an integer, which keeps the whole
     * library serialising without a float. TMDB answers out of ten and is multiplied;
     * AniList already answers out of a hundred.
     */
    val score: Int = 0,

    /** How many people that score is made of, so a 10.0 from four of them can say so. */
    val scoreVotes: Int = 0,

    /** The director, or for a series whoever it is credited to. Empty means not said. */
    val madeBy: String = "",

    /** The first few of the cast, in the order the service bills them. */
    val cast: List<Credit> = emptyList(),

    /** An age rating, where the service gives one for this country. "PG-13", "15", "TV-MA". */
    val certificate: String = "",

    /**
     * What IMDb knows it by, which is the key every other service joins on.
     *
     * Kept even though nothing reads it yet: it is what a tomatometer would be fetched with,
     * it arrives free in the same call as the cast, and asking for it later would mean asking
     * again for every title already on the list.
     */
    val imdbId: String = "",
    /** Which service this came from, for the line that says so. Empty means you added it. */
    val source: String = "",
    /**
     * The id that service knows it by, so it can be asked again later.
     *
     * Without this a title is a snapshot: the episode count and the next air date are
     * whatever they were on the day it was added, and a tracker whose dates never move is
     * a list with decoration. Empty for anything typed in by hand, which is why checking
     * for new episodes quietly skips those rather than reporting them as failures.
     */
    val sourceId: String = "",
    val dues: List<Due> = emptyList(),
    /** Whether this one rings the evening before it airs. Off until asked for. */
    val remind: Boolean = false,
    /**
     * Whether a catalogue has already been asked about this one and had nothing to say.
     *
     * A pasted list is full of things no catalogue has heard of, and the sweep that fills in
     * posters runs on every launch. Without this it would ask about the same handful of
     * unfindable names for the rest of the list's life. Set whether or not anything was found,
     * so one miss is one request; the check in Settings ignores it, which is how somebody who
     * fixed a spelling gets another go.
     */
    val looked: Boolean = false,

    /**
     * The day it went on your list, as an epoch day. Zero means before this was recorded.
     *
     * Every app that keeps a library sorts by this by default, because the thing you added
     * last night is the thing you are looking for this evening, and a list sorted by name
     * buries it between two films you added a year ago. Zero sorts as oldest, which is where
     * a title from before the field existed belongs.
     */
    val addedOn: Long = 0L,

    /**
     * What the critics made of it: Rotten Tomatoes out of a hundred, Metacritic out of a
     * hundred. Zero means not asked or not carried.
     *
     * Kept on the title rather than fetched when the page opens, because the budget behind
     * them is a thousand requests a day for everyone using this build, and a score that
     * moves by a point a year does not need asking about twice.
     */
    val tomato: Int = 0,
    val metacritic: Int = 0,

    /** Whether the critics have been asked, so a film nobody scored is not asked about daily. */
    val scored: Boolean = false,

    /**
     * The trailer, as a YouTube key rather than a URL.
     *
     * A key is what TMDB gives and what every YouTube address is built from, so keeping the
     * key means the app decides how to open it -- the app if it is installed, the browser if
     * it is not -- rather than being locked to whatever form of link happened to be stored.
     */
    val trailer: String = "",

    /**
     * Whether a full catalogue lookup has been applied to this title since trailers existed.
     *
     * Not the same as [looked], which says a name was resolved to an id. A library built
     * before this version is full of titles with perfectly good ids and no trailer, and
     * without a flag there is no way to tell those from a title the catalogue genuinely has
     * no trailer for -- so one would be asked about on every single open, for ever.
     */
    val detailed: Boolean = false,
) {
    val isFilm: Boolean get() = kind == Kind.Film

    /**
     * Whether you are finished with this one.
     *
     * Watched and Dropped are both answers to "am I done with this", so neither belongs on a
     * road that is only about what is still ahead, and neither should ring an alarm. Marking a
     * film watched used to leave it counting down to its own cinema release, which is the kind
     * of thing that makes a tracker feel like it is not listening.
     *
     * A series that gets a new season is set back to Watching, which puts it back on the road.
     */
    val isDone: Boolean get() = status == Status.Watched || status == Status.Dropped

    /** Episodes that are out and that you have not watched. */
    val ready: Int
        get() = when (status) {
            Status.Dropped, Status.Watched -> 0
            else -> (aired - seen).coerceAtLeast(0)
        }

    val left: Int get() = (episodes - seen).coerceAtLeast(0)

    val finished: Boolean get() = episodes > 0 && seen >= episodes

    /**
     * Episodes in every season before this one, so a number the owner reads on the screen
     * ("season 3, episode 2") can be turned into the single count [seen] keeps.
     */
    fun before(index: Int): Int = seasons.take(index.coerceAtLeast(0)).sumOf { it.episodes }

    /**
     * The next episode waiting for you, named the way you would say it out loud.
     *
     * "8 episodes ready" tells you there is something to watch but not what to put on, and
     * the gap between those two is a scroll through an episode grid every single evening.
     * This is the one line that answers it: "Next: S2 E8 · 42 min".
     *
     * Null for a film, for anything finished, and for anything with nothing aired that you
     * have not already seen -- in each of those cases there is no next episode, and a line
     * saying there is would be worse than no line.
     */
    val nextUp: String?
        get() {
            if (isFilm || ready <= 0) return null
            val index = seen + 1              // 1-based, the way an episode is numbered
            val where = if (seasons.size > 1) {
                var left = index
                var found: String? = null
                for (s in seasons) {
                    if (left <= s.episodes) { found = "S${s.number} E$left"; break }
                    left -= s.episodes
                }
                found ?: "Episode $index"
            } else {
                "Episode $index"
            }
            // Only where a length is actually known. A runtime of nought is not a length of
            // nought, it is a catalogue that did not say, and "S2 E8 · 0 min" reads as a fact.
            return if (runtime > 0) "$where · $runtime min" else where
        }

    /** How many of that season's episodes are watched, out of its own total. */
    fun seenIn(index: Int): Int {
        val season = seasons.getOrNull(index) ?: return 0
        return (seen - before(index)).coerceIn(0, season.episodes)
    }

    /** How many of that season's episodes have aired. Same arithmetic, against [aired]. */
    fun airedIn(index: Int): Int {
        val season = seasons.getOrNull(index) ?: return 0
        return (aired - before(index)).coerceIn(0, season.episodes)
    }

    /**
     * The season the owner is in the middle of: the first with something left to watch, or the
     * last one when the whole series is done. What the screen opens on.
     */
    val currentSeason: Int
        get() = seasons.indices.firstOrNull { seenIn(it) < seasons[it].episodes }
            ?: (seasons.size - 1).coerceAtLeast(0)


    /** "Episode 7 of 10", or for a film whether you have seen it. */
    val progress: String
        get() = if (isFilm) {
            if (seen > 0) "Watched" else "Not watched yet"
        } else {
            "Episode $seen of $episodes"
        }

    fun withSeen(n: Int): Title {
        val capped = n.coerceIn(0, episodes)
        // Marking something watched is a statement about the title too: a wishlist item you
        // have started is being watched, and one you have finished is watched. Leaving the
        // status behind would make the list disagree with the road.
        val next = when {
            capped == 0 && status == Status.Watching -> Status.Wishlist
            capped > 0 && capped < episodes && status in setOf(Status.Wishlist, Status.Watched) ->
                Status.Watching
            capped == episodes && status != Status.Dropped -> Status.Watched
            else -> status
        }
        return copy(seen = capped, status = next)
    }
}

/**
 * Certificates that mean adults only, across the systems the two catalogues answer with.
 *
 * TMDB gives whatever the country gave it, so one list has to cover the American ratings for
 * film and television, the British and Indian numbers, and the Australian ones. R is in: it is
 * 17 rather than 18, and nobody filtering for adult content means to keep it.
 */
private val ADULTS_ONLY = setOf(
    "R", "NC-17", "TV-MA", "18", "18+", "A", "X", "XXX", "R18+", "MA15+", "M18", "R21",
)

/** Whether this is an adults-only title. False when nothing said, which is not a claim. */
val Title.adult: Boolean
    get() = certificate.trim().uppercase() in ADULTS_ONLY
