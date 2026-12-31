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
 * [head], [unitTop] and [unitBottom] are what the head shows while this stop is in focus, so
 * the big slot always means something about the thing you are actually looking at and is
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
    /**
     * What the big slot reads, which is the count for everything that can be counted.
     *
     * A film is the exception: it is one film, always, so "1 film ready" is a number telling
     * you what you already know, in the largest type on the screen. It says "Out now" instead
     * and [count] stays 1, because a total of what is waiting still has to include it.
     */
    val head: String = count.toString(),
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

    /**
     * The whole road, in scroll order, with every title on it exactly once.
     *
     * Once is the rule, and it is the whole of the arrangement. A series with two episodes
     * waiting and a third dated next week used to be two stops, which read as two shows; the
     * date is news about the same thing you could already be watching, so it goes on that
     * stop's second line instead of taking a card of its own. A title is placed by the soonest
     * thing you can do with it: watch it now, else wait for a date, else wait for a date to
     * exist. Nothing you have added and not finished can fall off the road.
     */
    fun stops(titles: List<Title>, today: LocalDate): List<Stop> {
        val live = titles.filter { !it.isDone }

        val now = live.filter { readyCount(it, today) > 0 }
        val placed = now.mapTo(mutableSetOf()) { it.id }

        // Only the nearest date of each title left. A show with four dated episodes is one
        // wait, not four, and the three behind the first are not news until the first lands.
        val soon = live.filter { it.id !in placed }
            .mapNotNull { t -> nextDue(t, today)?.let { t to it } }
        soon.mapTo(placed) { it.first.id }

        // Added, not finished, and nothing known about when: still yours, so still here.
        val rest = live.filter { it.id !in placed }
            .map { t -> t to t.dues.firstOrNull { it.day == null } }

        return readyStops(now, today) + comingStops(soon, today) + undatedStops(rest)
    }

    /**
     * How much of this title is out and still waiting for you.
     *
     * A series counts episodes. A film has none to count -- both services describe one as a
     * single-episode work, so its counters stay where adding it put them -- so whether it is
     * out is left to [dateSaysOut].
     */
    fun readyCount(title: Title, today: LocalDate): Int {
        if (title.isDone) return 0
        if (!title.isFilm) return title.ready
        if (title.left <= 0) return 0
        return if (dateSaysOut(title, today)) 1 else 0
    }

    /**
     * What a title's dates say about whether it has arrived.
     *
     * A date that has passed means out. Only future dates mean not yet. No date at all is the
     * hand-typed case, and somebody typing a title in is telling you about one, not announcing
     * it, so it counts as out -- unless what it carries is a due with no day, which is exactly
     * how an announcement with no date is recorded.
     */
    private fun dateSaysOut(title: Title, today: LocalDate): Boolean {
        val days = title.dues.mapNotNull { it.day }
        return when {
            days.any { it <= today.toEpochDay() } -> true
            days.isNotEmpty() -> false
            else -> title.dues.none { it.day == null }
        }
    }

    /**
     * Where a title stands in its own release, which is not the same question as whether you
     * can watch it tonight.
     *
     * The road asks the second question: a film you have already seen is not ready, because
     * ready means waiting for you. The library asks the first, and there a film you watched
     * last year is still released. So this reads the title's own facts and ignores yours.
     */
    enum class Release(val label: String) {
        Out("Released"),
        Airing("Airing"),
        Coming("Upcoming"),
    }

    fun release(title: Title, today: LocalDate): Release = when {
        airing(title) -> Release.Airing
        // A series whose episodes have all aired has finished its run, whatever its dates say.
        !title.isFilm && title.episodes > 0 -> Release.Out
        dateSaysOut(title, today) -> Release.Out
        else -> Release.Coming
    }

    /**
     * What the library draws on the poster. Something still to come says when, if anyone knows
     * -- a date is worth more than the word "upcoming", which the poster's own band already
     * said by being there.
     */
    fun badge(title: Title, today: LocalDate): String {
        val state = release(title, today)
        if (state != Release.Coming) return state.label
        return nextDue(title, today)?.day?.let { shortDate(it) } ?: state.label
    }

    /**
     * Whether this one is part-way through its run.
     *
     * "Out now" is a claim about the whole thing, and on a show with two episodes up and five
     * to come it is simply wrong -- what is out is two episodes, not Harry Potter. So a series
     * with episodes still to air is stamped as airing, and only something whose run is over,
     * or a film, gets to say it is out.
     *
     * Measured against the episode count rather than against the dates, because a show can be
     * between seasons with nothing dated and still be far from finished.
     */
    fun airing(title: Title): Boolean =
        !title.isFilm && title.episodes > 0 && title.aired < title.episodes

    /** The soonest date this title still has ahead of it, or null. */
    fun nextDue(title: Title, today: LocalDate): Due? =
        title.dues.filter { d -> d.day?.let { it >= today.toEpochDay() } == true }
            .minByOrNull { it.day!! }

    /**
     * Out and unwatched, fewest episodes left first, so the thing you are closest to finishing
     * is the thing you see first. Dropped and finished titles are not here: the band is what is
     * released AND still waiting for you, which is not the same as what is released.
     */
    fun ready(titles: List<Title>, today: LocalDate): List<Stop> =
        readyStops(titles.filter { readyCount(it, today) > 0 }, today)

    private fun readyStops(titles: List<Title>, today: LocalDate): List<Stop> =
        titles.sortedWith(compareBy({ readyCount(it, today) }, { it.name }))
            .map { t ->
                val n = readyCount(t, today)
                val plural = n != 1
                // The date of the next one, said on the stop that already belongs to this
                // title rather than on a second one further down.
                val next = nextDue(t, today)?.let { d ->
                    d.day?.let { "${d.label}, ${shortDate(it)}" }
                }
                val tail = listOfNotNull(t.note.ifBlank { null }, t.where.ifBlank { null }, next)
                    .joinToString(" · ")
                if (t.isFilm) {
                    Stop(
                        band = Band.Ready, titleId = t.id, name = t.name, art = t.art, poster = t.poster,
                        count = 1, head = "Out", unitTop = "now", unitBottom = "",
                        what = "${t.name} is out and you have not watched it",
                        stampTop = "Out", stampBottom = "now",
                        caption = "Ready to watch",
                        sub = tail,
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
                        stampTop = if (airing(t)) "Still" else "Out",
                        stampBottom = if (airing(t)) "airing" else "now",
                        caption = if (plural) "Episodes $from–${t.aired}" else "Episode $from",
                        sub = tail,
                        days = 0,
                    )
                }
            }

    /** Everything dated from today onward, nearest first. A past date is no longer coming. */
    fun coming(titles: List<Title>, today: LocalDate): List<Stop> =
        comingStops(
            titles.filter { !it.isDone }
                .flatMap { t -> t.dues.mapNotNull { d -> d.day?.let { t to d } } }
                .filter { (_, d) -> d.day!! >= today.toEpochDay() },
            today,
        )

    private fun comingStops(pairs: List<Pair<Title, Due>>, today: LocalDate): List<Stop> =
        pairs.map { (t, d) -> Triple(t, d, ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(d.day!!)).toInt()) }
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
    fun undated(titles: List<Title>): List<Stop> =
        undatedStops(
            titles.filter { !it.isDone }
                .flatMap { t -> t.dues.filter { it.day == null }.map { t to it } },
        )

    private fun undatedStops(pairs: List<Pair<Title, Due?>>): List<Stop> {
        val n = pairs.size
        return pairs.map { (t, d) ->
            Stop(
                band = Band.Undated, titleId = t.id, name = t.name, art = t.art, poster = t.poster,
                count = n, unitTop = "with no", unitBottom = "date yet",
                what = d?.let { "${t.name}, ${it.label} is announced but undated" }
                    ?: "${t.name}, with nothing said about when",
                stampTop = "No", stampBottom = "date",
                caption = d?.label ?: "No date yet",
                sub = d?.sub?.ifBlank { null } ?: "No date given",
                days = null,
            )
        }
    }

    /**
     * Everything with a date or a promise ahead of it, nearest first.
     *
     * Not the same as the Coming band of the whole road. On the road a title sits in one place
     * only, and something you can already watch sits in Ready even when its next episode is
     * dated -- which is right there, and wrong here: a person who taps Upcoming is asking what
     * is still to come, and Harry Potter's third episode is still to come whether or not the
     * first two are waiting. So this is built from every live title's nearest date, ready or
     * not, and closed by the ones announced without a date.
     */
    fun upcoming(titles: List<Title>, today: LocalDate): List<Stop> {
        val live = titles.filter { !it.isDone }
        val dated = live.mapNotNull { t -> nextDue(t, today)?.let { t to it } }
        val placed = dated.mapTo(mutableSetOf()) { it.first.id }
        // Announced and undated is a promise, so it belongs here. A title carrying no due at
        // all is not coming; it is simply old, and it has no business under Upcoming.
        val promised = live.filter { it.id !in placed }
            .mapNotNull { t -> t.dues.firstOrNull { it.day == null }?.let { d -> t to (d as Due?) } }
        return comingStops(dated, today) + undatedStops(promised)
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
