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
