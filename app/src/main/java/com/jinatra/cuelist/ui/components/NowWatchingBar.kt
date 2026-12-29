package com.jinatra.cuelist.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.NextUp
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space

/**
 * The direction. The next unwatched episode sits above the navigation on every screen and never
 * leaves it; one tap marks it watched and the bar advances.
 *
 * Three states, because a bar that is always visible has to be right in all of them:
 *  - the next episode has aired, so it is markable;
 *  - the next episode has not aired, so the bar shows its air date and the button is disabled
 *    rather than inviting a tap that would lie;
 *  - nothing is left, so the bar says so instead of showing a fabricated episode.
 */
@Composable
fun NowWatchingBar(
    next: NextUp?,
    progress: Float,
    onMark: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Cue.colors
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Space.s1)
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.bg1)
            .border(Size.hairline, colors.hairline, RoundedCornerShape(Radius.md))
            .clickable(enabled = next != null, onClick = onOpen)
    ) {
        Row(
            Modifier.padding(Space.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (next != null) {
                PosterArt(
                    next.title.art,
                    Modifier
                        .size(Size.rowArt)
                        .clip(RoundedCornerShape(Radius.xs)),
                )
                Spacer(Modifier.width(Space.s2))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (next == null) "All caught up" else "NEXT UP",
                    style = Cue.type.micro,
                    color = colors.dim,
                    maxLines = 1,
                )
                Text(
                    next?.title?.name ?: "Nothing left to watch",
                    style = Cue.type.h3,
                    color = colors.fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (next != null) {
                    Text(
                        "${next.code()} · " +
                            if (next.markable) next.episode.title else next.episode.meta,
                        style = Cue.type.micro,
                        color = colors.dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (next != null) {
                Spacer(Modifier.width(Space.s2))
                MarkButton(enabled = next.markable, onClick = onMark, label = markLabel(next))
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .background(colors.accent)
        )
    }
}

private fun markLabel(next: NextUp): String {
    val code = next.code()
    return if (next.markable) "Mark $code, ${next.episode.title}, watched"
    else "$code has not aired yet"
}

/**
 * 48dp touch target around a 32dp mark. The disabled state keeps full opacity on the glyph and
 * drops the fill, so an unaired episode reads as "not yet" rather than as a broken control.
 */
@Composable
private fun MarkButton(enabled: Boolean, onClick: () -> Unit, label: String) {
    val colors = Cue.colors
    Box(
        Modifier
            .size(Size.touch)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(Size.mark)
                .clip(CircleShape)
                .background(if (enabled) colors.accent else colors.bg2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (enabled) Icons.Rounded.Check else Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (enabled) colors.onAccent else colors.dim,
                modifier = Modifier.size(if (enabled) 20.dp else 16.dp),
            )
        }
    }
}
