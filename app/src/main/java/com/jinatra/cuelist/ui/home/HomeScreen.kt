package com.jinatra.cuelist.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.ui.components.Badge
import com.jinatra.cuelist.ui.components.Hairline
import com.jinatra.cuelist.ui.components.PosterArt
import com.jinatra.cuelist.ui.components.ProgressTrack
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space

@Composable
fun HomeScreen(
    library: Library,
    onOpenTitle: (Title) -> Unit,
    modifier: Modifier = Modifier,
) {
    val watching = library.titles.filter { it.status == Status.Watching }
    val wishlist = library.titles.filter { it.status == Status.Wishlist }

    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = Space.s2, end = Space.s2, bottom = Space.s3,
        ),
    ) {
        item {
            Text(
                "Jump back in",
                style = Cue.type.h1,
                color = Cue.colors.fg,
                modifier = Modifier.padding(vertical = Space.s2),
            )
        }
        items(watching, key = { it.id }) { title ->
            ContinueRow(library, title, onOpenTitle)
            Hairline()
        }
        item { SectionHeading("Airing this week") }
        items(airingSoon, key = { it.first }) { (name, detail, day) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = Space.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = Cue.type.h3, color = Cue.colors.fg, maxLines = 1)
                    Text(detail, style = Cue.type.micro, color = Cue.colors.dim, maxLines = 1)
                }
                Badge(day)
            }
            Hairline()
        }
        item { SectionHeading("Wishlist") }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { }
                    .padding(vertical = Space.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${wishlist.size} titles waiting",
                        style = Cue.type.h3, color = Cue.colors.fg,
                    )
                    Text(
                        wishlist.joinToString(" · ") { it.name },
                        style = Cue.type.micro, color = Cue.colors.dim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight, contentDescription = null,
                    tint = Cue.colors.dim,
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        style = Cue.type.h3,
        color = Cue.colors.fg,
        modifier = Modifier.padding(top = Space.s3, bottom = Space.s1),
    )
}

/**
 * A row is anchored by its artwork on the left and its one action on the right, with the
 * progress track carrying the number rather than a percentage in words.
 */
@Composable
private fun ContinueRow(library: Library, title: Title, onOpen: (Title) -> Unit) {
    val next = library.nextEpisode(title)
    val season = next?.season ?: title.seasons.keys.maxOrNull() ?: 1
    val (done, total) = library.seasonProgress(title, season)
    val code = next?.let {
        if (title.showSeason) "S${it.season} E${it.number}" else "E${it.number}"
    } ?: "Finished"

    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen(title) }
            .padding(vertical = Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterArt(
            title.art,
            Modifier
                .width(Size.rowArt)
                .size(width = Size.rowArt, height = Size.rowArt * 3 / 2)
                .clip(RoundedCornerShape(Radius.xs)),
        )
        Spacer(Modifier.width(Space.s2))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.fine)) {
            Text(
                title.name, style = Cue.type.h3, color = Cue.colors.fg,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (next == null) "Finished" else "$code · ${next.title}",
                style = Cue.type.micro, color = Cue.colors.dim,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            ProgressTrack(if (total == 0) 0f else done.toFloat() / total)
        }
        Spacer(Modifier.width(Space.s2))
        Icon(Icons.Rounded.MoreHoriz, contentDescription = null, tint = Cue.colors.dim)
    }
}

private val airingSoon = listOf(
    Triple("Severance", "S2 E9 · The After Hours", "Thu"),
    Triple("Invincible", "S4 E3 · This Must Come As A Shock", "Fri"),
)
