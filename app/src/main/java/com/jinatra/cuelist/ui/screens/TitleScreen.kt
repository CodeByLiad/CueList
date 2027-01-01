package com.jinatra.cuelist.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.data.Credit
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Posters
import com.jinatra.cuelist.data.Road
import com.jinatra.cuelist.data.Season
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import androidx.compose.ui.text.input.ImeAction
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.EmptyNote
import com.jinatra.cuelist.ui.components.Field
import com.jinatra.cuelist.ui.components.ButtonTone
import com.jinatra.cuelist.ui.components.InfoRow
import com.jinatra.cuelist.ui.components.LocalShowPosters
import com.jinatra.cuelist.ui.components.NavRow
import com.jinatra.cuelist.ui.components.Panel
import com.jinatra.cuelist.ui.components.SectionLabel
import com.jinatra.cuelist.ui.components.Stars
import com.jinatra.cuelist.ui.components.Cover
import com.jinatra.cuelist.ui.components.ToggleRow
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.delay
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.rounded.PlayArrow

/** As long as a place name needs to be, and no longer than a row can show. */
private const val WHERE_MAX = 32

/**
 * One title: what is waiting, what is coming, and the episode grid.
 *
 * The two numbers at the top are the same two the road would show for this title, worded the
 * same way, because a detail screen that disagrees with the screen you came from is worse than
 * one that says less.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitleScreen(
    title: Title,
    library: Library,
    today: LocalDate,
    onBack: () -> Unit,
    onSeen: (Int) -> Unit,
    onSeenTo: (Int) -> Unit,
    onToggleFilm: () -> Unit,
    onStatus: (Status) -> Unit,
    onRate: (Int) -> Unit,
    onWhere: (String) -> Unit,
    onAddToList: (String) -> Unit,
    onRemoveFromList: (String) -> Unit,
    onRemind: (Boolean) -> Unit,
    onRemove: () -> Unit,
    /**
     * Somebody in the credits, tapped. Opens the search already looking for their work.
     *
     * The catalogue answers a name with everything that person has been in, which is the
     * question a cast list actually provokes: not "who is that" but "what else have they
     * done". The face is already on the screen; making it a dead end was the waste.
     */
    onPerson: (String) -> Unit = {},
    /**
     * Whether this is something you track, or something you are only looking at.
     *
     * A result from a search opens this page before it is anything of yours, so you can read
     * what it is and who is in it and then decide. Everything that records what you did with
     * it -- the episode grid, your rating, your lists, where you watch it -- has nothing to
     * record yet, so it is not shown; in its place is the one button that makes it yours.
     */
    saved: Boolean = true,
    onAddToLibrary: () -> Unit = {},
) {
    var sheet by remember { mutableStateOf(false) }
    var whereSheet by remember { mutableStateOf(false) }
    var listsSheet by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var whereDraft by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState()

    val context = LocalContext.current
    val ready = remember(title, today) { Road.ready(listOf(title), today).firstOrNull() }
    val coming = remember(title, today) { Road.coming(listOf(title), today).firstOrNull() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Cue.colors.bg1)
            .verticalScroll(rememberScrollState()),
    ) {
        Box(Modifier.fillMaxWidth().height(330.dp)) {
            Cover(title.art, title.name, title.poster, Modifier.fillMaxSize())
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Cue.colors.bg1,
                        )
                    )
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(Space.s2),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OverArt("Back", Icons.AutoMirrored.Rounded.ArrowBack, onBack)
                if (saved) OverArt(title.status.label, null) { sheet = true }
            }
        }

        Column(
            Modifier
                .offset(y = (-40).dp)
                .padding(horizontal = Space.s3)
                .navigationBarsPadding()
                .padding(bottom = Space.s7),
        ) {
            Text(title.name, style = Cue.type.h1, color = Cue.colors.fg)
            Spacer(Modifier.height(Space.s1))
            Text(
                listOf(title.kind.label, howLong(title), title.certificate, title.note)
                    .filter { it.isNotBlank() }
                    .joinToString(" \u00b7 "),
                style = Cue.type.body, color = Cue.colors.dim,
            )

            // What everyone else made of it, and who made it. Both of these used to be
            // nowhere on the screen, so deciding whether to start something meant leaving
            // the app to find out what it was.
            Scored(title)
            MadeBy(title, onPerson)

            // Only where there is something to count. A film is one film, always, so "1 film
            // ready now" on a film's own page is a number telling you what you already know
            // and taking the largest type on the screen to do it. What a film has to say is
            // whether it is out and whether you have seen it, which the button below says.
            // The one thing this page is for when the title is not yours yet. Accent, always:
            // it is the action the screen exists to offer, and nothing else on it competes.
            if (!saved) {
                Spacer(Modifier.height(Space.s3))
                BigButton("Add to my list", tone = ButtonTone.Primary, onClick = onAddToLibrary)
            }

            // The trailer, where there is one.
            //
            // Ghost rather than accent wherever the page already has a primary action: on a
            // title you have not added, adding it is what the screen is for, and two accent
            // buttons stacked would be the page asking for two things at once. On one that is
            // already yours there is nothing competing, so it can take the accent itself.
            //
            // Absent entirely when TMDB has no YouTube trailer for it, rather than present
            // and disabled: a greyed button is a promise the page cannot keep.
            if (title.trailer.isNotBlank()) {
                Spacer(Modifier.height(Space.s1))
                BigButton(
                    "Watch trailer",
                    tone = if (saved) ButtonTone.Primary else ButtonTone.Ghost,
                    icon = Icons.Rounded.PlayArrow,
                ) { watch(context, title.trailer) }
            }

            if (saved && ready != null && !title.isFilm) {
                Spacer(Modifier.height(Space.s3))
                Counted(ready.count, "${ready.unitTop} ${ready.unitBottom} now")
                // Which one to put on. The count above says there is something waiting; this
                // says what, so the answer does not cost a scroll through the grid below.
                title.nextUp?.let { next ->
                    Spacer(Modifier.height(Space.s1))
                    Text("Next: $next", style = Cue.type.body, color = Cue.colors.fg)
                }
            }
            if (saved && coming != null) {
                Spacer(Modifier.height(if (ready != null) Space.s2 else Space.s3))
                Counted(coming.count, "days until ${coming.caption.lowercase()}")
                Spacer(Modifier.height(Space.s1))
                BigButton(
                    if (title.remind) "Reminder on, the evening before"
                    else "Remind me the day before",
                    tone = if (title.remind) ButtonTone.Ghost else ButtonTone.Primary,
                ) { onRemind(!title.remind) }
            }

            if (!saved) {
                // Nothing below here has anything to say about a title you have not added.
            } else if (title.isFilm) {
                SectionLabel(
                    when {
                        title.seen > 0 -> "Seen it?"
                        ready != null -> "Out now"
                        else -> "Seen it?"
                    },
                )
                BigButton(
                    if (title.seen > 0) "Watched" else "Mark as watched",
                    tone = if (title.seen > 0) ButtonTone.Ghost else ButtonTone.Primary,
                    onClick = onToggleFilm,
                )
            } else {
                SectionLabel("${title.seen} of ${title.episodes} watched")
                if (title.seasons.size > 1) {
                    Seasons(title, onSeen, onSeenTo)
                } else {
                    EpisodeGrid(title, onSeen)
                }
                if (title.aired < title.episodes) {
                    Spacer(Modifier.height(Space.s1))
                    Text(
                        "${title.episodes - title.aired} not out yet",
                        style = Cue.type.micro, color = Cue.colors.dim,
                    )
                }
            }

            if (title.synopsis.isNotBlank()) {
                SectionLabel("What it is")
                // Long enough to tell you whether you want it, short enough that the episode
                // grid is still the thing this screen is for. The rest opens on a tap.
                var whole by remember(title.id) { mutableStateOf(false) }
                val long = title.synopsis.length > 320
                Text(
                    if (whole || !long) title.synopsis else title.synopsis.take(320).trimEnd() + "\u2026",
                    style = Cue.type.body, color = Cue.colors.dim,
                )
                if (long) {
                    Spacer(Modifier.height(Space.s1))
                    Text(
                        if (whole) "Show less" else "Read more",
                        style = Cue.type.micro,
                        color = Cue.colors.accent,
                        modifier = Modifier
                            .defaultMinSize(minHeight = Size.touch)
                            .clickable(
                                onClickLabel = if (whole) "Show less" else "Read the rest",
                                role = Role.Button,
                            ) { whole = !whole }
                            .padding(vertical = Space.s1),
                    )
                }
                if (title.source.isNotBlank()) {
                    Spacer(Modifier.height(Space.s1))
                    Text(
                        "From ${title.source}",
                        style = Cue.type.micro, color = Cue.colors.dim,
                    )
                }
            }

            if (title.cast.isNotEmpty()) {
                SectionLabel("Cast")
                Faces(title.cast, onPerson)
            }

            if (saved) {
                SectionLabel("Your rating")
                Stars(title.rating, onRate)

                SectionLabel("Your own lists")
                Panel {
                    NavRow(
                        if (title.lists.isEmpty()) "Not on any list of yours"
                        else title.lists.joinToString(", "),
                        divider = false,
                    ) { listsSheet = true }
                }

                SectionLabel("Where you watch it")
                Panel {
                    NavRow(
                        title.where.ifBlank { "Not set yet" },
                        divider = false,
                    ) { whereSheet = true }
                }

                SectionLabel("Remove")
                BigButton("Remove from my list", tone = ButtonTone.Danger, onClick = onRemove)
            }
        }
    }

    if (sheet) {
        ModalBottomSheet(
            onDismissRequest = { sheet = false },
            sheetState = sheetState,
            containerColor = Cue.colors.bg2,
        ) {
            Column(Modifier.padding(horizontal = Space.s3).padding(bottom = Space.s5)) {
                Text("Status of ${title.name}", style = Cue.type.h2, color = Cue.colors.fg)
                Spacer(Modifier.height(Space.s2))
                Status.entries.forEachIndexed { i, s ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Size.bar)
                            .clickable(onClickLabel = s.label, role = Role.Button) {
                                onStatus(s); sheet = false
                            },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.label, style = Cue.type.body, color = Cue.colors.fg)
                            if (s == title.status) {
                                Icon(Icons.Rounded.Check, contentDescription = "Chosen", tint = Cue.colors.accent)
                            }
                        }
                    }
                    if (i < Status.entries.lastIndex) {
                        com.jinatra.cuelist.ui.components.Hairline()
                    }
                }
            }
        }
    }

    if (whereSheet) {
        // A place of the user's own: anything they typed that is not one of the nine.
        val own = title.where.takeIf { w ->
            w.isNotBlank() && Catalog.services.none { it.equals(w, ignoreCase = true) }
        }
        ModalBottomSheet(
            onDismissRequest = { whereSheet = false; whereDraft = "" },
            sheetState = sheetState,
            containerColor = Cue.colors.bg2,
        ) {
            Column(
                Modifier
                    // The list is longer than a sheet. Without this the last services sat
                    // below the bottom of the screen with no way to reach them.
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Space.s3)
                    .navigationBarsPadding()
                    .padding(bottom = Space.s5),
            ) {
                Text("Where you watch it", style = Cue.type.h2, color = Cue.colors.fg)
                Spacer(Modifier.height(Space.s2))
                Catalog.services.forEach { s ->
                    ToggleRow(
                        s,
                        checked = title.where.equals(s, ignoreCase = true),
                    ) { on -> onWhere(if (on) s else ""); whereSheet = false }
                }
                if (own != null) {
                    ToggleRow(own, checked = true, divider = false) {
                        onWhere(""); whereSheet = false
                    }
                }
                // The nine are the common ones, not the only ones. A free site, a friend's
                // disc, a cinema down the road: the field takes whatever it really is.
                Spacer(Modifier.height(Space.s3))
                Field(
                    label = "Somewhere else",
                    value = whereDraft,
                    onValue = { whereDraft = it.take(WHERE_MAX) },
                    hint = "Anywhere you watch",
                    imeAction = ImeAction.Done,
                )
                Spacer(Modifier.height(Space.s2))
                BigButton("Watch it there", enabled = whereDraft.isNotBlank()) {
                    onWhere(whereDraft.trim()); whereDraft = ""; whereSheet = false
                }
            }
        }
    }

    if (listsSheet) {
        val all = remember(library) { library.lists() }
        ModalBottomSheet(
            onDismissRequest = { listsSheet = false; draft = "" },
            sheetState = sheetState,
            containerColor = Cue.colors.bg2,
        ) {
            Column(
                Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Space.s3)
                    .navigationBarsPadding()
                    .padding(bottom = Space.s5),
            ) {
                Text("Your own lists", style = Cue.type.h2, color = Cue.colors.fg)
                Spacer(Modifier.height(Space.s2))
                // The sheet stays open on a toggle: putting one title on three lists is the
                // normal case, and closing after each would mean opening it three times.
                all.forEachIndexed { i, (name, count) ->
                    ToggleRow(
                        name,
                        sub = if (count == 1) "1 title" else "$count titles",
                        checked = title.lists.any { it.equals(name, ignoreCase = true) },
                        divider = i < all.lastIndex,
                    ) { on -> if (on) onAddToList(name) else onRemoveFromList(name) }
                }
                // Before the first one exists the sheet was a heading and a text field, which
                // reads as though the lists you made are missing rather than not made yet.
                if (all.isEmpty()) EmptyNote("No lists yet.", tight = true)
                Spacer(Modifier.height(Space.s3))
                Field(
                    label = "Make a new list",
                    value = draft,
                    onValue = { draft = it.take(Library.LIST_NAME_MAX) },
                    hint = "Rewatch",
                    imeAction = ImeAction.Done,
                )
                Spacer(Modifier.height(Space.s2))
                BigButton(
                    "Put it on this list",
                    enabled = Library.cleanListName(draft).isNotEmpty(),
                ) { onAddToList(draft); draft = "" }
            }
        }
    }
}


/**
 * How long it runs: the whole thing for a film, one episode for anything else.
 *
 * Blank when nobody has said, rather than "0 min", because a guess printed as a fact is
 * worse than a gap.
 */
private fun howLong(title: Title): String {
    val m = title.runtime
    if (m <= 0) return ""
    val body = if (m >= 60) {
        val h = m / 60
        val rest = m % 60
        if (rest == 0) "$h h" else "$h h $rest min"
    } else {
        "$m min"
    }
    return if (title.isFilm) body else "$body an episode"
}

/**
 * What everyone else made of it.
 *
 * Out of ten rather than the hundred it is stored as, because out of ten is how every
 * service and every poster says it and the number people carry in their heads. The vote
 * count is beside it at a whisper: an 8.1 from four thousand people and an 8.1 from forty
 * are different claims, and only one line can say which this is.
 */
@Composable
private fun Scored(title: Title) {
    if (title.score <= 0 && title.tomato <= 0 && title.metacritic <= 0) return
    if (title.score > 0) ScoreRow(title)
    Critics(title)
}

/**
 * What the critics made of it, under what everybody made of it.
 *
 * Two numbers out of a hundred, each said with the name of who is saying it, because "85"
 * and "67" side by side with no labels are two facts nobody can use. Only the ones that
 * exist: plenty of films have a tomato and no Metacritic, and a missing score shown as 0%
 * would read as a verdict rather than as a gap.
 */
@Composable
private fun Critics(title: Title) {
    val parts = listOfNotNull(
        title.tomato.takeIf { it > 0 }?.let { "Tomatometer ${it}%" },
        title.metacritic.takeIf { it > 0 }?.let { "Metacritic $it" },
    )
    if (parts.isEmpty()) return
    Spacer(Modifier.height(Space.s1))
    Text(
        parts.joinToString("  \u00b7  "),
        style = Cue.type.micro,
        color = Cue.colors.dim,
    )
}

@Composable
private fun ScoreRow(title: Title) {
    Spacer(Modifier.height(Space.s2))
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
        Icon(
            Icons.Rounded.Star,
            contentDescription = null,
            tint = Cue.colors.fg,
            modifier = Modifier.size(20.dp).padding(bottom = 3.dp),
        )
        Text(
            // One decimal, always: 8 and 8.0 beside each other in a column of numbers is a
            // ragged edge, and [Cue.type.h2] is already tabular.
            String.format(Locale.US, "%.1f", title.score / 10f),
            style = Cue.type.h2,
            color = Cue.colors.fg,
        )
        if (title.scoreVotes > 0) {
            Text(
                "from " + NumberFormat.getIntegerInstance().format(title.scoreVotes),
                style = Cue.type.micro,
                color = Cue.colors.dim,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
    }
}

/** Who it is by, named the way its kind names it. */
@Composable
private fun MadeBy(title: Title, onPerson: (String) -> Unit) {
    if (title.madeBy.isBlank()) return
    Spacer(Modifier.height(Space.s1))
    Row(
        Modifier
            .defaultMinSize(minHeight = Size.touch)
            .clip(RoundedCornerShape(Radius.sm))
            .clickable(
                onClickLabel = "Everything by ${title.madeBy}",
                role = Role.Button,
            ) { onPerson(title.madeBy) }
            .padding(horizontal = Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            (if (title.isFilm) "Directed by " else "By ") + title.madeBy,
            style = Cue.type.body,
            color = Cue.colors.fg,
        )
    }
}

/**
 * The billed cast, as faces.
 *
 * A row rather than a list because this is scanned, not read: you are looking for the one
 * name you recognise. Lazy because the pictures are fetched, and the four past the edge of
 * the screen should not be fetched until they are on it.
 */
@Composable
private fun Faces(cast: List<Credit>, onPerson: (String) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        contentPadding = PaddingValues(vertical = Space.s1),
    ) {
        items(cast, key = { it.name }) { person ->
            Column(
                Modifier
                    .width(FACE)
                    .clip(RoundedCornerShape(Radius.sm))
                    .clickable(
                        onClickLabel = "Everything with ${person.name}",
                        role = Role.Button,
                    ) { onPerson(person.name) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Portrait(person)
                Spacer(Modifier.height(Space.s1))
                Text(
                    person.name,
                    style = Cue.type.micro,
                    color = Cue.colors.fg,
                    textAlign = TextAlign.Center,
                    // Always two lines, even for a short name. One name wrapping and the
                    // next not is what puts the parts underneath at two different heights,
                    // and a row of faces that does not line up reads as broken before it
                    // reads as anything else.
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (person.role.isNotBlank()) {
                    Text(
                        person.role,
                        style = Cue.type.micro,
                        color = Cue.colors.dim,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * One person's picture, or their initials where there is none.
 *
 * Initials rather than a silhouette icon: plenty of credits carry no photograph, and a row
 * of identical grey outlines says only that the app failed. A letter says who it is.
 */
@Composable
private fun Portrait(person: Credit) {
    val context = LocalContext.current
    val show = LocalShowPosters.current
    var face by remember(person.face, show) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(person.face, show) {
        if (show && person.face.isNotBlank()) {
            face = Posters.load(context, person.face)?.asImageBitmap()
            // Six faces and a poster are asked for at once when this screen opens, and on a
            // slow connection one of them loses. Initials where a photograph exists is a
            // small wrong answer that used to last until the app was restarted.
            if (face == null) {
                delay(Posters.FORGET_FAILURE_MS + 500)
                face = Posters.load(context, person.face)?.asImageBitmap()
            }
        }
    }
    Box(
        Modifier
            .size(FACE)
            .clip(CircleShape)
            .background(Cue.colors.bg2),
        contentAlignment = Alignment.Center,
    ) {
        val shown = face
        if (shown != null) {
            Image(
                bitmap = shown,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Text(
                person.name.split(' ').take(2).mapNotNull { it.firstOrNull() }
                    .joinToString("").uppercase(),
                style = Cue.type.h3,
                color = Cue.colors.dim,
            )
        }
    }
}

/** Big enough to recognise a face, small enough that four fit across a phone. */
private val FACE = 72.dp

@Composable
private fun Counted(number: Int, label: String) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
        Text("$number", style = Cue.type.display, color = Cue.colors.fg)
        Text(label, style = Cue.type.h3, color = Cue.colors.fg, modifier = Modifier.padding(bottom = 2.dp))
    }
}

@Composable
private fun OverArt(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .defaultMinSize(minHeight = Size.touch)
            .clip(CircleShape)
            // Solid rather than translucent: this sits on artwork whose colours are unknown
            // until a title is opened, and a scrim that works over one would fail over another.
            .background(Color(0xCC000000))
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.fine),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text(label, style = Cue.type.h3, color = Color.White)
    }
}

/**
 * A series by its seasons, which is how anybody who watches one talks about it.
 *
 * Only where the service named more than one: a single season is a flat run of episodes and
 * putting a header and a fold over it would be ceremony around nothing.
 *
 * The episodes are numbered within their season, the way the owner reads them, and turned back
 * into the one running count the library keeps. The season you are in the middle of opens; the
 * rest stay folded, so a fifteen-season show is a screen of headings rather than a wall of two
 * hundred squares.
 */
@Composable
private fun Seasons(title: Title, onSeen: (Int) -> Unit, onSeenTo: (Int) -> Unit) {
    var open by remember(title.id) { mutableStateOf(title.currentSeason) }
    Column {
        title.seasons.forEachIndexed { index, season ->
            val before = title.before(index)
            val watched = title.seenIn(index)
            val aired = title.airedIn(index)
            val shown = index == open

            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(Size.hairline)
                        .background(Cue.colors.hairline),
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Size.touch)
                    .clickable(
                        onClickLabel = if (shown) "Collapse season ${season.number}"
                        else "Expand season ${season.number}",
                        role = Role.Button,
                    ) { open = if (shown) -1 else index }
                    .semantics {
                        contentDescription = "Season ${season.number}, " +
                            "$watched of ${season.episodes} watched"
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    season.name.ifBlank { "Season ${season.number}" },
                    style = Cue.type.h3,
                    color = Cue.colors.fg,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "$watched/${season.episodes}",
                    style = Cue.type.micro,
                    color = if (watched == season.episodes) Cue.colors.accent else Cue.colors.dim,
                )
                Spacer(Modifier.width(Space.s1))
                Icon(
                    if (shown) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Cue.colors.dim,
                    modifier = Modifier.size(Size.mike),
                )
            }

            if (shown) {
                SeasonGrid(season, watched, aired) { n -> onSeen(before + n) }
                Spacer(Modifier.height(Space.s2))
                // Marking a season watched means the ones before it are too, because the count
                // this reads into runs the length of the series. Said plainly on the button for
                // a later season rather than quietly done.
                val all = watched == season.episodes
                val label = when {
                    all -> "Unmark this season"
                    aired < season.episodes -> "Mark the ${aired - watched} out so far"
                    index > 0 -> "Mark everything up to here watched"
                    else -> "Mark the season watched"
                }
                BigButton(
                    label,
                    tone = ButtonTone.Ghost,
                    enabled = all || aired > watched,
                ) { onSeenTo(if (all) before else before + aired) }
                Spacer(Modifier.height(Space.s2))
            }
        }
    }
}

/** One season's episodes, numbered as that season numbers them. */
@Composable
private fun SeasonGrid(season: Season, watched: Int, aired: Int, onSeen: (Int) -> Unit) {
    Spacer(Modifier.height(Space.s1))
    Column(verticalArrangement = Arrangement.spacedBy(Space.s1)) {
        (1..season.episodes).chunked(5).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s1),
            ) {
                row.forEach { n ->
                    EpisodeSquare(
                        number = n,
                        watched = n <= watched,
                        next = n == watched + 1,
                        aired = n <= aired,
                        modifier = Modifier.weight(1f),
                        onSeen = onSeen,
                    )
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Five to a row. An episode that has not aired cannot have been watched, so it is locked
 * rather than merely dimmed: a tap that silently does nothing is worse than one that is
 * visibly unavailable.
 */
@Composable
private fun EpisodeGrid(title: Title, onSeen: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s1)) {
        (1..title.episodes).chunked(5).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.s1),
            ) {
                row.forEach { n ->
                    EpisodeSquare(
                        number = n,
                        watched = n <= title.seen,
                        next = n == title.seen + 1,
                        aired = n <= title.aired,
                        modifier = Modifier.weight(1f),
                        onSeen = onSeen,
                    )
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One episode. The only square in the app, so a season grid and a flat one cannot drift apart. */
@Composable
private fun EpisodeSquare(
    number: Int,
    watched: Boolean,
    next: Boolean,
    aired: Boolean,
    modifier: Modifier = Modifier,
    onSeen: (Int) -> Unit,
) {
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(Radius.md))
            .background(if (watched) Cue.colors.accent else Cue.colors.bg2)
            .then(
                if (next && aired) Modifier.border(
                    2.dp, Cue.colors.accent, RoundedCornerShape(Radius.md),
                ) else Modifier,
            )
            .then(
                if (aired) Modifier.clickable(
                    onClickLabel = if (watched) "Unmark episode $number"
                    else "Mark episode $number watched",
                    role = Role.Button,
                ) { onSeen(number) } else Modifier,
            )
            .semantics {
                contentDescription = when {
                    !aired -> "Episode $number, not out yet"
                    watched -> "Episode $number, watched"
                    else -> "Episode $number"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (aired) {
            Text(
                "$number",
                style = Cue.type.h3,
                color = if (watched) Cue.colors.onAccent else Cue.colors.dim,
                textAlign = TextAlign.Center,
            )
        } else {
            Icon(
                Icons.Rounded.Lock, contentDescription = null,
                tint = Cue.colors.dim, modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Opens a trailer, preferring the YouTube app and falling back to the browser.
 *
 * The app intent is tried first because it resumes where a half-watched trailer left off and
 * plays full screen; the https address is the same video and works on a phone without
 * YouTube installed. A device with neither -- no YouTube, no browser -- would throw, so the
 * whole thing is guarded: a tap that does nothing is bad, a tap that closes the app is worse.
 */
private fun watch(context: Context, key: String) {
    val app = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$key"))
    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$key"))
    runCatching { context.startActivity(app) }
        .recoverCatching { context.startActivity(web) }
}
