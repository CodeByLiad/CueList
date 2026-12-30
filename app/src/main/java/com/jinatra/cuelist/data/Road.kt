package com.jinatra.cuelist.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The three stretches of the road, in the order you scroll through them.
 *
 * The order is the point. A wishlist of unreleased things can open on a countdown because
 * everything it holds is in the future. A watch list cannot: most of it came out long ago and
 * has no date at all. So the road starts at now, and what you could watch tonight is the first
 * thing on it.
 */
enum class Band(val label: String) {
    Ready("Ready to watch"),
    Coming("Coming up"),
    Undated("No date yet"),
}

/**
 * One moment on the road.
 *
 * [count], [unitTop] and [unitBottom] are what the head shows while this stop is in focus, so
 * the big number always means something about the thing you are actually looking at and is
 * never left empty or counting down to nothing. Crossing a band changes the word, not the
 * mechanism.
 */
data class Stop(
    val band: Band,
    val titleId: String,
    val name: String,
    val art: Artwork,
    /** The title's poster address, or empty. Carried so a tile need not look the title up. */
    val poster: String = "",
    val count: Int,
    val unitTop: String,
    val unitBottom: String,
    val what: String,
    val stampTop: String,
    val stampBottom: String,
    /** The tile's first line under the name. */
    val caption: String,
    val sub: String,
    /** 0 for ready, days away for coming, null for undated. */
    val days: Int?,
    /** Whether this date was announced for a different day and then shifted. */
    val moved: Boolean = false,
) {
    val key: String get() = "${band.name}:$titleId:$caption"
}

object Road {

    private val MONTHS = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    fun shortDate(day: Long): String {
        val d = LocalDate.ofEpochDay(day)
        return "${MONTHS[d.monthValue - 1]} ${d.dayOfMonth}"
    }

    fun longDate(day: Long): String {
        val d = LocalDate.ofEpochDay(day)
        return "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]} ${d.year}"
    }

    /** The whole road, in scroll order. */
    fun stops(titles: List<Title>, today: LocalDate): List<Stop> =
        ready(titles) + coming(titles, today) + undated(titles)

    /**
     * Out and unwatched, fewest episodes left first, so the thing you are closest to finishing
     * is the thing you see first. Dropped and finished titles are not here: the band is what is
     * released AND still waiting for you, which is not the same as what is released.
     */
    fun ready(titles: List<Title>): List<Stop> =
        titles.filter { !it.isDone && it.ready > 0 }
            .sortedWith(compareBy({ it.ready }, { it.name }))
            .map { t ->
                val n = t.ready
                val plural = n != 1
                if (t.isFilm) {
                    Stop(
                        band = Band.Ready, titleId = t.id, name = t.name, art = t.art, poster = t.poster,
                        count = 1, unitTop = "film", unitBottom = "ready",
                        what = "${t.name} is out and you have not watched it",
                        stampTop = "Out", stampBottom = "now",
                        caption = "Ready to watch",
                        sub = listOf(t.note, t.where).filter { s -> s.isNotBlank() }
                            .joinToString(" \u00b7 "),
                        days = 0,
                    )
                } else {
                    val from = t.seen + 1
                    Stop(
                        band = Band.Ready, titleId = t.id, name = t.name, art = t.art, poster = t.poster,
                        count = n,
                        unitTop = "episode" + if (plural) "s" else "",
                        unitBottom = "ready",
                        what = if (plural) "${t.name}, from episode $from"
                        else "${t.name}, episode $from is waiting",
                        stampTop = "Out", stampBottom = "now",
                        caption = if (plural) "Episodes $from\u2013${t.aired}" else "Episode $from",
                        sub = listOf(t.note, t.where).filter { s -> s.isNotBlank() }
                            .joinToString(" \u00b7 "),
                        days = 0,
                    )
                }
            }

    /** Everything dated from today onward, nearest first. A past date is no longer coming. */
    fun coming(titles: List<Title>, today: LocalDate): List<Stop> =
        titles.filter { !it.isDone }
            .flatMap { t -> t.dues.mapNotNull { d -> d.day?.let { t to d } } }
            .map { (t, d) -> Triple(t, d, ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(d.day!!)).toInt()) }
            .filter { (_, _, days) -> days >= 0 }
            .sortedWith(compareBy({ it.third }, { it.first.name }))
            .map { (t, d, days) ->
                Stop(
                    band = Band.Coming, titleId = t.id, name = t.name, art = t.art, poster = t.poster,
                    count = days,
                    unitTop = if (days == 1) "day" else "days",
                    unitBottom = "to go",
                    what = "until ${t.name}, ${d.label}, ${shortDate(d.day!!)}",
                    stampTop = MONTHS[LocalDate.ofEpochDay(d.day).monthValue - 1],
                    stampBottom = LocalDate.ofEpochDay(d.day).dayOfMonth.toString(),
                    caption = d.label,
                    sub = d.movedFrom?.let { "Moved from ${shortDate(it)}" }
                        ?: d.sub.ifBlank { t.where },
                    days = days,
                    moved = d.movedFrom != null,
                )
            }

    /**
     * Announced, nothing promised. The count describes the band rather than the single stop,
     * because "1 with no date yet" while three are waiting would be a lie about the road.
     */
    fun undated(titles: List<Title>): List<Stop> {
        val all = titles.filter { !it.isDone }
            .flatMap { t -> t.dues.filter { it.day == null }.map { t to it } }
        val n = all.size
        return all.map { (t, d) ->
            Stop(
                band = Band.Undated, titleId = t.id, name = t.name, art = t.art, poster = t.poster,
                count = n, unitTop = "with no", unitBottom = "date yet",
                what = "${t.name}, ${d.label} is announced but undated",
                stampTop = "No", stampBottom = "date",
                caption = d.label,
                sub = d.sub.ifBlank { "No date given" },
                days = null,
            )
        }
    }

    /**
     * The empty gap drawn above a stop: the wait itself, so a month of nothing looks like a
     * month of nothing. Capped, or a year's wait would be a screen and a half of scrolling.
     */
    /**
     * How tall the break above a stop is.
     *
     * The floor is not arbitrary: the date and its dot live in this break, and they need
     * 52dp between them plus air, so nothing below 64 can hold one. The ceiling is a tile's
     * own height, so the longest wait on the road is one screenful of nothing and no more.
     */
    fun gapDp(waitDays: Int): Int = (64 + waitDays * 2.4).toInt().coerceIn(64, 216)

    /** Shown inside a long gap. Short waits say nothing rather than stating the obvious. */
    fun gapLabel(band: Band, waitDays: Int): String? =
        if (band == Band.Coming && waitDays > 9) "$waitDays days of nothing" else null

    /**
     * How far apart two stops are, walking the road. Resets at a band edge, because the
     * distance from "out now" to a date is not a wait you have been having.
     */
    fun waits(stops: List<Stop>): List<Int> {
        var previous = 0
        var band: Band? = null
        return stops.map { s ->
            if (s.band != band) { band = s.band; previous = 0 }
            val days = s.days ?: (previous + 10)
            val wait = (days - previous).coerceAtLeast(0)
            if (s.days != null) previous = days
            wait
        }
    }
}
