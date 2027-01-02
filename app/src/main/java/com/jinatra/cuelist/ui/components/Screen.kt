package com.jinatra.cuelist.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space

/**
 * Every screen that is not the road. A back control that is always in the same place, a heading
 * in the same tier, and one scrolling column with the same margins, so moving between them is
 * never a relearn.
 */
@Composable
fun Screen(
    heading: String,
    onBack: () -> Unit,
    sub: String? = null,
    /**
     * Where this screen is scrolled to.
     *
     * Defaulted here and hoisted by the screens you leave and come back to. A screen that
     * makes its own dies with the composition, so opening a title from halfway down a list
     * and pressing back put you at the top of that list again, with the thing you had just
     * been reading about somewhere below the fold.
     */
    scroll: ScrollState = rememberScrollState(),
    action: @Composable (() -> Unit)? = null,
    beside: @Composable (RowScope.() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Cue.colors.bg1)
            .statusBarsPadding()
            // Before the scroll, so the keyboard shortens the viewport instead of covering it.
            // Edge to edge means the window itself does not resize, so without this a field
            // near the bottom simply sits underneath the keyboard with no way to scroll to it.
            .imePadding()
            .verticalScroll(scroll)
            .padding(horizontal = Space.s3)
            .navigationBarsPadding()
            .padding(bottom = Space.s7)
            // What names the screen to a screen reader. Where [beside] takes the heading's
            // place there is no h1 left to announce, and paneTitle is the thing meant for
            // that: it names the screen without drawing a pixel.
            .semantics { paneTitle = heading },
    ) {
        Spacer(Modifier.height(Space.s3))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement =
                if (beside == null) Arrangement.SpaceBetween else Arrangement.spacedBy(Space.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Beside a control, the word "Back" is width the control wants more: the arrow
            // on its own is the same button and the same target.
            BackButton(onBack, compact = beside != null)
            if (beside != null) beside()
            if (action != null) action()
        }
        // A screen whose one control can say what the screen is does not also need a heading
        // saying it. On Add a title that was a back button, a 28sp line repeating the button
        // you pressed to get here, and only then the field.
        if (beside == null) {
            Spacer(Modifier.height(Space.s3))
            Text(heading, style = Cue.type.h1, color = Cue.colors.fg)
            if (sub != null) {
                Spacer(Modifier.height(Space.s1))
                Text(sub, style = Cue.type.body, color = Cue.colors.dim)
            }
        }
        content()
    }
}

@Composable
fun BackButton(onBack: () -> Unit, compact: Boolean = false) {
    Row(
        Modifier
            .defaultMinSize(minWidth = Size.touch, minHeight = Size.touch)
            .clip(CircleShape)
            .background(Cue.colors.bg2)
            .clickable(onClickLabel = "Back", role = Role.Button, onClick = onBack)
            .padding(horizontal = if (compact) Space.fine else Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.fine, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null,
            tint = Cue.colors.fg, modifier = Modifier.size(20.dp),
        )
        if (!compact) Text("Back", style = Cue.type.h3, color = Cue.colors.fg)
    }
}

/** A pill in the top-right of a screen, for the one secondary action a screen may carry. */
@Composable
fun TopAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .defaultMinSize(minHeight = Size.touch)
            .clip(CircleShape)
            .background(Cue.colors.bg2)
            .clickable(onClickLabel = text, role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.s2),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Cue.type.h3, color = Cue.colors.fg)
    }
}

/** Said once, plainly, where a list has nothing in it. Never a blank screen. */
@Composable
fun EmptyNote(text: String, tight: Boolean = false) {
    // The roomy version is for a screen with nothing on it, where the note is the whole
    // content and wants the middle of the page. Inside a section that has other sections
    // under it, the same padding opens a hole half a screen tall between two lists, so a
    // note that is only one part of a page asks for the tight one.
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = if (tight) Space.s2 else Space.s7),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Cue.type.body, color = Cue.colors.dim)
    }
}
