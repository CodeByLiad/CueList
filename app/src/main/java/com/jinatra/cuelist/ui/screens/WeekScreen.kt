package com.jinatra.cuelist.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Week
import com.jinatra.cuelist.data.WeekDay
import com.jinatra.cuelist.data.WeekItem
import com.jinatra.cuelist.ui.components.Cover
import com.jinatra.cuelist.ui.components.EmptyNote
import com.jinatra.cuelist.ui.components.Hairline
import com.jinatra.cuelist.ui.components.Screen
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import java.time.LocalDate

/**
 * The next seven days.
 *
 * Every day is drawn, including the empty ones. A calendar that hid them would be a list of
 * dates with gaps you could not see, and the shape of the week — three quiet days, then two
 * things on Thursday — is most of what someone opens this for.
 */
@Composable
fun WeekScreen(
    library: Library,
    today: LocalDate,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val week = remember(library, today) { Week.of(library.titles, today) }

    Screen(
        heading = "This week",
        sub = when (week.count) {
            0 -> "Nothing dated in the next seven days."
            1 -> "One thing is dated in the next seven days."
            else -> "${week.count} things are dated in the next seven days."
        },
        onBack = onBack,
    ) {
        Spacer(Modifier.height(Space.s3))

        if (week.isEmpty) {
            EmptyNote("No episode, premiere or release on your list falls in the next seven days.")
            val next = week.next
            if (next != null) {
                Hairline()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Size.bar)
                        .clickable(onClickLabel = next.name, role = Role.Button) { onOpen(next.titleId) }
                        .padding(vertical = Space.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Next after that", style = Cue.type.micro, color = Cue.colors.dim)
                        Spacer(Modifier.height(Space.fine))
                        Text(next.name, style = Cue.type.h3, color = Cue.colors.fg)
                        Text(
                            "${next.what} \u00b7 ${next.date}",
                            style = Cue.type.micro, color = Cue.colors.dim,
                        )
                    }
                    Text(
                        if (next.away == 1) "1 day" else "${next.away} days",
                        style = Cue.type.micro, color = Cue.colors.dim,
                    )
                }
            }
        } else {
            week.days.forEach { day -> DayBlock(day, onOpen) }
        }
    }
}

/**
 * A day, drawn at one of two weights.
 *
 * A quiet day gets a single line and a quarter of the height: it still has to be there, or you
 * could not see the shape of the week, but a full heading and a "Nothing dated" paragraph for
 * each of six empty days pushed the one thing that is happening most of a screen down.
 */
@Composable
private fun DayBlock(day: WeekDay, onOpen: (String) -> Unit) {
    if (day.items.isEmpty()) {
        Spacer(Modifier.height(Space.s2))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                day.name,
                style = Cue.type.body,
                color = if (day.isToday) Cue.colors.accent else Cue.colors.dim,
            )
            Spacer(Modifier.width(Space.s1))
            Text(day.date, style = Cue.type.micro, color = Cue.colors.dim)
            Spacer(Modifier.weight(1f))
            Text("—", style = Cue.type.micro, color = Cue.colors.dim)
        }
        Spacer(Modifier.height(Space.s2))
        Hairline()
        return
    }

    Spacer(Modifier.height(Space.s3))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(
            day.name,
            style = Cue.type.h3.copy(fontWeight = FontWeight.W700),
            // Today is the one day you are standing on, so it is the one in the accent.
            color = if (day.isToday) Cue.colors.accent else Cue.colors.fg,
        )
        Spacer(Modifier.width(Space.s1))
        Text(day.date, style = Cue.type.micro, color = Cue.colors.dim)
    }
    Spacer(Modifier.height(Space.s1))
    Hairline()
    day.items.forEach { item -> ItemRow(item, onOpen) }
}

@Composable
private fun ItemRow(item: WeekItem, onOpen: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Size.bar)
            .clickable(onClickLabel = item.name, role = Role.Button) { onOpen(item.titleId) }
            .padding(vertical = Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(Size.rowArt)
                .height(72.dp)
                .clip(RoundedCornerShape(Radius.md))
        ) { Cover(item.art, item.name, item.poster, Modifier.size(Size.rowArt, 72.dp)) }
        Spacer(Modifier.width(Space.s2))
        Column(Modifier.weight(1f)) {
            Text(
                item.name,
                style = Cue.type.h3, color = Cue.colors.fg,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(item.what, item.sub).filter { it.isNotBlank() }.joinToString(" \u00b7 "),
                style = Cue.type.micro, color = Cue.colors.dim,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.moved) {
            Spacer(Modifier.width(Space.s1))
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(Cue.colors.bg2)
                    .padding(horizontal = Space.s2, vertical = Space.fine),
            ) {
                Text("Moved", style = Cue.type.micro, color = Cue.colors.dim)
            }
        }
    }
}
