package com.jinatra.cuelist.data

import java.time.LocalDate

/** One dated thing on a day of the week view. */
data class WeekItem(
    val titleId: String,
    val name: String,
    val art: Artwork,
    val poster: String,
    /** "Episode 9", "In cinemas" — the due's own label. */
    val what: String,
    val sub: String,
    val moved: Boolean,
)

/** One day, named the way someone would say it out loud. */
data class WeekDay(
    val day: Long,
    /** "Today", "Tomorrow", then the weekday. */
    val name: String,
    /** "Jan 2". */
    val date: String,
    val isToday: Boolean,
    val items: List<WeekItem>,
)

/** The one dated thing beyond the window, for a week with nothing in it. */
data class NextUp(val titleId: String, val name: String, val what: String, val date: String, val away: Int)

/**
 * The next seven days, laid out one day at a time.
 *
 * The road answers "what should I watch next"; this answers "what happens this week", which is
 * a different question and the one a calendar is for. It is a view over the same [Due] dates
 * the road already uses, so nothing new is stored and nothing can drift out of step with it.
 */
data class Week(val days: List<WeekDay>, val next: NextUp?) {
    val count: Int get() = days.sumOf { it.items.size }
    val isEmpty: Boolean get() = count == 0

    companion object {
        const val SPAN = 7

        private val WEEKDAYS = listOf(
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
        )

        fun of(titles: List<Title>, today: LocalDate, span: Int = SPAN): Week {
            // Finished and dropped titles keep their dates, but a week view is a plan for the
            // days ahead and nothing you have closed belongs in it.
            val live = titles.filterNot { it.isDone }
            val first = today.toEpochDay()
            val last = first + span - 1

            val dated = live.flatMap { t ->
                t.dues.mapNotNull { d -> d.day?.let { day -> day to item(t, d) } }
            }

            val days = (first..last).map { day ->
                WeekDay(
                    day = day,
                    name = when (day) {
                        first -> "Today"
                        first + 1 -> "Tomorrow"
                        else -> WEEKDAYS[LocalDate.ofEpochDay(day).dayOfWeek.value - 1]
                    },
                    date = Road.shortDate(day),
                    isToday = day == first,
                    items = dated.filter { it.first == day }
                        .map { it.second }
                        .sortedBy { it.name },
                )
            }

            // Only ever used when the week itself is empty, so it is the answer to "then when?"
            // rather than a second list competing with the days above it.
            val beyond = dated.filter { it.first > last }.minByOrNull { it.first }
            val next = beyond?.let { (day, it) ->
                NextUp(
                    titleId = it.titleId, name = it.name, what = it.what,
                    date = Road.longDate(day), away = (day - first).toInt(),
                )
            }
            return Week(days, next)
        }

        private fun item(t: Title, d: Due) = WeekItem(
            titleId = t.id, name = t.name, art = t.art, poster = t.poster,
            what = d.label, sub = d.sub, moved = d.movedFrom != null,
        )
    }
}
