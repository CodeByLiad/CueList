package com.jinatra.cuelist.data

/** The flat poster compositions. Identical in every theme: artwork does not change when an app does. */
enum class Motif { Split, Arcs, Bands, Sun, Diag, Tri, Grid, Circle, Slash }

data class Artwork(val bg: Long, val fg: Long, val accent: Long, val motif: Motif)

enum class Kind(val label: String) {
    Film("Film"), Series("Series"), Anime("Anime"),
    Cartoon("Cartoon"), WebSeries("Web series")
}

enum class Status(val label: String) {
    Watching("Watching"), Wishlist("Wishlist"), Completed("Completed"), OnHold("On hold")
}

data class Episode(
    val season: Int,
    val number: Int,
    val title: String,
    /** Runtime and air date once aired; the scheduled date before that. */
    val meta: String,
    val aired: Boolean,
)

data class Title(
    val id: String,
    val name: String,
    val kind: Kind,
    val year: String,
    val art: Artwork,
    val status: Status,
    val score: Int? = null,
    val runtime: String? = null,
    val seasons: Map<Int, List<Episode>> = emptyMap(),
) {
    val episodes: List<Episode> get() = seasons.toSortedMap().values.flatten()

    /**
     * Whether episode codes carry a season number. A single season numbered 1 reads "E23"; two
     * seasons, or one numbered anything but 1, reads "S2 E7". Counting map entries is not enough:
     * a show tracked only from its second season has one entry and still needs the season.
     */
    val showSeason: Boolean get() = seasons.size > 1 || seasons.keys.firstOrNull() != 1
}

private fun ep(s: Int, n: Int, t: String, m: String, aired: Boolean = true) =
    Episode(s, n, t, m, aired)

object Catalog {

    private val severanceS1 = listOf(
        ep(1, 1, "Good News About Hell", "57m · 18 Feb 2022"),
        ep(1, 2, "Half Loop", "46m · 18 Feb 2022"),
        ep(1, 3, "In Perpetuity", "47m · 25 Feb 2022"),
        ep(1, 4, "The You You Are", "42m · 4 Mar 2022"),
        ep(1, 5, "The Grim Barbarity of Optics and Design", "47m · 11 Mar 2022"),
        ep(1, 6, "Hide and Seek", "45m · 18 Mar 2022"),
        ep(1, 7, "Defiant Jazz", "42m · 25 Mar 2022"),
        ep(1, 8, "What's for Dinner?", "40m · 1 Apr 2022"),
        ep(1, 9, "The We We Are", "41m · 8 Apr 2022"),
    )

    private val severanceS2 = listOf(
        ep(2, 1, "Hello, Ms. Cobel", "53m · 17 Jan"),
        ep(2, 2, "Goodbye, Mrs. Selvig", "44m · 24 Jan"),
        ep(2, 3, "Who Is Alive?", "49m · 31 Jan"),
        ep(2, 4, "Woe's Hollow", "56m · 7 Feb"),
        ep(2, 5, "Trojan's Horse", "47m · 14 Feb"),
        ep(2, 6, "Attila", "41m · 21 Feb"),
        ep(2, 7, "Chikhai Bardo", "45m · 28 Feb"),
        ep(2, 8, "Sweet Vitriol", "39m · 7 Mar"),
        ep(2, 9, "The After Hours", "Airs Thu 1 Jan", aired = false),
        ep(2, 10, "Cold Harbor", "Airs Thu 8 Jan", aired = false),
    )

    val severance = Title(
        "severance", "Severance", Kind.Series, "2022–",
        Artwork(0xFF12304F, 0xFFDFE8F0, 0xFF7FA8CC, Motif.Split),
        Status.Watching, score = 9,
        seasons = mapOf(1 to severanceS1, 2 to severanceS2),
    )

    val frieren = Title(
        "frieren", "Frieren", Kind.Anime, "2023",
        Artwork(0xFFE7DFF0, 0xFF43305E, 0xFFB98FC4, Motif.Arcs),
        Status.Watching, score = 10,
        seasons = mapOf(1 to (1..28).map { n ->
            ep(1, n, frierenTitles.getOrElse(n - 1) { "Episode $n" }, "24m", aired = n <= 24)
        }),
    )

    private val arcaneS1 = listOf(
        ep(1, 1, "Welcome to the Playground", "42m"),
        ep(1, 2, "Some Mysteries Are Better Left Unsolved", "42m"),
        ep(1, 3, "The Base Violence Necessary for Change", "42m"),
        ep(1, 4, "Happy Progress Day!", "42m"),
        ep(1, 5, "Everybody Wants to Be My Enemy", "42m"),
        ep(1, 6, "When These Walls Come Tumbling Down", "42m"),
        ep(1, 7, "The Boy Savior", "42m"),
        ep(1, 8, "Oil and Water", "42m"),
        ep(1, 9, "The Monster You Created", "42m"),
    )

    private val arcaneS2 = listOf(
        ep(2, 1, "Heavy Is the Crown", "42m"),
        ep(2, 2, "Watch It All Burn", "42m"),
        ep(2, 3, "Finally Got the Name Right", "42m"),
        ep(2, 4, "Paint the Town Blue", "42m"),
        ep(2, 5, "Blisters and Bedrock", "42m"),
        ep(2, 6, "The Message Hidden Within the Pattern", "42m"),
        ep(2, 7, "Pretend Like It's the First Time", "42m"),
        ep(2, 8, "Killing Is a Cycle", "42m"),
        ep(2, 9, "The Dirt Under Your Nails", "42m"),
    )

    val arcane = Title(
        "arcane", "Arcane", Kind.Cartoon, "2021",
        Artwork(0xFF123B40, 0xFFF0E3C8, 0xFFD4456F, Motif.Bands),
        Status.Watching, score = 9,
        seasons = mapOf(1 to arcaneS1, 2 to arcaneS2),
    )


    val dune = Title(
        "dune", "Dune: Part Two", Kind.Film, "2024",
        Artwork(0xFF19120C, 0xFFE08A2E, 0xFFF0CF9A, Motif.Sun),
        Status.Completed, score = 9, runtime = "2h 46m",
    )

    val shogun = Title(
        "shogun", "Shogun", Kind.Series, "2024",
        Artwork(0xFF7A1620, 0xFFF2E7D2, 0xFFC98F4A, Motif.Diag),
        Status.Completed, score = 10, runtime = "10 episodes",
    )

    val vinland = Title(
        "vinland", "Vinland Saga", Kind.Anime, "2019",
        Artwork(0xFF232B33, 0xFFD9C187, 0xFF8FA3B5, Motif.Tri),
        Status.OnHold, score = 8, runtime = "E12",
    )

    val panchayat = Title(
        "panchayat", "Panchayat", Kind.WebSeries, "2020",
        Artwork(0xFFD8A62C, 0xFF20321C, 0xFF8FA84A, Motif.Grid),
        Status.Wishlist, runtime = "3 seasons",
    )

    val spiritedAway = Title(
        "spirited", "Spirited Away", Kind.Film, "2001",
        Artwork(0xFF1D4034, 0xFFF4ECE0, 0xFFC7503A, Motif.Circle),
        Status.Completed, score = 10, runtime = "2h 5m",
    )

    val theBoys = Title(
        "theboys", "The Boys", Kind.Series, "2019",
        Artwork(0xFF0E0E10, 0xFFE02A24, 0xFFF2F2F2, Motif.Slash),
        Status.Wishlist, runtime = "4 seasons",
    )

    val all = listOf(
        severance, frieren, arcane, dune, shogun, vinland, panchayat, spiritedAway, theBoys,
    )
}

private val frierenTitles = listOf(
    "The Journey's End", "The Priest's Lie", "Killing Magic", "The Land Where Souls Rest",
    "Mimic", "The Hero of the Village", "Like a Fairy Tale", "Frieren the Slayer",
    "Aura the Guillotine", "A Powerful Magical Tool", "Winter in the Northern Lands",
    "A Real Hero", "Phantoms of the Dead", "The Sage of Destruction",
    "Strongest Weapon Against Humanity", "Privilege of the Young", "Magic for Inspecting Flowers",
    "Aversion to One's Own Kind", "Clues to the Past", "The Country of Magic",
    "First-Class Mage Exam", "Trustworthy Comrades", "Thorough Preparation",
    "The Dignity of a Mage", "Tomorrow Will Be a Little Kinder", "Long-Lived Friends",
    "The Height of Magic", "Dawn of a Journey",
)
