package com.jinatra.cuelist.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.ui.components.Cover
import com.jinatra.cuelist.ui.components.Screen
import com.jinatra.cuelist.ui.components.SectionLabel
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * What you watched, on the days you watched it.
 *
 * Every time something is marked the library records a [com.jinatra.cuelist.data.Watch] with
 * the day on it, and until now the only thing that ever read those was the year ticket, once
 * a year. A month laid out as a calendar with the poster sitting on the day is the same data
 * asked a better question: not "how many did I get through" but "what was February like".
 *
 * Days before the library started keeping events are empty here, and honestly so -- the app
 * does not know what you watched then and will not invent it.
 */
@Composable
fun DiaryScreen(
    library: Library,
    today: LocalDate,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    var month by remember { mutableStateOf(YearMonth.from(today)) }

    // One pass over the events, keyed by day, so drawing a cell is a lookup rather than a
    // scan. Newest first within a day, because the last thing you marked is the thing you
    // were just doing.
    val byDay = remember(library, month) {
        val first = month.atDay(1).toEpochDay()
        val last = month.atEndOfMonth().toEpochDay()
        library.events
            .filter { it.day in first..last }
            .groupBy { it.day }
            .mapValues { (_, on) ->
                on.reversed().mapNotNull { library.byId(it.titleId) }.distinctBy { it.id }
            }
    }

    val watched = remember(byDay) { byDay.values.sumOf { it.size } }
    val episodes = remember(library, month) {
        val first = month.atDay(1).toEpochDay()
        val last = month.atEndOfMonth().toEpochDay()
        library.events.filter { it.day in first..last }.sumOf { it.episodes }
    }

    Screen(heading = "Diary", onBack = onBack) {
        Spacer(Modifier.height(Space.s2))

        // The month, and the two ways out of it. Forward stops at the month you are in:
        // there is nothing in the future to look at, and a button that goes somewhere empty
        // for ever is a button that lies about having something behind it.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Step(Icons.AutoMirrored.Rounded.ArrowBack, "Month before") {
                month = month.minusMonths(1)
            }
            Text(
                "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
                style = Cue.type.h2,
                color = Cue.colors.fg,
            )
            if (month < YearMonth.from(today)) {
                Step(Icons.AutoMirrored.Rounded.ArrowForward, "Month after") {
                    month = month.plusMonths(1)
                }
            } else {
                Spacer(Modifier.size(Size.touch))
            }
        }

        Spacer(Modifier.height(Space.s2))
        Weekdays()
        Spacer(Modifier.height(Space.fine))
        Grid(month, today, byDay, onOpen)

        Spacer(Modifier.height(Space.s3))
        SectionLabel("This month")
        Text(
            when {
                watched == 0 -> "Nothing marked yet."
                episodes == watched -> "$watched marked."
                else -> "$watched marked, $episodes episodes in all."
            },
            style = Cue.type.body,
            color = Cue.colors.dim,
        )
        Spacer(Modifier.height(Space.s5))
    }
}

/** One of the two month arrows, sized to a thumb. */
@Composable
private fun Step(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    what: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(Size.touch)
            .clip(RoundedCornerShape(Radius.sm))
            .clickable(onClickLabel = what, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = what, tint = Cue.colors.fg, modifier = Modifier.size(20.dp))
    }
}

/** The seven letters above the grid, in the order this device's locale starts its week. */
@Composable
private fun Weekdays() {
    val days = remember { weekOrder() }
    Row(Modifier.fillMaxWidth()) {
        days.forEach { d ->
            Text(
                d.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                style = Cue.type.micro,
                color = Cue.colors.dim,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun weekOrder(): List<java.time.DayOfWeek> {
    val first = java.time.temporal.WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return (0..6).map { first.plus(it.toLong()) }
}

/**
 * The month as six rows of seven, posters on the days that have one.
 *
 * Built as rows rather than a lazy grid because a month is thirty-odd cells: it all fits on
 * the screen at once, and a lazy grid inside a scrolling column is a fight about who owns
 * the scroll.
 */
@Composable
private fun Grid(
    month: YearMonth,
    today: LocalDate,
    byDay: Map<Long, List<Title>>,
    onOpen: (String) -> Unit,
) {
    val order = remember { weekOrder() }
    val lead = remember(month, order) {
        // How many blanks before the first, counted from whichever day this locale starts on.
        val firstOfMonth = month.atDay(1).dayOfWeek
        ((firstOfMonth.value - order.first().value) + 7) % 7
    }
    val cells = remember(month, lead) {
        val total = lead + month.lengthOfMonth()
        val rows = (total + 6) / 7
        (0 until rows * 7).map { i ->
            val day = i - lead + 1
            if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.fine)) {
        cells.chunked(7).forEach { week ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.fine),
            ) {
                week.forEach { date ->
                    Box(Modifier.weight(1f)) {
                        if (date == null) Spacer(Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                        else Day(date, date == today, byDay[date.toEpochDay()].orEmpty(), onOpen)
                    }
                }
            }
        }
    }
}

/**
 * One day.
 *
 * A day you watched something is its poster with the date small in the corner; a day you did
 * not is the date on the panel colour. The poster is the point -- a month of them is the
 * month, readable at a glance in a way a grid of numbers never is.
 */
@Composable
private fun Day(
    date: LocalDate,
    isToday: Boolean,
    titles: List<Title>,
    onOpen: (String) -> Unit,
) {
    val first = titles.firstOrNull()
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(Radius.xs))
            .background(if (first == null) Cue.colors.bg2 else Cue.colors.bg0)
            .then(
                if (first == null) Modifier
                else Modifier.clickable(
                    onClickLabel = "${first.name} on ${date.dayOfMonth}",
                    role = Role.Button,
                ) { onOpen(first.id) }
            ),
    ) {
        if (first != null) {
            Cover(first.art, first.name, first.poster, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
        }
        // The number sits on every cell, on a poster as well as on an empty day, because a
        // calendar you cannot find the 14th in is not a calendar. On a poster it gets its own
        // dark plate rather than a shadow, so it is readable whatever the artwork is doing.
        Text(
            "${date.dayOfMonth}",
            style = Cue.type.micro.copy(
                fontWeight = if (isToday) FontWeight.W700 else FontWeight.W500,
            ),
            color = when {
                first != null -> androidx.compose.ui.graphics.Color.White
                isToday -> Cue.colors.accent
                else -> Cue.colors.dim
            },
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(Space.fine)
                .then(
                    if (first == null) Modifier
                    else Modifier
                        .clip(RoundedCornerShape(Radius.xs))
                        .background(androidx.compose.ui.graphics.Color(0xB3000000))
                        .padding(horizontal = Space.fine)
                ),
        )
        // More than one in a day is common and worth saying, but the second poster would be
        // unreadable at this size, so it is a count instead.
        if (titles.size > 1) {
            Text(
                "+${titles.size - 1}",
                style = Cue.type.micro,
                color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Space.fine)
                    .clip(RoundedCornerShape(Radius.xs))
                    .background(androidx.compose.ui.graphics.Color(0xB3000000))
                    .padding(horizontal = Space.fine),
            )
        }
    }
}
