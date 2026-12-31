package com.jinatra.cuelist.data

import java.time.LocalDate

/**
 * What the home-screen widget says.
 *
 * A pure function of the library, like everything else that decides wording, so the widget can
 * be got right without a home screen to look at. It is the top of the road and nothing else:
 * the widget's whole job is to answer "is there anything for me tonight" from across the room,
 * and a second list of things with no date would only make that harder to read.
 */
object WidgetView {

    data class Line(val titleId: String, val name: String, val what: String)

    data class View(
        /** The one big figure, or empty when there is nothing to count. */
        val headline: String,
        val sub: String,
        val lines: List<Line>,
    ) {
        val isEmpty: Boolean get() = lines.isEmpty()
    }

    const val MAX_LINES = 3

    fun of(library: Library, today: LocalDate, max: Int = MAX_LINES): View {
        val ready = Road.ready(library.titles, today)
        val coming = Road.coming(library.titles, today)

        val waiting = ready.sumOf { it.count }
        val headline: String
        val sub: String
        when {
            waiting > 0 -> {
                headline = waiting.toString()
                sub = "ready to watch"
            }
            coming.isNotEmpty() -> {
                val days = coming.first().days ?: 0
                headline = days.toString()
                sub = if (days == 1) "day to go" else "days to go"
            }
            else -> {
                headline = ""
                sub = "Nothing waiting"
            }
        }

        // One line per title. A series with an episode waiting and its next one dated is two
        // stops on the road, which is right there — the road is long. Here it would spend two
        // of three lines saying the same title's name, so the nearer thing wins: what you can
        // watch tonight beats what arrives next week.
        val lines = (ready + coming).distinctBy { it.titleId }.take(max).map { s ->
            Line(
                titleId = s.titleId,
                name = s.name,
                what = if (s.band == Band.Ready) {
                    "${s.head} ${s.unitTop} ${s.unitBottom}".trim()
                } else {
                    "${s.caption} \u00b7 ${when (s.days) {
                        0 -> "today"
                        1 -> "tomorrow"
                        else -> "in ${s.days} days"
                    }}"
                },
            )
        }
        return View(headline, sub, lines)
    }
}
