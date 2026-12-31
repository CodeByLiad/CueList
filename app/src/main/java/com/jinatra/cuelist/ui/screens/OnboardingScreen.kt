package com.jinatra.cuelist.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.jinatra.cuelist.data.Artwork
import com.jinatra.cuelist.data.Catalog
import com.jinatra.cuelist.data.GenreArt
import com.jinatra.cuelist.data.Genres
import com.jinatra.cuelist.data.Kind
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Opening
import com.jinatra.cuelist.data.Posters
import com.jinatra.cuelist.ui.components.Cover
import com.jinatra.cuelist.ui.components.LocalShowPosters
import com.jinatra.cuelist.ui.components.TitleArt
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.OnTint
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import com.jinatra.cuelist.ui.theme.Wordmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How many of each the opening asks for. Asked for, never required. */
private const val WANTED = 4

/**
 * What a new install opens on: sign in, three screens of explanation, pick some genres, pick
 * some titles.
 *
 * The app used to fill a fresh library with nine invented titles so the road had something to
 * show. That taught the layout at the cost of handing somebody a list they never made, which
 * reads as a demo left in by mistake. This asks instead.
 *
 * **It is built out of the app's own parts, not out of prose.** The first draft was black
 * ground, a heading, a paragraph and a button, five times over, and it was dead on the screen
 * next to the road it was introducing. So each step floods with a colour the way the road
 * floods with the colour of whatever you are looking at, the step about the road draws a
 * working piece of road, and the step about films and anime shows four of them rather than
 * naming them. Somebody should recognise the app when they finally reach it.
 *
 * **Every step can be skipped, and skipping leaves the road empty.** That is the whole design:
 * a tracker that will not let you past until you have named four programmes is worse than an
 * empty one. The counters say what is wanted and never block the button.
 */
@Composable
fun OnboardingScreen(
    onSignIn: () -> Unit,
    /** True once a session exists, so the welcome can step aside when sign-in lands. */
    signedIn: Boolean,
    onAdd: (List<Lookup.Found>) -> Unit,
    onDone: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(signedIn) { if (signedIn && step == 0) step = 1 }

    // Real work, trending this week, asked for while the opening was still being drawn.
    //
    // Deliberately fetched rather than bundled. A poster is the studio's copyrighted artwork;
    // shipping a handful inside the APK would put somebody else's property in a public
    // repository and in every copy handed out. Asking TMDB for them at run time is how the
    // rest of the app already shows a poster, and it keeps the repository clean. Everything
    // below falls back to the painted artwork, so the first frame is never empty and the
    // screens still work with no connection at all.
    //
    // [Opening] started this at process start, so on an ordinary run it has already finished
    // and this awaits a value that is sitting there. The await still matters on a slow
    // connection, where the animation ran out before the answer came back.
    var showcase by remember { mutableStateOf<List<Lookup.Found>>(emptyList()) }
    // Whether the search is over, however it ended. A card has to tell "still coming" from
    // "never coming" to know whether waiting is the right thing to do.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        showcase = Opening.titles()
        settled = true
    }

    // One colour per step, moving the way the road's does. The road takes its colour from the
    // artwork of whatever is in focus, so taking these from artwork too means the opening and
    // the app are visibly the same thing rather than two designs bolted together.
    val target = Color(Catalog.artworks[GROUND[step.coerceIn(GROUND.indices)]].tint)
    val tint by animateColorAsState(target, tween(600), label = "onboarding tint")

    when (step) {
        // Signing in no longer moves the step on the way out: the sheet rises over this very
        // screen, so moving underneath it would mean closing the sheet onto somewhere else.
        // It moves when the sign-in lands instead, which is what [signedIn] is for.
        0 -> Welcome(tint, showcase, settled, onSignIn = onSignIn, onSkip = { step = 1 })
        1 -> Intro(tint, showcase, settled, onNext = { step = 2 }, onSkip = onDone)
        2 -> PickGenres(tint, onNext = { step = 3 }, onSkip = onDone)
        else -> PickTitles(tint, onAdd = onAdd, onDone = onDone)
    }
}

/**
 * Which artwork floods each step, and which fill the cards on it.
 *
 * By index, never by name: [Catalog.artFor] hashes, so two names can land on one artwork and
 * a card can end up painted in the ground's own colour, which makes it vanish. These are
 * chosen so no card ever shares its step's ground.
 */
private val GROUND = listOf(0, 1, 5, 2)
/**
 * The welcome screen's wall: how far each of the three columns is pushed up or down, in dp.
 *
 * Unequal on purpose, and not by a round number. Three columns starting level read as a grid,
 * which is a catalogue; staggered, they read as a wall of posters, which is what the screen is
 * trying to say. The whole wall then dissolves into the ground before the wordmark.
 */
private val WALL = listOf(-40, 16, -72)

/** Posters across the genre grid. */
private const val GENRE_COLUMNS = 3

/** Posters per column. Five covers the tallest phone even at the deepest offset. */
private const val WALL_DEEP = 5
private val ROAD_TILES = listOf(4, 3)
private val KIND_CARDS = listOf(4, 6, 3, 8)

// Kept across the steps so the title suggestions know what was picked. Not in the store:
// nothing here is worth surviving a reinstall, and a half-finished opening should not leave
// settings behind.
private val chosenGenres = mutableListOf<String>()

// --------------------------------------------------------------------- 0. sign in

@Composable
private fun Welcome(
    tint: Color,
    showcase: List<Lookup.Found>,
    settled: Boolean,
    onSignIn: () -> Unit,
    onSkip: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(tint),
    ) {
        PosterWall(tint, showcase, settled)

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = Space.s3)
                .padding(bottom = Space.s3),
        ) {
            // The wordmark, in the face the opening draws it in, so the first screen after the
            // opening is plainly the same app rather than a different one that loaded after.
            Text(
                "CUELIST",
                style = TextStyle(
                    fontFamily = Wordmark,
                    fontWeight = FontWeight.W900,
                    fontSize = 46.sp,
                    letterSpacing = 0.015.em,
                ),
                color = OnTint.ink,
            )
            Spacer(Modifier.height(Space.s2))
            // Two lines, not two paragraphs. Nobody reads a welcome screen; they look at it and
            // press something. What signing in is for belongs on the screen that offers it.
            Text(
                "Everything you watch.\nOne road.",
                style = Cue.type.body,
                color = OnTint.ink,
            )
            Spacer(Modifier.height(Space.s1))
            Text(
                "No account. Works offline.",
                style = Cue.type.micro,
                color = OnTint.label(tint),
            )
            Spacer(Modifier.height(Space.s4))
            TintButton("Sign in or sign up", tint, primary = true, onClick = onSignIn)
            Spacer(Modifier.height(Space.s1))
            TintButton("Skip for now", tint, primary = false, onClick = onSkip)
        }
    }
}

/**
 * Three staggered columns of real posters, filling the screen from the top and dissolving into
 * the ground before the words begin.
 *
 * The fade is the one gradient in this app, and it earns its place: it is a scrim over
 * pictures, which is the single case where a gradient is doing a job no flat colour can. It
 * reaches the ground colour at a little over half way, above where the wordmark starts, so
 * nothing is ever read against a poster.
 *
 * Both ends of it are the ground colour -- one at zero opacity -- rather than
 * [Color.Transparent], which is transparent *black* and would lay a dark band across the
 * middle of the wall on any tint that is not already dark.
 */
@Composable
private fun PosterWall(tint: Color, showcase: List<Lookup.Found>, settled: Boolean) {
    // Only titles that have a picture. A wall is read as one thing, and a painted tile sitting
    // among thirteen photographs reads as one that failed rather than as variety. Offline this
    // leaves nothing, and every tile is painted, which is a whole look of its own and fine.
    val walled = remember(showcase) { showcase.filter { !it.poster.isNullOrBlank() } }

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.s1),
            horizontalArrangement = Arrangement.spacedBy(Space.s1),
        ) {
            WALL.forEachIndexed { col, lift ->
                Column(
                    Modifier.weight(1f).offset(y = lift.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.s1),
                ) {
                    repeat(WALL_DEEP) { row ->
                        // Row-major, so the lowest indices are the posters nearest the top of
                        // the screen. That matters: the prefetch waits for the first handful,
                        // and they should be the handful somebody can actually see.
                        val i = row * WALL.size + col
                        ShowcaseCard(
                            art = Catalog.artworks[i % Catalog.artworks.size],
                            found = walled.getOrNull(i),
                            settled = settled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(Radius.sm)),
                        )
                    }
                }
            }
        }

        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.00f to tint.copy(alpha = 0f),
                    0.22f to tint.copy(alpha = 0f),
                    0.42f to tint.copy(alpha = 0.60f),
                    0.60f to tint,
                    1.00f to tint,
                ),
            ),
        )

        // A short scrim at the top. The wall runs under the status bar on purpose -- a poster
        // stopping at a straight line below the clock would look like a mistake -- but this
        // screen asks for white status icons, and the top row is as likely to be a pale poster
        // as a dark one. Eighty dp of it, fading to nothing, is enough to keep the clock legible
        // without reading as a band of its own.
        Box(
            Modifier
                .fillMaxWidth()
                .height(Space.s7)
                .align(Alignment.TopStart)
                .background(
                    Brush.verticalGradient(
                        0f to tint.copy(alpha = 0.55f),
                        1f to tint.copy(alpha = 0f),
                    ),
                ),
        )
    }
}

// --------------------------------------------------------------------- 1. what it is

@Composable
private fun Intro(
    tint: Color,
    showcase: List<Lookup.Found>,
    settled: Boolean,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val pager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == 2

    TintFrame(tint) {
        SkipRow(tint, onSkip)
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                when (i) {
                    0 -> MiniRoad(tint, showcase, settled)
                    1 -> KindCards(showcase, settled)
                    else -> BigZero(tint)
                }
                Spacer(Modifier.height(Space.s4))
                Text(
                    when (i) {
                        0 -> "In the order it arrives"
                        1 -> "Films, series, anime, cartoons"
                        else -> "Works offline"
                    },
                    style = Cue.type.h1,
                    color = OnTint.ink,
                )
                Spacer(Modifier.height(Space.s2))
                Text(
                    when (i) {
                        0 -> "Out now at the top. Dated below."
                        1 -> "One list for all of it, episode counts included."
                        else -> "Sign in only to back your list up."
                    },
                    style = Cue.type.body,
                    color = OnTint.label(tint),
                )
            }
        }
        Dots(3, pager.currentPage, tint)
        TintButton(
            if (last) "Pick what you watch" else "Next",
            tint,
            primary = true,
            onClick = {
                if (last) onNext()
                else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
        )
    }
}

/** A working piece of road: two band markers, the line between them, and a tile on it. */
@Composable
private fun MiniRoad(tint: Color, showcase: List<Lookup.Found>, settled: Boolean) {
    // The tiles here are real suggestions, so the marker has to tell the truth about whichever
    // ones turned up. Only a film can honestly be called out as a whole -- a series two
    // episodes into its run is airing, and a trending list rarely says which -- so the "Out
    // now" slot takes the first film it can find and falls back to the airing stamp when the
    // list has none.
    val first = showcase.firstOrNull { it.kind == Kind.Film } ?: showcase.getOrNull(0)
    val airing = first != null && first.kind != Kind.Film
    Row(Modifier.fillMaxWidth().height(260.dp)) {
        Column(Modifier.width(72.dp)) {
            Text(
                if (airing) "Still\nairing" else "Out\nnow",
                style = Cue.type.micro,
                color = OnTint.label(tint),
            )
            Spacer(Modifier.height(Space.s1))
            Dot(tint)
            Canvas(Modifier.width(72.dp).weight(1f)) {
                drawLine(
                    color = OnTint.line(tint),
                    start = androidx.compose.ui.geometry.Offset(10f, 0f),
                    end = androidx.compose.ui.geometry.Offset(10f, size.height),
                    strokeWidth = 2f,
                )
            }
            Text("In 3\ndays", style = Cue.type.micro, color = OnTint.label(tint))
            Spacer(Modifier.height(Space.s1))
            Dot(tint)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
            MiniTile(
                ROAD_TILES[0], first,
                if (airing) "Airing, and waiting" else "Out and waiting",
                tint, settled,
            )
            MiniTile(
                ROAD_TILES[1],
                showcase.firstOrNull { it !== first },
                "Dated, further down", tint, settled,
            )
        }
    }
}

@Composable
private fun Dot(tint: Color) {
    Box(
        Modifier.size(14.dp).clip(CircleShape).background(OnTint.ink),
    )
}

@Composable
private fun MiniTile(
    artIndex: Int,
    f: Lookup.Found?,
    band: String,
    tint: Color,
    settled: Boolean,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(Radius.md)),
    ) {
        ShowcaseCard(
            art = Catalog.artworks[artIndex],
            found = f,
            settled = settled,
            modifier = Modifier.fillMaxSize(),
        )
        // The same scrim the real road puts under a tile's name. Without it white text lands
        // on whichever part of the artwork happens to be pale -- the cream half of a Diag, the
        // sun of a Sun -- and becomes unreadable on exactly the screen meant to explain the
        // app.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.88f),
                    )
                )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(Space.s2)) {
            Text(
                f?.name ?: band,
                style = Cue.type.h3,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(band, style = Cue.type.micro, color = Color.White, maxLines = 1)
        }
    }
}

/** Four of them, rather than the words "films, series, anime and cartoons". */
@Composable
private fun KindCards(showcase: List<Lookup.Found>, settled: Boolean) {
    val fallback = listOf("Film", "Series", "Anime", "Cartoon")
    // One of each kind first, then whatever is left. The heading promises films, series and
    // cartoons, so four cards all labelled Film undercuts the sentence above them.
    val spread = remember(showcase) {
        val rest = showcase.drop(2)
        (rest.distinctBy { it.kind } + rest).distinctBy { it.sourceId }
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.s1),
    ) {
        KIND_CARDS.forEachIndexed { slot, artIndex ->
            // Drawn from past the two the road pane shows, so no poster appears twice.
            val f = spread.getOrNull(slot)
            Column(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(Radius.sm)),
                ) {
                    ShowcaseCard(
                        art = Catalog.artworks[artIndex],
                        found = f,
                        settled = settled,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(Space.s1))
                Text(
                    f?.kind?.label ?: fallback[slot],
                    style = Cue.type.micro,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The road's own giant numeral, saying the number that matters here. */
@Composable
private fun BigZero(tint: Color) {
    Row(
        Modifier.fillMaxWidth().height(260.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("0", style = Cue.type.road, color = OnTint.ink)
        Spacer(Modifier.width(Space.s2))
        Column {
            Text("accounts", style = Cue.type.roadUnit, color = OnTint.ink)
            Text("required", style = Cue.type.roadUnit, color = OnTint.ink)
        }
    }
}

// --------------------------------------------------------------------- 2. genres

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickGenres(tint: Color, onNext: () -> Unit, onSkip: () -> Unit) {
    val picked = remember { chosenGenres.toMutableStateList() }

    TintFrame(tint) {
        SkipRow(tint, onSkip)
        Text("What do you watch?", style = Cue.type.h1, color = OnTint.ink)
        Spacer(Modifier.height(Space.s2))
        Text("Pick about $WANTED.", style = Cue.type.body, color = OnTint.label(tint))
        Spacer(Modifier.height(Space.s3))

        // Pictures, not words. A list of eighteen nouns is a form; eighteen posters is the
        // thing being asked about. Three across is as many as can carry a poster and still be
        // recognisable at this width, and it is the shape the rest of the app uses for a grid.
        LazyVerticalGrid(
            columns = GridCells.Fixed(GENRE_COLUMNS),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.s1),
            verticalArrangement = Arrangement.spacedBy(Space.s1),
        ) {
            items(Genres.offered, key = { it }) { g ->
                GenreTile(g, g in picked, tint) {
                    if (g in picked) picked.remove(g) else picked.add(g)
                }
            }
        }

        Spacer(Modifier.height(Space.s2))
        Counter(picked.size, tint, zero = "Pick about $WANTED \u2014 or skip, and the suggestions go broad")
        TintButton(
            if (picked.isEmpty()) "Skip this" else "Next",
            tint,
            primary = true,
            onClick = {
                chosenGenres.clear()
                chosenGenres.addAll(picked)
                onNext()
            },
        )
    }
}

/**
 * One genre, as the poster of something that is plainly that genre.
 *
 * The picture is fixed per genre rather than taken from what is trending; [GenreArt] says why.
 * Picked is shown three ways at once -- the tint washes over the picture, a hairline rings the
 * tile, and a tick sits in the corner -- because one of them alone is easy to miss on a grid
 * where every tile is a different photograph.
 */
@Composable
private fun GenreTile(name: String, picked: Boolean, tint: Color, onClick: () -> Unit) {
    val show = LocalShowPosters.current
    val context = LocalContext.current
    val url = remember(name) { GenreArt.url(name) }
    val art = remember(name) { Catalog.artFor(name) }

    val ready = remember(url, show) { if (show) Posters.peek(url) else null }
    var image by remember(url) { mutableStateOf(ready) }

    LaunchedEffect(url, show) {
        if (image == null && show && url.isNotBlank()) image = Posters.load(context, url)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(Radius.md))
            .background(Color(art.tint))
            .clickable(
                onClickLabel = if (picked) "Drop $name" else "Pick $name",
                role = Role.Checkbox,
                onClick = onClick,
            ),
    ) {
        val shown = image
        if (shown != null) {
            val fade = remember(url) { Animatable(if (ready != null) 1f else 0f) }
            LaunchedEffect(shown) { fade.animateTo(1f, tween(280)) }
            Image(
                bitmap = shown.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().graphicsLayer { alpha = fade.value },
            )
        }

        // These posters were chosen for what they say about a genre, not for having a quiet
        // bottom third, so the name gets a scrim under it rather than a hope.
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0.42f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.82f),
                ),
            ),
        )

        if (picked) {
            Box(Modifier.matchParentSize().background(tint.copy(alpha = 0.60f)))
            Box(
                Modifier
                    .matchParentSize()
                    .border(Size.hairline * 2, OnTint.ink, RoundedCornerShape(Radius.md)),
            )
        }

        Text(
            name,
            style = Cue.type.micro,
            color = OnTint.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = Space.s1)
                .padding(bottom = Space.s1),
        )

        if (picked) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(Space.fine * 2)
                    .size(Size.mike)
                    .clip(CircleShape)
                    .background(OnTint.ink),
                contentAlignment = Alignment.Center,
            ) {
                Text("\u2713", style = Cue.type.micro, color = tint)
            }
        }
    }
}

// --------------------------------------------------------------------- 3. titles

@Composable
private fun PickTitles(tint: Color, onAdd: (List<Lookup.Found>) -> Unit, onDone: () -> Unit) {
    var found by remember { mutableStateOf<List<Lookup.Found>?>(null) }
    val taken = remember { mutableListOf<Lookup.Found>().toMutableStateList() }
    var adding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        found = withContext(Dispatchers.IO) {
            runCatching { Lookup.popular(chosenGenres) }.getOrDefault(emptyList())
        }
    }

    fun finish() {
        if (taken.isEmpty()) { onDone(); return }
        adding = true
        scope.launch {
            // The second call per title, exactly as the Add screen makes it: discover knows
            // the name and the poster, this knows how many episodes there are, when the next
            // one lands, and the full genre list. Without it a series would arrive as 1/1.
            val full = withContext(Dispatchers.IO) {
                taken.map { runCatching { Lookup.detail(it) }.getOrDefault(it) }
            }
            onAdd(full)
            onDone()
        }
    }

    TintFrame(tint) {
        SkipRow(tint, onDone)
        Text("Start your list", style = Cue.type.h1, color = OnTint.ink)
        Spacer(Modifier.height(Space.s2))
        Text(
            if (chosenGenres.isEmpty()) {
                "Widely watched. Add about $WANTED."
            } else {
                chosenGenres.joinToString(", ") + ". Add about $WANTED."
            },
            style = Cue.type.body,
            color = OnTint.label(tint),
        )
        Spacer(Modifier.height(Space.s3))

        val list = found
        when {
            list == null -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text("Looking\u2026", style = Cue.type.body, color = OnTint.label(tint))
            }

            list.isEmpty() -> Box(Modifier.weight(1f)) {
                Text(
                    "Nothing to suggest just now.",
                    style = Cue.type.body,
                    color = OnTint.label(tint),
                )
            }

            else -> LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Space.s1),
            ) {
                items(list, key = { it.sourceId }) { f ->
                    SuggestRow(f, f in taken, tint) {
                        if (f in taken) taken.remove(f) else taken.add(f)
                    }
                }
            }
        }

        Counter(taken.size, tint, zero = "$WANTED suggested \u2014 or skip, and start empty")
        TintButton(
            when {
                adding -> "Adding\u2026"
                taken.isEmpty() -> "Start with an empty list"
                else -> "Add ${taken.size} and finish"
            },
            tint,
            primary = true,
            enabled = !adding,
            onClick = { finish() },
        )
    }
}

@Composable
private fun SuggestRow(f: Lookup.Found, taken: Boolean, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(if (taken) OnTint.raised(tint) else Color.Transparent)
            .clickable(
                onClickLabel = if (taken) "Remove ${f.name}" else "Add ${f.name}",
                role = Role.Checkbox,
                onClick = onClick,
            )
            .padding(Space.s1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        Cover(
            art = Catalog.artFor(f.name),
            name = f.name,
            poster = f.poster.orEmpty(),
            modifier = Modifier
                .size(Size.rowArt, Size.rowArt * 1.5f)
                .clip(RoundedCornerShape(Radius.sm)),
        )
        Column(Modifier.weight(1f)) {
            Text(
                f.name,
                style = Cue.type.h3,
                color = OnTint.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(f.line, style = Cue.type.micro, color = OnTint.label(tint), maxLines = 1)
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (taken) OnTint.ink else OnTint.raised(tint)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (taken) "\u2713" else "+",
                style = Cue.type.h3,
                color = if (taken) tint else OnTint.ink,
            )
        }
    }
}

// --------------------------------------------------------------------- shared

@Composable
private fun TintFrame(tint: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(tint)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = Space.s3)
            .padding(bottom = Space.s3),
        content = content,
    )
}

/** A button on a tinted screen, where the theme accent would fight the artwork. */
@Composable
private fun TintButton(
    text: String,
    tint: Color,
    primary: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(CircleShape)
            .background(if (primary) OnTint.ink else OnTint.raised(tint))
            .clickable(enabled = enabled, onClickLabel = text, role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Cue.type.h3, color = if (primary) tint else OnTint.ink)
    }
}

@Composable
private fun TintChip(text: String, selected: Boolean, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .defaultMinSize(minHeight = Size.touch)
            .clip(CircleShape)
            .background(if (selected) OnTint.ink else OnTint.raised(tint))
            .clickable(onClickLabel = text, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = Space.s2, vertical = Space.s1),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Cue.type.micro, color = if (selected) tint else OnTint.ink)
    }
}

@Composable
private fun SkipRow(tint: Color, onSkip: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.s2)) {
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .clip(CircleShape)
                .clickable(onClickLabel = "Skip", role = Role.Button, onClick = onSkip)
                .padding(horizontal = Space.s2, vertical = Space.s1),
        ) {
            Text("Skip", style = Cue.type.body, color = OnTint.label(tint))
        }
    }
}

/** Says what is wanted without ever standing in the way of the button below it. */
/**
 * A card on the opening that is waiting for a real poster.
 *
 * [Cover] paints the artwork and fades the poster over it, which is right everywhere else:
 * there the painting is the title's own picture until a better one arrives, and by the time
 * anything is drawn most titles already have theirs cached. On the first screen of a fresh
 * install nothing is cached and two round trips have to finish first -- what the titles are,
 * then the image itself -- so the painting sits there long enough to read as the finished
 * design, and replacing it reads as a fault. On a real phone it looked broken; on a warm
 * emulator it never did, which is why it took installing it to see.
 *
 * So this holds the artwork's own ground colour, which looks like a card that has not filled
 * in yet, and crossfades straight to the poster: one change instead of two. When no poster is
 * coming -- offline, posters turned off, or the search failed -- the painting fades in once
 * that is settled, so the screen is never short of its cards.
 */
@Composable
private fun ShowcaseCard(
    art: Artwork,
    found: Lookup.Found?,
    settled: Boolean,
    modifier: Modifier = Modifier,
) {
    val show = LocalShowPosters.current
    val context = LocalContext.current
    val url = found?.poster.orEmpty()

    // What is already decoded, asked for without suspending, so a picture the opening
    // prefetched is drawn on this card's very first frame rather than one frame later.
    val ready = remember(url, show) { if (show) Posters.peek(url) else null }

    var image by remember(url) { mutableStateOf(ready) }
    var tried by remember(url) { mutableStateOf(ready != null) }

    LaunchedEffect(url, show) {
        if (image == null && show && url.isNotBlank()) {
            image = Posters.load(context, url)
        }
        tried = true
    }

    // The painting is the answer only once there is no poster still on its way.
    val givenUp = settled && tried && image == null

    Box(modifier.background(Color(art.tint))) {
        val shown = image
        if (shown != null) {
            // Starts opaque when the picture was already in hand: there is nothing to fade
            // from, and fading in something that was never absent only draws attention to it.
            val fade = remember(url) { Animatable(if (ready != null) 1f else 0f) }
            LaunchedEffect(shown) { fade.animateTo(1f, tween(280)) }
            Image(
                bitmap = shown.asImageBitmap(),
                contentDescription = found?.name?.takeIf { it.isNotBlank() },
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().graphicsLayer { alpha = fade.value },
            )
        } else if (givenUp) {
            val fade = remember { Animatable(0f) }
            LaunchedEffect(Unit) { fade.animateTo(1f, tween(280)) }
            Box(Modifier.matchParentSize().graphicsLayer { alpha = fade.value }) {
                TitleArt(art, found?.name.orEmpty(), Modifier.matchParentSize())
            }
        }
    }
}

@Composable
private fun Counter(have: Int, tint: Color, zero: String) {
    Text(
        when {
            // Each screen says its own nothing-picked line: one offers suggestions and the
            // other asks for genres, and the shared wording read as nonsense on the genres
            // step, where nothing has been suggested yet.
            have == 0 -> zero
            have >= WANTED -> "$have picked"
            else -> "$have of $WANTED"
        },
        style = Cue.type.micro,
        color = OnTint.label(tint),
        modifier = Modifier.padding(vertical = Space.s2),
    )
}

@Composable
private fun Dots(count: Int, current: Int, tint: Color) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.s3),
        horizontalArrangement = Arrangement.spacedBy(Space.s1, Alignment.CenterHorizontally),
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(if (i == current) 10.dp else 6.dp)
                    .clip(CircleShape)
                    .background(if (i == current) OnTint.ink else OnTint.line(tint)),
            )
        }
    }
}
