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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Road
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.data.adult
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.ButtonPair
import com.jinatra.cuelist.ui.components.ButtonTone
import com.jinatra.cuelist.ui.components.Chip
import com.jinatra.cuelist.ui.components.Cover
import com.jinatra.cuelist.ui.components.EmptyNote
import com.jinatra.cuelist.ui.components.Field
import com.jinatra.cuelist.ui.components.Picker
import com.jinatra.cuelist.ui.components.Screen
import com.jinatra.cuelist.ui.components.SectionLabel
import com.jinatra.cuelist.ui.components.Skeleton
import com.jinatra.cuelist.ui.components.TopAction
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* ------------------------------------------------------------------ my list */

@Composable
fun ListScreen(
    library: Library,
    today: LocalDate,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
) {
    var filter by remember { mutableStateOf<Status?>(null) }
    var list by remember { mutableStateOf<String?>(null) }
    var genre by remember { mutableStateOf<String?>(null) }
    var order by remember { mutableStateOf(Library.Order.Shelf) }
    var stage by remember { mutableStateOf<Road.Release?>(null) }
    // Null is every title, true is only the adult ones, false is everything but. Two readings
    // of "an 18+ filter" — find them, or keep them off the screen — and both are one tap.
    var mature by remember { mutableStateOf<Boolean?>(null) }

    val lists = remember(library) { library.lists() }
    // A list of your own exists only while a title names it, so the last title coming off one
    // takes the list with it. Holding on to the name here would leave a chip selected that
    // nothing can match.
    val chosen = remember(lists, list) {
        list?.takeIf { name -> lists.any { it.first.equals(name, ignoreCase = true) } }
    }
    // Only genres something on the list actually has, so the row can never offer a word
    // that returns nothing.
    val genres = remember(library) { library.genresPresent() }
    val byGenre = remember(genres, genre) {
        genre?.takeIf { g -> genres.any { it.first == g } }
    }

    // Genre narrows whatever else is chosen rather than replacing it: "Watching" and
    // "Horror" together is the question somebody actually has.
    val shown = remember(library, filter, chosen, byGenre, stage, mature, today) {
        val base = library.sorted(
            if (chosen != null) library.inList(chosen) else library.filtered(filter),
            order,
        )
        val byName = if (byGenre == null) base else base.filter { byGenre in it.genres }
        val byStage =
            if (stage == null) byName else byName.filter { Road.release(it, today) == stage }
        if (mature == null) byStage else byStage.filter { it.adult == mature }
    }

    Screen(
        heading = "My list",
        // Was "nothing shared with anyone", left over from an app that had sharing. CueList
        // never had any, so the sentence described a feature nobody could go looking for.
        sub = pluralTitles(library.titles.size),
        onBack = onBack,
        action = { TopAction("Add", onAdd) },
    ) {
        Spacer(Modifier.height(Space.s2))

        // Which set of titles, and which genre, as two things that open.
        //
        // A status and one of your own lists answer the same question — which titles am I
        // looking at — and choosing one has always cleared the other, so they are one
        // control rather than two rows that contradict each other.
        val sets = remember(library, lists) {
            listOf("All ${library.titles.size}") +
                Status.entries.map { "${it.label} ${library.countOf(it)}" } +
                lists.map { (name, count) -> "$name $count" }
        }
        val setNow = when {
            chosen != null ->
                lists.indexOfFirst { it.first.equals(chosen, ignoreCase = true) }
                    .let { if (it < 0) 0 else 1 + Status.entries.size + it }
            filter != null -> 1 + Status.entries.indexOf(filter!!)
            else -> 0
        }
        val genreNames = remember(genres) {
            listOf("Any genre") + genres.map { (name, count) -> "$name $count" }
        }
        val genreNow = genres.indexOfFirst { it.first == byGenre }.let { if (it < 0) 0 else it + 1 }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.s1),
        ) {
            Picker(
                label = "Titles",
                value = sets[setNow.coerceIn(sets.indices)],
                options = sets,
                modifier = Modifier.weight(1f),
            ) { i ->
                when {
                    i == 0 -> { filter = null; list = null }
                    i <= Status.entries.size -> { filter = Status.entries[i - 1]; list = null }
                    else -> { list = lists[i - 1 - Status.entries.size].first; filter = null }
                }
            }
            Picker(
                label = "Sort",
                value = order.label,
                options = Library.Order.entries.map { it.label },
                modifier = Modifier.weight(1f),
            ) { i -> order = Library.Order.entries[i] }
        }

        Spacer(Modifier.height(Space.s1))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.s1),
        ) {
            if (genres.isNotEmpty()) {
                Picker(
                    label = "Genre",
                    value = genreNames[genreNow.coerceIn(genreNames.indices)],
                    options = genreNames,
                    modifier = Modifier.weight(1f),
                ) { i -> genre = if (i == 0) null else genres[i - 1].first }
            }
        }

        // Release stays open: four words, and every one of them fits on the row, so there is
        // nothing to hide behind a tap. An equal share of the width each, because they are
        // four answers to one question and none of them is the larger answer.
        Spacer(Modifier.height(Space.s1))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.fine),
        ) {
            Chip("All", stage == null, Modifier.weight(1f), tight = true) { stage = null }
            Road.Release.entries.forEach { r ->
                Chip(r.label, stage == r, Modifier.weight(1f), tight = true) {
                    stage = if (stage == r) null else r
                }
            }
        }

        // Only where a certificate is actually known, which is where the question can be
        // answered. On a list the catalogues have said nothing about, a row offering to hide
        // adult titles would be claiming there are none.
        if (library.titles.any { it.certificate.isNotBlank() }) {
            Spacer(Modifier.height(Space.s1))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.fine),
            ) {
                Chip("Any age", mature == null, Modifier.weight(1f), tight = true) {
                    mature = null
                }
                Chip("18+", mature == true, Modifier.weight(1f), tight = true) {
                    mature = if (mature == true) null else true
                }
                Chip("Not 18+", mature == false, Modifier.weight(1f), tight = true) {
                    mature = if (mature == false) null else false
                }
            }
        }
        Spacer(Modifier.height(Space.s2))

        if (shown.isEmpty()) {
            EmptyNote(
                when {
                    mature == true -> "Nothing here is 18+."
                    mature == false -> "Everything here is 18+."
                    stage != null -> "Nothing here is ${stage!!.label.lowercase()}."
                    byGenre != null -> "Nothing here is $byGenre."
                    chosen != null -> "Nothing is on $chosen yet."
                    filter != null -> "Nothing marked ${filter!!.label.lowercase()} yet."
                    else -> "Your list is empty. Add a title and it takes its place on the road."
                }
            )
        } else {
            shown.chunked(3).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = Space.s2),
                    horizontalArrangement = Arrangement.spacedBy(Space.s1),
                ) {
                    row.forEach { t ->
                        PosterCell(
                            t,
                            // Only under All. With a stage chosen every poster carries the same
                            // word, and a label that never varies is decoration, not information.
                            badge = if (stage == null) Road.badge(t, today) else null,
                            modifier = Modifier.weight(1f),
                        ) { onOpen(t.id) }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * How far down the tile the badge's scrim reaches. Enough to cover a poster's own title,
 * which is the thing it keeps colliding with, and not so far that it dims the picture.
 */
private const val SCRIM = 0.3f

@Composable
private fun PosterCell(
    title: Title,
    badge: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier.clickable(onClickLabel = title.name, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(Radius.lg))
        ) {
            Cover(title.art, title.name, title.poster, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            if (badge != null) {
                // A scrim, not a plate behind the word.
                //
                // Posters print their own title, usually across the top, which is exactly
                // where this badge goes. A pill landing on one left the rest of the word
                // sticking out beside it — "Severance" behind "Released" read as
                // "Released nce" — and a band with a hard edge only moved the problem, cutting
                // the poster's title in half instead. Black fading to nothing has no edge to
                // cut with: it takes whatever is printed up there down with it and leaves one
                // place on the tile where white is always safe to read.
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .fillMaxHeight(SCRIM)
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0xF2000000),
                                0.45f to Color(0xB3000000),
                                1f to Color(0x00000000),
                            ),
                        ),
                )
                Text(
                    badge,
                    // Below micro on purpose: this is a caption on a 90dp poster, not a tier of
                    // the screen's hierarchy, and at micro's own size it covered the artwork.
                    // The leading is trimmed to the glyphs so it sits tight to the top.
                    style = Cue.type.micro.copy(fontSize = 11.sp, lineHeight = 11.sp),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(horizontal = Space.s1, vertical = Space.fine),
                )
            }
        }
        Spacer(Modifier.height(Space.fine))
        Text(title.name, style = Cue.type.micro, color = Cue.colors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            // Where you watch it, beside how far in you are. It sits on the caption line
            // rather than on the poster: the top corner already carries the release badge,
            // and two overlays on a 90dp tile is one more than the tile can hold. Only where
            // it is actually set, which on a pasted list is almost nowhere.
            listOf(
                if (title.isFilm) title.kind.label else "${title.seen}/${title.episodes}",
                title.where,
            ).filter { it.isNotBlank() }.joinToString(" \u00b7 "),
            style = Cue.type.micro, color = Cue.colors.dim,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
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
    /**
     * What was last typed here, held by the caller rather than by this screen.
     *
     * Opening a title and coming back used to land on an empty box with the results gone,
     * because the state died with the composition. The caller outlives the trip, so the
     * search is still there when you get back -- and seeding it is also how tapping a name
     * in a cast list arrives here already looking for that person.
     */
    startWith: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    /** A result you do not have, opened to be read before you decide. */
    onPeek: (Lookup.Found) -> Unit,
    onAdd: (Title) -> Unit,
    onByHand: () -> Unit,
    onImport: () -> Unit,
) {
    var query by remember { mutableStateOf(startWith) }

    // Reported when you leave, not on every keystroke. Writing it back on each letter meant
    // rewriting the navigation entry under the field six times a word, and the field lost
    // what was being typed into it: "Dunkirk" arrived as "D".
    fun open(id: String) {
        onQuery(query)
        onOpen(id)
    }

    fun peek(found: Lookup.Found) {
        onQuery(query)
        onPeek(found)
    }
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
        // A search that threw is not a search still running. runCatching swallows the
        // cancellation that every keystroke throws at the previous search, so without the
        // rethrow a cancelled attempt sets the state a live one is relying on, and the screen
        // sits on "Looking it up" with spinning rows for ever. Anything else that went wrong
        // is reported as every service having failed, which the rows below already know how
        // to say -- "could not reach", with the offer to add it by hand.
        val got = try {
            Lookup.search(q)
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            Lookup.Results(emptyList(), emptyList(), Lookup.Source.entries.toList(), emptyList())
        }
        online = got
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

    // The field is the heading. It used to be a back button, then "Add a title" at 28sp
    // repeating the button you had just pressed, and only then the box -- about 470px of
    // screen before the first result on a screen whose whole job is the results. The field
    // keeps its name for a screen reader, the screen keeps its own through paneTitle, and
    // what the services are asked is one quiet line at the foot where fine print belongs.
    Screen(
        heading = "Add a title",
        onBack = onBack,
        beside = {
            Box(Modifier.weight(1f)) {
                Field(
                    label = "Film, series or anime",
                    value = query,
                    onValue = { query = it },
                    labelVisible = false,
                    hint = "Film, series, anime, cartoon",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search,
                )
            }
        },
    ) {
        // The one thing the field cannot say in its own hint, kept under it rather than
        // inside it so the box does not change height as you type the second letter.
        if (tooShort) {
            Spacer(Modifier.height(Space.s1))
            Text(
                "Type at least two letters to search.",
                style = Cue.type.micro,
                color = Cue.colors.dim,
            )
        }

        // Only ever while somebody is typing, and only to say "you already have this".
        //
        // It used to greet a blank search with whatever on the list had news, under "Dated or
        // waiting for you". Every row was already yours and the pill beside it was its
        // status -- but on a screen headed "Add a title", six titles with a pill that looks
        // like a button read as six things being offered, and the answer to "why is it
        // recommending what I already added" is that it was not, which is no defence. The
        // road and My list are where news belongs. Here the floor goes to the services.
        if (tooShort || (query.isNotBlank() && mine.isNotEmpty())) {
            SectionLabel(
                when {
                    tooShort -> "Keep typing"
                    mine.size == 1 -> "1 on your list"
                    else -> "${mine.size} on your list"
                }
            )
            mine.take(6).forEach { t -> ResultRow(t) { open(t.id) } }
        }

        if (!tooShort && query.isNotBlank()) {
            val answer = online
            // Which of these you already have, decided by the id the catalogue knows a title
            // by -- not by its name.
            //
            // Name alone said yes to every result sharing it: one "Art of Love" added by hand
            // marked the 1928, the 1983, the 2020 and the 2021 film as already yours, none of
            // which you had. A title that came from a catalogue carries its id and matches
            // exactly one result. A title typed in by hand has no id, so it falls back to the
            // name -- but it is removed from the pool once it has claimed a result, so it can
            // only ever account for the one it really is.
            val claimed = remember(library, answer) {
                whichAreMine(library.titles, answer?.found.orEmpty())
            }
            // Whose work this is, where the search was for a name. Without it a screen full
            // of films nobody typed the name of looks like the search went wrong.
            val who = answer?.found?.firstOrNull()?.person.orEmpty()
            SectionLabel(
                when {
                    searching || answer == null -> "Looking it up"
                    answer.found.isEmpty() -> "Nothing found"
                    who.isNotBlank() -> "With $who"
                    answer.found.size == 1 -> "1 found"
                    else -> "${answer.found.size} found"
                }
            )

            when {
                // Rows in the shape of the answer, rather than one word where the answer
                // goes. The list does not jump when the results land, and nothing on screen
                // claims to be a result while there are none.
                searching || answer == null -> repeat(3) { WaitingRow() }

                answer.busy.isNotEmpty() && answer.found.isEmpty() -> EmptyNote(
                    "Too many searches. Wait a moment, or add it by hand.",
                    tight = true,
                )

                answer.failed.isNotEmpty() && answer.found.isEmpty() -> EmptyNote(
                    "Could not reach " +
                        answer.failed.joinToString(" or ") { it.label } +
                        ". Add it by hand.",
                    tight = true,
                )

                answer.found.isEmpty() -> EmptyNote(
                    if (answer.tmdbMissing) {
                        "No anime by that name. Add it by hand."
                    } else {
                        "Nothing by that name. Add it by hand."
                    },
                    tight = true,
                )

                else -> {
                    answer.found.take(8).forEach { f ->
                        val had = claimed[f.sourceId]
                        FoundRow(
                            found = f,
                            already = had != null,
                            busy = adding == f.sourceId,
                            onOpen = { if (had != null) open(had.id) else peek(f) },
                            onAdd = { if (had == null) take(f) },
                        )
                    }
                    if (answer.tmdbMissing) {
                        Spacer(Modifier.height(Space.s1))
                        EmptyNote("Anime only in this build.", tight = true)
                    }
                }
            }
        }

        Spacer(Modifier.height(Space.s3))
        ButtonPair {
            BigButton(
                "Add by hand",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                tone = ButtonTone.Primary,
                icon = Icons.Rounded.Add,
                onClick = onByHand,
            )
            BigButton(
                "Paste a list",
                modifier = Modifier.weight(1f).fillMaxHeight(),
                tone = ButtonTone.Ghost,
                onClick = onImport,
            )
        }

        Spacer(Modifier.height(Space.s3))
        // Which service answers, and what that means for the words you type, is on the
        // About screen. Here it is one line or it is noise over the result you came for.
        Text(
            "Only what you type is sent.",
            style = Cue.type.micro,
            color = Cue.colors.dim,
        )
    }
}

/** A result that has not arrived: the row's own shape, in the colours of something loading. */
@Composable
private fun WaitingRow() {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Size.bar)
            .padding(vertical = Space.s1),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Skeleton(
            Modifier
                .size(Size.rowArt, 72.dp)
                .clip(RoundedCornerShape(Radius.sm)),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s1)) {
            Skeleton(
                Modifier
                    .fillMaxWidth(0.62f)
                    .height(Space.s2)
                    .clip(RoundedCornerShape(Radius.xs)),
            )
            Skeleton(
                Modifier
                    .fillMaxWidth(0.38f)
                    .height(Space.fine * 3)
                    .clip(RoundedCornerShape(Radius.xs)),
            )
        }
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
        ) { Cover(title.art, title.name, title.poster, Modifier.size(Size.rowArt, 72.dp), width = Size.rowArt) }
        Column(Modifier.weight(1f)) {
            Text(title.name, style = Cue.type.h3, color = Cue.colors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(
                    title.kind.label,
                    // Same line as a result from a catalogue wears, so a title you already
                    // keep and one you are deciding on read the same way.
                    title.genres.take(2).joinToString(", "),
                    title.note,
                ).filter { it.isNotBlank() }.joinToString(" \u00b7 "),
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

/**
 * A score over the foot of a poster.
 *
 * Over the picture rather than beside it: a row has one line for the name and one for what
 * it is, and a third would turn a list you scan into a list you read. The band is opaque
 * ink rather than a tint, because it sits on whatever colours the poster happens to have and
 * white on a pale sky is not a number anybody can read.
 */
@Composable
private fun Score(score: Int, tomato: Int, modifier: Modifier = Modifier) {
    val band = Cue.type.micro.copy(fontSize = 10.sp, lineHeight = 12.sp)
    Row(
        modifier
            .fillMaxWidth()
            .background(SCORE_BAND)
            .padding(horizontal = Space.fine, vertical = 2.dp),
        // Apart rather than centred, so each number keeps its own side of the poster and the
        // eye running down a column of results finds both in the same place every time.
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The critics on the left. Nothing labels it but the per-cent sign, which is enough:
        // a percentage and a mark out of ten are not mistakable for one another, and there is
        // no room on a poster this size for a word. Absent where nobody scored it, which
        // leaves the side empty rather than printing a nought that reads as a verdict.
        if (tomato > 0) {
            Text("$tomato%", style = band, color = Color.White, maxLines = 1)
        } else {
            Spacer(Modifier.width(0.dp))
        }
        if (score > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(10.dp),
                )
                Spacer(Modifier.width(1.dp))
                Text(
                    String.format(Locale.US, "%.1f", score / 10f),
                    style = band, color = Color.White, maxLines = 1,
                )
            }
        }
    }
}

/** Dark enough that white clears 4.5:1 on it whatever the poster underneath is doing. */
private val SCORE_BAND = Color(0xC4000000)

/**
 * Wider than the 48dp thumbnail a row like this would usually carry.
 *
 * Two numbers have to sit side by side on the bottom of it and still be read at arm's length.
 * At 48dp they collide; at 60 they each have their own end of the band with air between them,
 * and the poster itself is easier to recognise, which is most of what a search row is for.
 */
private val ROW_ART = 60.dp

/**
 * Which results you already have, keyed by the catalogue's id for each.
 *
 * Decided by that id, not by the name. Name alone said yes to every result sharing one: a
 * single "Art of Love" added by hand marked the 1928, the 1983, the 2020 and the 2021 film
 * as already yours, none of which you had. A title that came from a catalogue carries its id
 * and matches exactly one result.
 *
 * A title typed in by hand has no id, so it falls back to the name -- but it leaves the pool
 * once it has claimed a result, so it can only ever account for the one it really is.
 */
internal fun whichAreMine(
    mine: List<Title>,
    found: List<Lookup.Found>,
): Map<String, Title> {
    val byId = mine.filter { it.sourceId.isNotBlank() }.associateBy { it.sourceId }
    val spare = mine.filter { it.sourceId.isBlank() }.toMutableList()
    return buildMap {
        found.forEach { f ->
            val hit = byId[f.sourceId]
                ?: spare.firstOrNull { it.name.equals(f.name, true) }?.also { spare.remove(it) }
            if (hit != null) put(f.sourceId, hit)
        }
    }
}

@Composable
private fun FoundRow(
    found: Lookup.Found,
    already: Boolean,
    busy: Boolean,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
) {
    val art = remember(found.name) { Catalog.artFor(found.name) }

    // What the critics made of this one, asked as the row appears.
    //
    // Affordable only because the server keeps the answers: the first person to search for a
    // title pays one request and everybody after them pays none, so a screenful of results is
    // a handful of table reads rather than eight against a budget of a thousand a day. Held
    // against the id, so scrolling back up a list of results asks nothing again.
    //
    // Nothing is shown while it is in flight and nothing is shown if it fails. A score that
    // slides in a moment later is a row that changes shape under a thumb already moving
    // towards it, so it arrives in the band that is already there rather than resizing it.
    var tomato by remember(found.sourceId) { mutableIntStateOf(0) }
    LaunchedEffect(found.sourceId) {
        tomato = Lookup.critics(found.sourceId)?.tomato ?: 0
    }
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
                onClickLabel = "Open ${found.name}",
                role = Role.Button,
                onClick = onOpen,
            )
            .padding(vertical = Space.s1),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(ROW_ART)
                .height(ROW_ART * 3 / 2)
                .clip(RoundedCornerShape(Radius.md))
        ) {
            Cover(
                art, found.name, found.poster.orEmpty(),
                Modifier.size(ROW_ART, ROW_ART * 3 / 2), width = ROW_ART,
            )
            // The scores where the eye already is. Scanning a column of results for something
            // worth an evening, the numbers are the whole question, and putting them anywhere
            // but on the picture means reading a line of text to find them.
            //
            // The star score arrives inside the search answer and costs nothing. The critics'
            // one is fetched, which is why the poster is wider here than a 48dp thumbnail:
            // two numbers and a star do not fit legibly in 48dp, and two numbers with no room
            // to tell them apart would be worse than one.
            if (found.score > 0 || tomato > 0) {
                Score(found.score, tomato, Modifier.align(Alignment.BottomCenter))
            }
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
                // Its own target, so adding is adding and nothing else. It used to take the
                // whole row and then throw you back to the road, which cost you the results
                // you were halfway through reading.
                .clickable(
                    enabled = !busy && !already,
                    onClickLabel = "Add ${found.name}",
                    role = Role.Button,
                    onClick = onAdd,
                )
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
        sub = "Nothing is looked up.",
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


/** "9 titles", and the two edges a bare count gets wrong. */
private fun pluralTitles(n: Int): String = when (n) {
    0 -> "Nothing in your list yet"
    1 -> "1 title"
    else -> "$n titles"
}
