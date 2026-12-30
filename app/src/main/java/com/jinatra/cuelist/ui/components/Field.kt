package com.jinatra.cuelist.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space

/**
 * A field with a label you can read.
 *
 * Never a placeholder standing in for a label: the moment someone types, a placeholder is gone
 * and the field no longer says what it is. The hint inside is extra, and the error sits beneath
 * the field it belongs to rather than at the foot of the form.
 *
 * [labelVisible] is the one exception, and it is narrow. On a screen whose heading already
 * names the single thing on it — a search screen called "Add a title", with one box — drawing
 * the label as well stacks three lines of chrome above the only control, each saying a version
 * of the same thing. Passing false drops the drawn line and hands [label] to the field as its
 * accessible name instead, so nothing is unlabelled; it is never for a form with two fields in
 * it, where the heading cannot name them both.
 */
@Composable
fun Field(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    modifier: Modifier = Modifier,
    labelVisible: Boolean = true,
    hint: String = "",
    error: String? = null,
    help: String? = null,
    singleLine: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp = 56.dp,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
) {
    // Compose on its own scrolls only far enough to show the cursor, which leaves the box's
    // lower edge under the keyboard. Asking for the whole field instead -- label, box and any
    // error -- and asking again on every step of the keyboard's animation, so the last request
    // is the one made against the full keyboard height rather than a half-open one.
    val bring = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboard) {
        if (focused) runCatching { bring.bringIntoView() }
    }
    Column(modifier.fillMaxWidth().bringIntoViewRequester(bring)) {
        if (labelVisible) {
            Text(label, style = Cue.type.h3, color = Cue.colors.fg)
            if (help != null) {
                Text(help, style = Cue.type.micro, color = Cue.colors.dim)
            }
            Spacer(Modifier.height(Space.s1))
        }
        val selection = TextSelectionColors(
            handleColor = Cue.colors.accent,
            backgroundColor = Cue.colors.accent.copy(alpha = 0.3f),
        )
        CompositionLocalProvider(LocalTextSelectionColors provides selection) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = minHeight)
                    .clip(RoundedCornerShape(Radius.md))
                    .background(Cue.colors.bg2)
                    .border(
                        Size.hairline,
                        if (error != null) Cue.colors.error else Cue.colors.hairline,
                        RoundedCornerShape(Radius.md),
                    )
                    .padding(horizontal = Space.s2, vertical = Space.s2),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty() && hint.isNotEmpty()) {
                    Text(hint, style = Cue.type.body, color = Cue.colors.dim)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValue,
                    singleLine = singleLine,
                    textStyle = Cue.type.body.copy(color = Cue.colors.fg),
                    cursorBrush = SolidColor(Cue.colors.accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = imeAction,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        .semantics { if (!labelVisible) contentDescription = label },
                )
            }
        }
        if (error != null) {
            Spacer(Modifier.height(Space.s1))
            Text(error, style = Cue.type.micro, color = Cue.colors.error)
        }
    }
}
