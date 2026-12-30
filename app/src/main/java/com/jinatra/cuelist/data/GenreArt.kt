package com.jinatra.cuelist.data

/**
 * One well-known poster per genre, for the screen that asks what somebody watches.
 *
 * That screen shows a grid of pictures rather than a row of words, and a picture per genre has
 * to be there for every genre, every time. Taking them from what is trending this week does not
 * work: trending is almost entirely new films, so Action and Science Fiction would be covered
 * and Documentary, Western, History and Music would be blank or painted, and which ones were
 * blank would change from week to week. A grid where four tiles look unfinished is worse than
 * no grid at all.
 *
 * So these are fixed, and chosen rather than fetched: one film or series that a reasonable
 * person would name if asked what that genre means. They cost nothing to use -- TMDB's image
 * host needs no key, so these are plain picture addresses with no request to the proxy behind
 * them -- and they are warmed with everything else while the opening plays.
 *
 * The pictures are TMDB's, and the About screen credits TMDB for exactly this.
 */
object GenreArt {

    /** Genre to TMDB poster path. Keys are [Genres.offered]; every one of them is here. */
    private val poster: Map<String, String> = mapOf(
        "Action" to "/ulcAi4dKpAjHwYGS08vNyx9H6I9.jpg", // Mad Max: Fury Road
        "Adventure" to "/ceG9VzoRAVGwivFU403Wc3AHRys.jpg", // Raiders of the Lost Ark
        "Animation" to "/jUo8cNmU400WtZiJss45HNXlQ2e.jpg", // Spirited Away
        "Comedy" to "/eWdyYQreja6JGCzqHWXpWHDrrPo.jpg", // The Grand Budapest Hotel
        "Crime" to "/3bhkrj58Vtu7enYsRolD1fZdja1.jpg", // The Godfather
        "Documentary" to "/5maYKYzWpE68ycxGh1luu4P2LOS.jpg", // Planet Earth II
        "Drama" to "/9cqNxx0GxF0bflZmeSMuL5tnGzr.jpg", // The Shawshank Redemption
        "Family" to "/1OJ9vkD5xPt3skC6KguyXAgagRZ.jpg", // Paddington 2
        "Fantasy" to "/6oom5QYQ2yQTMJIbnvbkBL9cHo6.jpg", // LOTR: The Fellowship of the Ring
        "History" to "/sF1U4EUQS8YHUYjNl3pMGNIQyr0.jpg", // Schindler's List
        "Horror" to "/uAR0AWqhQL1hQa69UDEbb2rE5Wx.jpg", // The Shining
        "Music" to "/7fn624j5lj3xTme2SgiLCeuedmO.jpg", // Whiplash
        "Mystery" to "/pThyQovXQrw2m0s9x82twj48Jq4.jpg", // Knives Out
        "Romance" to "/o8UhmEbWPHmTUxP0lMuCoqNkbB3.jpg", // Pride & Prejudice
        "Science Fiction" to "/gajva2L0rPYkEWjzgFlBXCAVBE5.jpg", // Blade Runner 2049
        "Thriller" to "/191nKfP0ehp3uIvWqgPbFmI4lv9.jpg", // Se7en
        "War" to "/iZf0KyrE25z1sage4SYFLCCrMi9.jpg", // 1917
        "Western" to "/7oWY8VDWW7thTzWh3OKYRkWUlD5.jpg", // Django Unchained
    )

    /** The picture for a genre, or empty if it is one this app does not offer. */
    fun url(genre: String): String = poster[genre]?.let { Lookup.image(it) }.orEmpty()

    /** All of them, for the warming that happens under the opening. */
    val urls: List<String> = Genres.offered.map(::url).filter(String::isNotBlank)
}
