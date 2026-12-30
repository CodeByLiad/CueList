package com.jinatra.cuelist.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.ButtonTone
import com.jinatra.cuelist.ui.components.Chip
import com.jinatra.cuelist.ui.components.EmptyNote
import com.jinatra.cuelist.ui.components.Field
import com.jinatra.cuelist.ui.components.Screen
import com.jinatra.cuelist.ui.components.SectionLabel
import com.jinatra.cuelist.ui.components.Cover
import com.jinatra.cuelist.ui.components.TopAction
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* ------------------------------------------------------------------ my list */

@Composable
fun ListScreen(
    library: Library,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
) {
    var filter by remember { mutableStateOf<Status?>(null) }
    val shown = remember(library, filter) { library.filtered(filter) }

    Screen(
        heading = "My list",
        // Was "nothing shared with anyone", left over from an app that had sharing. CueList
        // never had any, so the sentence described a feature nobody could go looking for.
        sub = pluralTitles(library.titles.size),
        onBack = onBack,
        action = { TopAction("Add", onAdd) },
    ) {
        Spacer(Modifier.height(Space.s2))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Space.s1),
        ) {
            Chip("All ${library.titles.size}", filter == null) { filter = null }
            Status.entries.forEach { s ->
                Chip("${s.label} ${library.countOf(s)}", filter == s) { filter = s }
            }
        }
        Spacer(Modifier.height(Space.s2))

        if (shown.isEmpty()) {
            EmptyNote(
                filter?.let { "Nothing marked ${it.label.lowercase()} yet." }
                    ?: "Your list is empty. Add a title and it takes its place on the road."
            )
        } else {
            shown.chunked(3).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = Space.s2),
                    horizontalArrangement = Arrangement.spacedBy(Space.s1),
                ) {
                    row.forEach { t -> PosterCell(t, Modifier.weight(1f)) { onOpen(t.id) } }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PosterCell(title: Title, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(onClickLabel = title.name, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(Radius.lg))
        ) { Cover(title.art, title.name, title.poster, Modifier.fillMaxWidth().aspectRatio(2f / 3f)) }
        Spacer(Modifier.height(Space.fine))
        Text(title.name, style = Cue.type.micro, color = Cue.colors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (title.isFilm) title.kind.label else "${title.seen}/${title.episodes}",
            style = Cue.type.micro, color = Cue.colors.dim,
        )
    }
}

/* -------------------------------------------------------------- add a title */

/**
 * Finding something to add.
 *
 * Three places are searched and they are kept apart on purpose. What you already track comes
 * first, because the commonest reason to type a name you know is to go to it. Under that is
 * what the services know, which is the only part that leaves the phone. Under that is the way
 * in that never needs anybody: type it yourself.
 *
 * A search is held for a moment before it goes out, so typing eight letters asks once rather
 * than eight times.
 */
@Composable
fun AddScreen(
    library: Library,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAdd: (Title) -> Unit,
    onByHand: () -> Unit,
    onImport: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val tooShort = query.trim().length == 1
    val mine = remember(library, query, tooShort) {
        if (tooShort) emptyList() else library.search(query)
    }

    var online by remember { mutableStateOf<Lookup.Results?>(null) }
    var searching by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // Held for a third of a second, which is about the gap between words and well under the
    // gap between letters, so a name typed straight through goes out once.
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            online = null
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(350)
        online = runCatching { Lookup.search(q) }.getOrNull()
        searching = false
    }

    fun take(found: Lookup.Found) {
        if (adding != null) return
        adding = found.sourceId
        scope.launch {
            // The second call: the search knew the name, this knows how many episodes there
            // are and when the next one lands.
            val full = Lookup.detail(found)
            val made = full.toTitle(library.titles.map { it.id }.toSet())
            adding = null
            onAdd(made)
        }
    }

    // One heading, then the box. The screen is called "Add a title" and holds a single field,
    // so a sub-line and a label over it were three lines of chrome saying the same thing above
    // the only control. The field keeps its name for a screen reader; what the services are
    // asked, and what is sent, is one quiet line at the foot where fine print belongs.
    Screen(heading = "Add a title", onBack = onBack) {
        Spacer(Modifier.height(Space.s2))
        Field(
            label = "Film, series or anime",
            value = query,
            onValue = { query = it },
            labelVisible = false,
            hint = "Film, series, anime, cartoon",
            error = if (tooShort) "Type at least two letters to search." else null,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Search,
        )

        // A heading over nothing, twice, is most of what this screen would be while someone
        // types. The list you keep is shown when it has something to say; otherwise the
        // services below have the floor.
        if (query.isBlank() || tooShort || mine.isNotEmpty()) {
            SectionLabel(
                when {
                    tooShort -> "Keep typing"
                    query.isBlank() -> "Dated or waiting for you"
                    mine.size == 1 -> "1 on your list"
                    else -> "${mine.size} on your list"
                }
            )
            mine.take(6).forEach { t -> ResultRow(t) { onOpen(t.id) } }
        }

        if (!tooShort && query.isNotBlank()) {
            val answer = online
            SectionLabel(
                when {
                    searching || answer == null -> "Looking it up"
                    answer.found.isEmpty() -> "Nothing found"
                    answer.found.size == 1 -> "1 found"
                    else -> "${answer.found.size} found"
                }
            )

            when {
                searching || answer == null -> EmptyNote("Searching\u2026", tight = true)

                answer.failed.isNotEmpty() && answer.found.isEmpty() -> EmptyNote(
                    "Could not reach " +
                        answer.failed.joinToString(" or ") { it.label } +
                        ". Check the connection, or add it by hand below.",
                    tight = true,
                )

                answer.found.isEmpty() -> EmptyNote(
                    if (answer.tmdbMissing) {
                        "No anime by that name. Films and series need a TMDB key, " +
                            "which this build does not have \u2014 add it by hand below."
                    } else {
                        "Nothing by that name. Add it by hand below."
                    },
                    tight = true,
                )

                else -> {
                    answer.found.take(8).forEach { f ->
                        val had = library.titles.firstOrNull { it.name.equals(f.name, true) }
                        FoundRow(
                            found = f,
                            already = had != null,
                            busy = adding == f.sourceId,
                        ) { if (had != null) onOpen(had.id) else take(f) }
                    }
                    if (answer.tmdbMissing) {
                        Spacer(Modifier.height(Space.s1))
                        EmptyNote(
                            "Anime only. Films, series and cartoons need a TMDB key, " +
                                "which this build does not have.",
                            tight = true,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(Space.s3))
        BigButton("Add one by hand", tone = ButtonTone.Primary, icon = Icons.Rounded.Add, onClick = onByHand)
        BigButton("Paste a list you already keep", tone = ButtonTone.Ghost, onClick = onImport)

        Spacer(Modifier.height(Space.s3))
        Text(
            if (Lookup.tmdbConfigured) {
                "Searching asks AniList and TMDB. Only what you type is sent."
            } else {
                "Searching asks AniList. Only what you type is sent."
            },
            style = Cue.type.micro,
            color = Cue.colors.dim,
        )
    }
}

@Composable
private fun ResultRow(title: Title, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Size.bar)
            .clickable(onClickLabel = title.name, role = Role.Button, onClick = onClick)
            .padding(vertical = Space.s1),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(Size.rowArt)
                .height(72.dp)
                .clip(RoundedCornerShape(Radius.md))
        ) { Cover(title.art, title.name, title.poster, Modifier.size(Size.rowArt, 72.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title.name, style = Cue.type.h3, color = Cue.colors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(title.kind.label, title.note).filter { it.isNotBlank() }.joinToString(" \u00b7 "),
                style = Cue.type.micro, color = Cue.colors.dim, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .defaultMinSize(minHeight = Size.touch)
                .clip(CircleShape)
                .background(Cue.colors.bg2)
                .padding(horizontal = Space.s2, vertical = Space.s1),
            contentAlignment = Alignment.Center,
        ) {
            Text(title.status.label, style = Cue.type.micro, color = Cue.colors.dim)
        }
    }
}

/**
 * A result from a service, which is not yet a title.
 *
 * It wears the same painting it will have once it is added, so adding it changes nothing about
 * how it looks and the list does not reshuffle under the finger. The chip on the right is the
 * one thing the row is for: what tapping it will do.
 */
@Composable
private fun FoundRow(
    found: Lookup.Found,
    already: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
) {
    val art = remember(found.name) { Catalog.artFor(found.name) }
    val action = when {
        busy -> "Adding\u2026"
        already -> "On your list"
        else -> "Add"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Size.bar)
            .clickable(
                enabled = !busy,
                onClickLabel = if (already) "Open ${found.name}" else "Add ${found.name}",
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = Space.s1),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(Size.rowArt)
                .height(72.dp)
                .clip(RoundedCornerShape(Radius.md))
        ) {
            Cover(art, found.name, found.poster.orEmpty(), Modifier.size(Size.rowArt, 72.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(found.name, style = Cue.type.h3, color = Cue.colors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                found.line,
                style = Cue.type.micro, color = Cue.colors.dim, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .defaultMinSize(minHeight = Size.touch)
                .clip(CircleShape)
                .background(if (already) Cue.colors.bg2 else Cue.colors.accent)
                .padding(horizontal = Space.s2, vertical = Space.s1),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                action,
                style = Cue.type.micro,
                color = if (already) Cue.colors.dim else Cue.colors.onAccent,
            )
        }
    }
}

/* ---------------------------------------------------------------- by hand */

@Composable
fun ByHandScreen(
    library: Library,
    onBack: () -> Unit,
    onAdd: (Title) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(Kind.Series) }
    var episodes by remember { mutableStateOf("") }
    var where by remember { mutableStateOf("") }
    var tried by remember { mutableStateOf(false) }

    val nameError = if (tried && name.isBlank()) "A title needs a name." else null
    val episodeCount = episodes.trim().toIntOrNull()
    val episodesError = when {
        kind == Kind.Film || episodes.isBlank() -> null
        episodeCount == null -> "Use a whole number, or leave it empty."
        episodeCount < 1 -> "A season has at least one episode."
        else -> null
    }

    Screen(
        heading = "Add it by hand",
        sub = "Nothing is looked up. What you type is what CueList keeps.",
        onBack = onBack,
    ) {
        Spacer(Modifier.height(Space.s3))
        Field("Name", name, { name = it }, hint = "What is it called", error = nameError)

        SectionLabel("Kind")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Space.s1),
        ) {
            Kind.entries.forEach { k -> Chip(k.label, kind == k) { kind = k } }
        }

        if (kind != Kind.Film) {
            Spacer(Modifier.height(Space.s3))
            Field(
                "Episodes", episodes, { episodes = it },
                hint = "10",
                help = "Leave it empty if you do not know yet.",
                error = episodesError,
                keyboardType = KeyboardType.Number,
            )
        }

        Spacer(Modifier.height(Space.s3))
        Field(
            "Where you watch it", where, { where = it },
            hint = "Netflix",
            help = "Optional.",
        )

        Spacer(Modifier.height(Space.s3))
        BigButton("Add to my list") {
            tried = true
            if (name.isNotBlank() && episodesError == null) {
                val taken = library.titles.map { it.id }.toSet()
                val eps = if (kind == Kind.Film) 1 else (episodeCount ?: 1)
                onAdd(
                    Title(
                        id = Catalog.idFor(name, taken),
                        name = name.trim(),
                        kind = kind,
                        art = Catalog.artFor(name.trim()),
                        status = Status.Wishlist,
                        episodes = eps,
                        aired = 0,
                        seen = 0,
                        note = "Added by hand",
                        where = where.trim(),
                    )
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ import */

/**
 * Paste rather than connect.
 *
 * Trakt and Letterboxd exports need a file picker and a parser per service, and a button for
 * each that did nothing would be worse than none. One title per line works offline, works for
 * every service, and is something a person can actually do today.
 */
@Composable
fun ImportScreen(
    library: Library,
    onBack: () -> Unit,
    onAdd: (List<Title>) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val names = remember(text) {
        text.lines().map { it.substringBefore(',').trim() }.filter { it.isNotBlank() }
    }
    val existing = remember(library) { library.titles.map { it.name.lowercase() }.toSet() }
    val fresh = remember(names, existing) { names.filterNot { it.lowercase() in existing } }

    Screen(
        heading = "Paste a list you keep",
        sub = "One title per line. Read on this phone and never uploaded.",
        onBack = onBack,
    ) {
        Spacer(Modifier.height(Space.s3))
        Field(
            label = "Your list",
            value = text,
            onValue = { text = it },
            hint = "Severance\nFrieren\nDune: Part Two",
            help = "A CSV export works too: everything before the first comma is taken as the name.",
            singleLine = false,
            minHeight = 160.dp,
            imeAction = ImeAction.Default,
        )
        SectionLabel("What will be added")
        Text(
            when {
                names.isEmpty() -> "Nothing yet."
                fresh.isEmpty() -> "All ${names.size} are already on your list."
                fresh.size == names.size -> "${fresh.size} titles, all new."
                else -> "${fresh.size} new, ${names.size - fresh.size} already on your list."
            },
            style = Cue.type.body, color = Cue.colors.dim,
        )
        Spacer(Modifier.height(Space.s3))
        BigButton(
            if (fresh.size == 1) "Add 1 title" else "Add ${fresh.size} titles",
            enabled = fresh.isNotEmpty(),
        ) {
            val taken = library.titles.map { it.id }.toMutableSet()
            val made = fresh.map { n ->
                val id = Catalog.idFor(n, taken)
                taken += id
                Title(
                    id = id, name = n, kind = Kind.Series, art = Catalog.artFor(n),
                    status = Status.Wishlist, episodes = 1, aired = 0, seen = 0,
                    note = "Brought in from a list",
                )
            }
            onAdd(made)
        }
    }
}

/** "9 titles", and the two edges a bare count gets wrong. */
private fun pluralTitles(n: Int): String = when (n) {
    0 -> "Nothing in your list yet"
    1 -> "1 title"
    else -> "$n titles"
}
