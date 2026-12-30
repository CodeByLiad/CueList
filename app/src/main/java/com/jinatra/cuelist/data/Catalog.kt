package com.jinatra.cuelist.data

import java.time.LocalDate

/**
 * Nine real titles with invented dates, one for each of the road's three bands.
 *
 * These used to be what a new install started with, on the reasoning that an empty screen
 * teaches nobody what the road is for. Seeing it on a real phone settled the argument the
 * other way: somebody who installs a personal tracker and finds six programmes they never
 * added does not read it as a tutorial, they read it as a demo nobody finished removing, or
 * as the app being broken. The dates are invented and the entries carry no AniList or TMDB
 * id, so they can never show a real poster either, which made it look worse still.
 *
 * A new install is now empty, and the road's own empty state and the onboarding explain what
 * it is for. This stays as the fixture the tests measure contrast and road layout against.
 */
object Catalog {

    private fun day(y: Int, m: Int, d: Int): Long = LocalDate.of(y, m, d).toEpochDay()

    val seed: List<Title> = listOf(
        Title(
            id = "severance", name = "Severance", kind = Kind.Series,
            art = Artwork(0xFF123A63, 0xFFE8F1F8, 0xFF5FA3D8, Motif.Split),
            status = Status.Watching,
            episodes = 10, aired = 8, seen = 7, season = 2,
            note = "Airing weekly", rating = 5, where = "Apple TV+",
            dues = listOf(
                Due("severance-s2e9", "Episode 9", "Apple TV+ \u00b7 Thursday", day(2027, 1, 7)),
                Due("severance-s2e10", "Episode 10", "Season 2 finale", day(2027, 1, 14)),
            ),
        ),
        Title(
            id = "frieren", name = "Frieren", kind = Kind.Anime,
            art = Artwork(0xFF3B2A57, 0xFFEFE6F7, 0xFFC79BD6, Motif.Arcs),
            status = Status.Watching,
            episodes = 28, aired = 19, seen = 19, season = 1,
            note = "Airing weekly", rating = 5, where = "Crunchyroll",
            dues = listOf(
                Due("frieren-e20", "Episode 20", "Crunchyroll \u00b7 Saturday", day(2027, 1, 9)),
                Due("frieren-e21", "Episode 21", "Crunchyroll \u00b7 Saturday", day(2027, 1, 16)),
            ),
        ),
        Title(
            id = "arcane", name = "Arcane", kind = Kind.Series,
            art = Artwork(0xFF0E3A40, 0xFFF2E6C9, 0xFFDA5378, Motif.Bands),
            status = Status.Watching,
            episodes = 9, aired = 9, seen = 7, season = 2,
            note = "Out in full", rating = 4, where = "Netflix",
        ),
        Title(
            id = "vinland", name = "Vinland Saga", kind = Kind.Anime,
            art = Artwork(0xFF1F3A4C, 0xFFDCC68A, 0xFF8FA6B8, Motif.Tri),
            status = Status.OnHold,
            episodes = 24, aired = 24, seen = 11, season = 2,
            note = "Paused in July", rating = 4, where = "Netflix",
            dues = listOf(
                Due("vinland-s3", "Season 3", "Announced, no date given", null),
            ),
        ),
        Title(
            id = "dune-two", name = "Dune: Part Two", kind = Kind.Film,
            art = Artwork(0xFF7A4A12, 0xFFF6D79A, 0xFFD9A45C, Motif.Sun),
            status = Status.Wishlist,
            episodes = 1, aired = 0, seen = 0,
            note = "In cinemas 29 January",
            dues = listOf(
                Due(
                    "dune-two-release", "In cinemas", "", day(2027, 1, 29),
                    movedFrom = day(2026, 12, 12),
                ),
            ),
        ),
        Title(
            id = "shogun", name = "Shogun", kind = Kind.Series,
            art = Artwork(0xFF6E1520, 0xFFF3E8D4, 0xFFCE944C, Motif.Diag),
            status = Status.Wishlist,
            episodes = 10, aired = 0, seen = 0, season = 2,
            note = "Season 2 in March", where = "Disney+",
            dues = listOf(
                Due("shogun-s2", "Season 2 begins", "Disney+", day(2027, 3, 4)),
            ),
        ),
        Title(
            id = "panchayat", name = "Panchayat", kind = Kind.WebSeries,
            art = Artwork(0xFF38591C, 0xFFE8D26A, 0xFF9FBF55, Motif.Grid),
            status = Status.Watched,
            episodes = 8, aired = 8, seen = 8, season = 3,
            note = "Finished in November", rating = 5, where = "Prime Video",
        ),
        Title(
            id = "spirited", name = "Spirited Away", kind = Kind.Film,
            art = Artwork(0xFF17483A, 0xFFF5EDE1, 0xFFD67564, Motif.Circle),
            status = Status.Watched,
            episodes = 1, aired = 1, seen = 1,
            note = "Watched in June", rating = 5, where = "Netflix",
        ),
        Title(
            id = "the-boys", name = "The Boys", kind = Kind.Series,
            art = Artwork(0xFF5A0F12, 0xFFF2F2F2, 0xFFE23933, Motif.Slash),
            status = Status.Dropped,
            episodes = 8, aired = 8, seen = 3, season = 4,
            note = "Stopped in May", rating = 2, where = "Prime Video",
        ),
    )

    /** Offered when you add a title by hand and have not typed a service. */
    val services = listOf(
        "Netflix", "Apple TV+", "Prime Video", "Disney+", "Crunchyroll",
        "JioHotstar", "Max", "Hulu", "A disc on the shelf",
    )

    /** The nine compositions, so a title added by hand still gets artwork of its own. */
    private val palette = listOf(
        Artwork(0xFF123A63, 0xFFE8F1F8, 0xFF5FA3D8, Motif.Split),
        Artwork(0xFF3B2A57, 0xFFEFE6F7, 0xFFC79BD6, Motif.Arcs),
        Artwork(0xFF0E3A40, 0xFFF2E6C9, 0xFFDA5378, Motif.Bands),
        Artwork(0xFF7A4A12, 0xFFF6D79A, 0xFFD9A45C, Motif.Sun),
        Artwork(0xFF6E1520, 0xFFF3E8D4, 0xFFCE944C, Motif.Diag),
        Artwork(0xFF1F3A4C, 0xFFDCC68A, 0xFF8FA6B8, Motif.Tri),
        Artwork(0xFF38591C, 0xFFE8D26A, 0xFF9FBF55, Motif.Grid),
        Artwork(0xFF17483A, 0xFFF5EDE1, 0xFFD67564, Motif.Circle),
        Artwork(0xFF5A0F12, 0xFFF2F2F2, 0xFFE23933, Motif.Slash),
    )

    /**
     * Artwork for a title with none. Derived from the name, not random, so the same title keeps
     * the same colours on every device and after every reinstall.
     */
    /**
     * The artworks themselves, so a screen can choose a deliberate spread.
     *
     * [artFor] hashes a name onto one of these, which is right for a title but wrong for a
     * screen placing three cards on a coloured ground: two names can land on the same
     * artwork, and one of them can land on the ground's own colour, at which point the card
     * dissolves into the background. Picking by index is the fix.
     */
    val artworks: List<Artwork> get() = palette

    fun artFor(name: String): Artwork {
        val h = name.lowercase().fold(7) { acc, c -> acc * 31 + c.code }
        return palette[((h % palette.size) + palette.size) % palette.size]
    }

    fun idFor(name: String, taken: Set<String>): String {
        val base = name.lowercase()
            .map { if (it.isLetterOrDigit()) it else '-' }
            .joinToString("")
            // "Dune: Part Two" has a colon AND a space between two words; without this it
            // would become dune--part-two.
            .replace(Regex("-+"), "-")
            .trim('-')
            .ifBlank { "title" }
        if (base !in taken) return base
        var n = 2
        while ("$base-$n" in taken) n++
        return "$base-$n"
    }
}
