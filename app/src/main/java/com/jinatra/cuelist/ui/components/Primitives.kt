package com.jinatra.cuelist.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space

/** A step in tone, never a line, except where a list genuinely needs one between rows. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(Size.hairline)
            .background(Cue.colors.hairline)
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = Cue.type.micro,
        color = Cue.colors.dim,
        modifier = modifier.padding(top = Space.s4, bottom = Space.s1),
    )
}

/**
 * A grouped block of rows. One bordered surface, and the rows inside it carry no border of
 * their own: a card inside a card is the thing the standards forbid outright.
 */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(Cue.colors.bg2)
            .padding(horizontal = Space.s2)
    ) { content() }
}

@Composable
private fun RowShell(
    modifier: Modifier = Modifier,
    divider: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(modifier) {
        content()
        if (divider) Hairline()
    }
}

@Composable
fun InfoRow(label: String, value: String? = null, sub: String? = null, divider: Boolean = true) {
    RowShell(divider = divider) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Size.bar)
                .padding(vertical = Space.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = Cue.type.body, color = Cue.colors.fg)
                if (sub != null) Text(sub, style = Cue.type.micro, color = Cue.colors.dim)
            }
            if (value != null) {
                Text(value, style = Cue.type.body, color = Cue.colors.dim)
            }
        }
    }
}

/**
 * A row that opens to show the rest, for detail that is asked for rather than read.
 *
 * The standards put secondary matter behind a disclosure instead of stacking it on the screen,
 * where it pushes the thing somebody actually came to do below the fold. Closed to start with,
 * so the label has to say enough that a person can decide whether to open it.
 */
@Composable
fun Disclosure(label: String, divider: Boolean = true, body: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    RowShell(divider = divider) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Size.bar)
                .clickable(onClickLabel = label, role = Role.Button) { open = !open }
                .padding(vertical = Space.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = Cue.type.body, color = Cue.colors.fg, modifier = Modifier.weight(1f))
            Icon(
                Icons.Rounded.ChevronRight, contentDescription = null,
                tint = Cue.colors.dim,
                modifier = Modifier.size(20.dp).rotate(if (open) 90f else 0f),
            )
        }
        if (open) Column(Modifier.padding(bottom = Space.s2)) { body() }
    }
}

@Composable
fun NavRow(label: String, sub: String? = null, divider: Boolean = true, onClick: () -> Unit) {
    RowShell(divider = divider) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Size.bar)
                .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
                .padding(vertical = Space.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = Cue.type.body, color = Cue.colors.fg)
                if (sub != null) Text(sub, style = Cue.type.micro, color = Cue.colors.dim)
            }
            Icon(
                Icons.Rounded.ChevronRight, contentDescription = null,
                tint = Cue.colors.dim, modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun ToggleRow(
    label: String,
    sub: String? = null,
    checked: Boolean,
    divider: Boolean = true,
    onCheck: (Boolean) -> Unit,
) {
    RowShell(divider = divider) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Size.bar)
                .toggleable(value = checked, role = Role.Switch) { onCheck(it) }
                .padding(vertical = Space.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = Cue.type.body, color = Cue.colors.fg)
                if (sub != null) Text(sub, style = Cue.type.micro, color = Cue.colors.dim)
            }
            // Without this the sentence runs right up to the track and reads as clipped.
            Spacer(Modifier.width(Space.s2))
            Switch(checked)
        }
    }
}

/**
 * The track is 52 by 30, but it sits inside a 48-tall box so the whole row's hit area clears
 * the floor. Drawn here rather than taken from Material so it inherits the accent exactly.
 */
@Composable
private fun Switch(checked: Boolean) {
    val offset by animateDpAsState(if (checked) 22.dp else 0.dp, label = "knob")
    Box(
        Modifier
            .width(52.dp)
            .height(Size.touch)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(CircleShape)
                .background(if (checked) Cue.colors.accent else Cue.colors.bg0)
                .border(Size.hairline, if (checked) Cue.colors.accent else Cue.colors.hairline, CircleShape)
        )
        Box(
            Modifier
                .padding(start = Space.fine)
                .padding(start = offset)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) Cue.colors.onAccent else Cue.colors.dim)
        )
    }
}

enum class ButtonTone { Primary, Ghost }

@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bg = if (tone == ButtonTone.Primary) Cue.colors.accent else Cue.colors.bg2
    val fg = if (tone == ButtonTone.Primary) Cue.colors.onAccent else Cue.colors.fg
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(CircleShape)
            .background(if (enabled) bg else Cue.colors.bg2)
            .clickable(enabled = enabled, onClickLabel = text, role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.s1, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) fg else Cue.colors.dim, modifier = Modifier.size(20.dp))
        }
        Text(text, style = Cue.type.h3, color = if (enabled) fg else Cue.colors.dim)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .defaultMinSize(minHeight = Size.touch)
            .clip(CircleShape)
            .background(if (selected) Cue.colors.accent else Cue.colors.bg2)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Space.s2, vertical = Space.s1),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = Cue.type.micro,
            color = if (selected) Cue.colors.onAccent else Cue.colors.dim,
        )
    }
}

/** Tapping the star you already gave clears the rating, so no tap is ever dead. */
@Composable
fun Stars(rating: Int, onRate: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.fine)) {
        (1..5).forEach { n ->
            val on = n <= rating
            Box(
                Modifier
                    .size(Size.touch)
                    .clickable(
                        onClickLabel = if (on) "Clear the rating" else "Rate $n of 5",
                        role = Role.Button,
                    ) { onRate(n) }
                    .semantics { contentDescription = "$n of 5" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (on) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = if (on) Cue.colors.accent else Cue.colors.dim,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

/** A swatch in the appearance grid: a 48 hit area around a 36 dot, with a ring when chosen. */
@Composable
fun Swatch(color: Color, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        // The name under the dot is part of the button, not a caption beside it. Reaching for
        // the word "Cinnabar" and having nothing happen is the kind of miss nobody reports and
        // everybody notices, and it widens the target from 48dp to the whole column.
        Modifier
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.fine),
    ) {
        Box(
            Modifier
                .size(Size.touch)
                .then(if (selected) Modifier.border(2.dp, Cue.colors.fg, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(Size.mark)
                    .clip(CircleShape)
                    .background(color)
                    .border(Size.hairline, Cue.colors.hairline, CircleShape)
            )
        }
        Text(
            label,
            style = Cue.type.micro,
            color = if (selected) Cue.colors.fg else Cue.colors.dim,
        )
    }
}

/**
 * The C, drawn small.
 *
 * The same geometry the opening animates and the launcher icon carries: a centreline at 0.315
 * of the box, a stroke at 0.185 of it, and a 92-degree mouth centred on the right. Keeping the
 * numbers in one place is why a 36dp mark on a sheet is recognisably the thing that just drew
 * itself across the screen a second ago.
 */
@Composable
fun CueMark(size: Dp, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val stroke = this.size.minDimension * 0.185f
        val radius = this.size.minDimension * 0.315f
        drawArc(
            color = color,
            startAngle = 46f,
            sweepAngle = 268f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}
