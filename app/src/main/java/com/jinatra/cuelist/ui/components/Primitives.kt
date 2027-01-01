package com.jinatra.cuelist.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jinatra.cuelist.ui.theme.Motion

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
fun NavRow(
    label: String,
    sub: String? = null,
    divider: Boolean = true,
    /** A row that takes something away, coloured like the warning it is. */
    danger: Boolean = false,
    onClick: () -> Unit,
) {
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
                Text(label, style = Cue.type.body,
                    color = if (danger) Cue.colors.error else Cue.colors.fg)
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

/**
 * What a button does, said in colour before it is read.
 *
 * [Primary] is the thing the screen is for and wears the accent. [Ghost] is the other way on,
 * and is quiet. [Danger] takes something away and cannot always be undone, so it is the one
 * colour on the screen that means stop: a button that removes a title should never look
 * exactly like the one that adds it.
 */
enum class ButtonTone { Primary, Ghost, Danger }

/**
 * A word that changes into another word, rather than being swapped for it.
 *
 * Several controls in this app say what they do and then say something else once they have
 * done it: "Add to my list" becomes "Mark as watched", "Add" becomes "On your list". Drawn
 * plainly, that is a blink -- one string is torn out of the layout and a different one
 * appears in its place, and because the two are rarely the same length the whole row jumps
 * sideways at the same moment. The eye reads it as a glitch, not as an answer to the tap.
 *
 * Here the outgoing word sinks and fades while the incoming one rises into its place, and
 * the box holding them springs to its new width rather than cutting to it. The press and the
 * result are then one movement instead of two events.
 *
 * The direction is deliberate: the new word comes up from below, the way a thing that has
 * just happened arrives. Reversing it reads as undoing.
 */
@Composable
fun MorphText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
) {
    val travel = with(LocalDensity.current) { (style.lineHeight.toDp() * Motion.TRAVEL).roundToPx() }
    AnimatedContent(
        targetState = text,
        modifier = modifier.animateContentSize(
            spring(Motion.DAMPING, Motion.STIFF_SHAPE, IntSize.VisibilityThreshold)
        ),
        transitionSpec = {
            val inSpec = spring<IntOffset>(Motion.DAMPING, Motion.STIFF_SHAPE, IntOffset.VisibilityThreshold)
            (slideInVertically(inSpec) { travel } + fadeIn(spring(stiffness = Motion.STIFF_QUICK)))
                .togetherWith(
                    slideOutVertically(inSpec) { -travel } +
                        fadeOut(spring(stiffness = Motion.STIFF_QUICK))
                )
        },
        label = "morph",
    ) { shown ->
        Text(shown, style = style, color = color, textAlign = textAlign, maxLines = maxLines)
    }
}

/**
 * The give under a thumb.
 *
 * A control that does not move when it is pressed leaves the person wondering whether the tap
 * landed at all, and the usual ripple says only "something was touched here", not "this
 * thing". Shrinking the control itself says it, and on a spring it comes back with the same
 * weight everything else in the app moves with.
 */
@Composable
fun Modifier.springPress(interactions: MutableInteractionSource): Modifier {
    val held by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (held) Motion.PRESSED else 1f,
        animationSpec = spring(Motion.DAMPING, Motion.STIFF_QUICK),
        label = "press",
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bg = when (tone) {
        ButtonTone.Primary -> Cue.colors.accent
        ButtonTone.Danger -> Cue.colors.error
        ButtonTone.Ghost -> Cue.colors.bg2
    }
    val fg = when (tone) {
        ButtonTone.Primary -> Cue.colors.onAccent
        // The error colour is light on a dark page and dark on a light one, so the ink on it
        // is the other way round from the page's own. Taking fg here would put pale text on
        // pale salmon in the dark themes.
        ButtonTone.Danger -> if (Cue.colors.isDark) Cue.colors.bg0 else Color.White
        ButtonTone.Ghost -> Cue.colors.fg
    }
    // A button that changes tone -- the add button going green, a control losing its accent
    // as it is disabled -- crosses to the new colour rather than cutting to it.
    val fill by animateColorAsState(
        if (enabled) bg else Cue.colors.bg2,
        spring(Motion.DAMPING, Motion.STIFF_QUICK),
        label = "fill",
    )
    val ink by animateColorAsState(
        if (enabled) fg else Cue.colors.dim,
        spring(Motion.DAMPING, Motion.STIFF_QUICK),
        label = "ink",
    )
    val interactions = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            // The touch floor, and no more. At 56dp with a heading face inside, a button was
            // the largest thing on screens whose point was the content above it; two of them
            // stacked read as the screen itself. 48 is what a thumb needs, which is the only
            // thing the height was ever for.
            .defaultMinSize(minHeight = Size.touch)
            .springPress(interactions)
            .clip(CircleShape)
            .background(fill)
            .clickable(
                enabled = enabled,
                onClickLabel = text,
                role = Role.Button,
                interactionSource = interactions,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            // Twice as much either side as above and below, which is the proportion a pill
            // wants; the minimum height above keeps the target honest whatever the padding.
            .padding(horizontal = Space.s2, vertical = Space.s1),
        horizontalArrangement = Arrangement.spacedBy(Space.fine, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        }
        MorphText(
            text,
            // The text face, not the display one. A button is a label on an action, and
            // Unbounded at W700 made every one of them shout over the heading it sat under.
            style = Cue.type.body.copy(fontWeight = FontWeight.W700),
            color = ink,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/**
 * Two buttons across one row, rather than two bands one above the other.
 *
 * A full-width button is a claim on the screen; two of them stacked read as the point of the
 * screen, whatever was above them. Side by side they are what they actually are, two choices
 * of the same weight, and they cost one line instead of three. Both take the height of the
 * taller, so a label that needs two lines does not leave the other one floating.
 *
 * Each child passes `Modifier.weight(1f).fillMaxHeight()`. Labels have to be short enough for
 * half a phone; this is a reason to shorten them, not a reason to stack.
 */
@Composable
fun ButtonPair(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(Space.s1),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * @param tight for a chip whose width is set from outside, as in a row that shares the width
 *   out evenly. The usual padding is sized for a chip that is as wide as its word; in a slot
 *   that is already decided it only eats the word.
 */
@Composable
fun Chip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    tight: Boolean = false,
    onClick: () -> Unit,
) {
    // Choosing among chips is the commonest thing anyone does on the filter rows, so this is
    // the motion that gets seen most: the accent flows from the old choice to the new one
    // rather than both of them blinking at once.
    val fill by animateColorAsState(
        if (selected) Cue.colors.accent else Cue.colors.bg2,
        spring(Motion.DAMPING, Motion.STIFF_QUICK),
        label = "chipFill",
    )
    val ink by animateColorAsState(
        if (selected) Cue.colors.onAccent else Cue.colors.dim,
        spring(Motion.DAMPING, Motion.STIFF_QUICK),
        label = "chipInk",
    )
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier
            .defaultMinSize(minHeight = Size.touch)
            .springPress(interactions)
            .clip(CircleShape)
            .background(fill)
            .selectable(
                selected,
                role = Role.RadioButton,
                interactionSource = interactions,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = if (tight) Space.s1 else Space.s2, vertical = Space.s1),
        contentAlignment = Alignment.Center,
    ) {
        MorphText(
            text,
            style = Cue.type.micro,
            color = ink,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * A filter that opens, rather than one that runs off the side of the screen.
 *
 * A row of chips wide enough to scroll hides its own options: what is past the edge is only
 * found by dragging, and the chosen one scrolls out of sight as soon as you look at the rest.
 * Three of those rows stacked filled the screen above My list before one poster showed. This
 * says what is chosen in the space of a single chip and shows everything when it is asked to.
 */
@Composable
fun Picker(
    label: String,
    value: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    onPick: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val picked = options.indexOf(value)
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Size.touch)
                .clip(CircleShape)
                .background(Cue.colors.bg2)
                .clickable(onClickLabel = "$label: $value", role = Role.Button) { open = true }
                .padding(horizontal = Space.s2, vertical = Space.s1),
            horizontalArrangement = Arrangement.spacedBy(Space.fine),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                value,
                style = Cue.type.micro,
                color = Cue.colors.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Cue.colors.dim,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            // The menu's own surface is Material's, which is not one of this app's; painting
            // the content area is what works on every version of the library.
            modifier = Modifier.background(Cue.colors.bg2),
        ) {
            options.forEachIndexed { i, o ->
                DropdownMenuItem(
                    text = {
                        Text(
                            o,
                            style = Cue.type.body,
                            color = if (i == picked) Cue.colors.accent else Cue.colors.fg,
                        )
                    },
                    onClick = { open = false; onPick(i) },
                )
            }
        }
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
