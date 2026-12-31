package com.jinatra.cuelist.ui.road

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.jinatra.cuelist.data.Posters
import com.jinatra.cuelist.ui.components.LocalShowPosters
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.Band
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Road
import com.jinatra.cuelist.data.Status
import com.jinatra.cuelist.data.Stop
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.ButtonTone
import com.jinatra.cuelist.ui.components.Cover
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.OnTint
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import java.time.LocalDate
import kotlin.math.abs

private val LINE_X = 32.dp
private val LANE = 64.dp
private val TILE_HEIGHT = 216.dp
// 48 for the count and its unit on one line, 8 and 24 for the line that says which title,
// 16 and 48 for the filter row, and 24 + 16 of padding around the lot.
//
// It was 232: the count was set at the road's full 80sp with its unit stacked in two words
// beside it, which spent a third of the screen before a single card. Half the size on one
// line says the same number.
private val HEAD_HEIGHT = 184.dp

/** The size of the count in the head, and what it shrinks to as the road moves. */
private val COUNT_SIZE = 44.sp
private val COUNT_SMALL = 30.sp

/**
 * How far the road scrolls while the head gets out of the way.
 *
 * Short on purpose. The head is worth its space when you open the screen and stops being
 * worth it the moment you are reading the road, so the handover wants to be done within the
 * first card rather than drawn out over the whole list.
 */
private val COLLAPSE_OVER = 120.dp

/** The road style sets 72sp of line for 80sp of type; the count keeps that ratio. */
private const val LINE_RATIO = 0.9f
private val DOCK_SPACE = 104.dp

/** The row the focused tile is measured against, from the top of the scrolling area. */
/**
 * Where a tile's centre must sit to take focus, measured from the top of the list.
 *
 * It has to be BELOW where the content starts, or a tile scrolled up behind the head wins
 * focus and the head confidently describes a title nobody can see. That was a real bug: at
 * 140dp, with the head 168dp tall, the road showed three dated stops while the count read
 * "13 episodes ready, Vinland Saga". 112dp past the first tile's top puts the line just
 * inside it, so at rest the first stop is the focused one.
 */
private val FOCUS_LINE = HEAD_HEIGHT + Space.s3 + 112.dp

/**
 * Which stretch of the road you are looking at.
 *
 * Released and Upcoming are not simply two halves of the same list. A show with two episodes
 * waiting and a third dated next week belongs under both, and says a different thing in each:
 * two episodes to watch, or eight days to the next. All is still the road as built -- every
 * title once, placed by the soonest thing you can do with it.
 */
private enum class RoadFilter(val label: String) {
    All("All"),
    Released("Released"),
    Upcoming("Upcoming"),
}

private sealed interface RoadRow {
    data class Marker(val band: Band) : RoadRow
    data class Gap(val height: Int, val label: String?, val stop: Stop) : RoadRow
    data class TileRow(val stop: Stop, val index: Int) : RoadRow
    data class Closing(val titles: List<Title>) : RoadRow
}

/**
 * The home screen.
 *
 * One road that starts at today. Everything released and still waiting for you sits at the top,
 * dated things stretch below it with the gaps drawn to the length of the wait, and anything
 * announced without a date closes it. The tile nearest [FOCUS_LINE] takes focus, the whole
 * screen repaints in that title's own colour, and the count in the head changes to mean
 * whatever that stop is — episodes ready, days to go, or titles waiting on a date.
 */
@Composable
fun RoadScreen(
    library: Library,
    today: LocalDate,
    tintFromRoad: Boolean,
    onOpenTitle: (String) -> Unit,
    onSettings: () -> Unit,
    onWeek: () -> Unit,
    onList: () -> Unit,
    onStats: () -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(RoadFilter.All) }
    val stops = remember(library, today, filter) {
        when (filter) {
            RoadFilter.All -> library.road(today)
            RoadFilter.Released -> Road.ready(library.titles, today)
            RoadFilter.Upcoming -> Road.upcoming(library.titles, today)
        }
    }
    val waits = remember(stops) { Road.waits(stops) }
    // What you have finished closes the whole road, not a slice of it: under a filter it is
    // an answer to a question nobody asked.
    val closing = remember(library, filter) {
        if (filter != RoadFilter.All) emptyList()
        else library.titles.filter { it.status == Status.Watched || it.status == Status.Dropped }
    }
    // Whether there is anything on the list at all, as opposed to nothing under this filter.
    // The two want different words, and offering "add a title" to somebody who has forty is
    // the sort of thing that makes an app feel like it has lost them.
    val anyLive = remember(library) { library.titles.any { !it.isDone } }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val focusPx = with(density) { FOCUS_LINE.toPx() }

    val rows = remember(stops, waits, closing) {
        buildList {
            var band: Band? = null
            stops.forEachIndexed { i, s ->
                if (s.band != band) { band = s.band; add(RoadRow.Marker(s.band)) }
                add(RoadRow.Gap(Road.gapDp(waits[i]), Road.gapLabel(s.band, waits[i]), s))
                add(RoadRow.TileRow(s, i))
            }
            if (closing.isNotEmpty()) add(RoadRow.Closing(closing))
        }
    }
    val tileRowIndex = remember(rows) {
        rows.withIndex().filter { it.value is RoadRow.TileRow }
            .associate { it.index to (it.value as RoadRow.TileRow).index }
    }

    val focused by remember(stops) {
        derivedStateOf {
            if (stops.isEmpty()) return@derivedStateOf null
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 40) {
                return@derivedStateOf stops.first()
            }
            val info = listState.layoutInfo
            val line = info.viewportStartOffset + focusPx
            info.visibleItemsInfo
                .filter { it.index in tileRowIndex }
                .minByOrNull { abs(it.offset + it.size / 2f - line) }
                ?.let { stops[tileRowIndex.getValue(it.index)] }
                ?: stops.first()
        }
    }

    // The screen's colour comes from the focused title's own poster now, not from the
    // painted artwork -- which was picked by hashing the letters of the name, so two films
    // that look nothing alike could sit on the identical ground, and usually did. The
    // painting's tint is still what stands in while the picture is being read, for a title
    // that has no poster, and for anyone who has turned posters off.
    val context = LocalContext.current
    val showPosters = LocalShowPosters.current
    val poster = focused?.poster.orEmpty()
    // Keyed on the settings too, not only on which poster is in front. Reading the colour
    // out of the cache regardless would leave the road wearing a picture's colour after you
    // had turned pictures off, which is not what that switch is for.
    var fromPoster by remember(poster, showPosters, tintFromRoad) {
        mutableStateOf(
            if (showPosters && tintFromRoad) Posters.groundNow(poster)?.let { Color(it) }
            else null,
        )
    }
    LaunchedEffect(poster, showPosters, tintFromRoad) {
        if (fromPoster == null && tintFromRoad && showPosters && poster.isNotBlank()) {
            fromPoster = Posters.ground(context, poster)?.let { Color(it) }
        }
    }

    // 0 at rest, 1 once the road has moved past [COLLAPSE_OVER]. Derived rather than
    // remembered against the raw offset, so the head redraws only when the figure changes
    // and not on every pixel of a fling.
    val collapsePx = with(density) { COLLAPSE_OVER.toPx() }
    val collapse by remember(collapsePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / collapsePx).coerceIn(0f, 1f)
        }
    }

    val fallback = Cue.colors.bg1
    val target = focused
        ?.let { fromPoster ?: Color(it.art.tint) }
        ?.takeIf { tintFromRoad } ?: fallback
    val tint by animateColorAsState(target, tween(600), label = "tint")

    Box(
        Modifier
            .fillMaxSize()
            .background(tint)
    ) {
        if (stops.isEmpty() && !anyLive) {
            EmptyRoad(tint, onAdd, onImport)
        } else if (stops.isEmpty()) {
            Text(
                if (filter == RoadFilter.Upcoming) "Nothing dated ahead." else "Nothing out yet.",
                style = Cue.type.body,
                color = OnTint.ink.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = Space.s3),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = HEAD_HEIGHT + Space.s3, bottom = DOCK_SPACE),
            ) {
                items(rows.size, key = { i -> rowKey(rows[i], i) }) { i ->
                    when (val row = rows[i]) {
                        is RoadRow.Marker -> BandMarker(row.band, tint)
                        is RoadRow.Gap -> GapRow(row.height, row.label, row.stop, tint)
                        is RoadRow.TileRow -> StopRow(
                            stop = row.stop,
                            tint = tint,
                            focused = focused?.key == row.stop.key,
                            onClick = { onOpenTitle(row.stop.titleId) },
                        )
                        is RoadRow.Closing -> ClosingGrid(row.titles, onOpenTitle)
                    }
                }
            }
        }

        /*
         * The pill says "see the dates that moved", so it has to actually show one. It used to
         * open My list, which knows nothing about dates and left you looking at every title
         * you own wondering which one had shifted. Now it scrolls the road to the first stop
         * that moved, where the new date and the "Moved from" line are both already drawn.
         */
        val firstMoved = remember(rows) {
            rows.indexOfFirst { it is RoadRow.TileRow && it.stop.moved }
        }
        Head(
            collapse = collapse,
            stop = focused,
            tint = tint,
            filter = filter,
            showFilter = anyLive,
            onFilter = { filter = it },
            moved = remember(library, today) { movedCount(library, today) },
            onSettings = onSettings,
            onWeek = onWeek,
            onMoved = {
                if (firstMoved >= 0) {
                    scope.launch {
                        // One row up, so the gap carrying the date is on screen with the tile.
                        listState.animateScrollToItem((firstMoved - 1).coerceAtLeast(0))
                    }
                }
            },
        )

        Dock(onList = onList, onStats = onStats, onAdd = onAdd)
    }
}

private fun rowKey(row: RoadRow, i: Int): String = when (row) {
    is RoadRow.Marker -> "m-${row.band.name}"
    is RoadRow.Gap -> "g-$i"
    is RoadRow.TileRow -> "t-${row.stop.key}"
    is RoadRow.Closing -> "closing"
}

private fun movedCount(library: Library, today: LocalDate): Int =
    library.titles.sumOf { t ->
        t.dues.count { d ->
            d.movedFrom != null && d.day != null && d.day >= today.toEpochDay()
        }
    }

/* ----------------------------------------------------------------- the head */

@Composable
private fun Head(
    collapse: Float,
    stop: Stop?,
    tint: Color,
    filter: RoadFilter,
    showFilter: Boolean,
    onFilter: (RoadFilter) -> Unit,
    moved: Int,
    onSettings: () -> Unit,
    onWeek: () -> Unit,
    onMoved: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(tint)
            .statusBarsPadding()
            .padding(start = Space.s3, end = Space.s3, top = Space.s3, bottom = Space.s2)
    ) {
        Column {
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    stop?.count?.toString() ?: "0",
                    // Lerped rather than animated: it is tied to where the road is, so it
                    // has to run backwards the instant you scroll back up.
                    style = Cue.type.road.copy(
                        fontSize = lerp(COUNT_SIZE, COUNT_SMALL, collapse),
                        lineHeight = lerp(COUNT_SIZE, COUNT_SMALL, collapse) * LINE_RATIO,
                    ),
                    color = OnTint.ink,
                )
                Spacer(Modifier.width(Space.s1))
                // One line, not two stacked words. "episodes" over "ready" was what made the
                // count 80sp worth of screen; side by side it reads the same and costs a
                // third of it.
                Text(
                    listOfNotNull(stop?.unitTop ?: "titles", stop?.unitBottom ?: "ahead")
                        .joinToString(" ")
                        .trim(),
                    style = Cue.type.roadUnit,
                    color = OnTint.ink,
                    modifier = Modifier.padding(bottom = Space.fine),
                )
            }
            // The line that says which title. It fades and gives its height back as the road
            // moves, so the head hands its space over instead of holding it the whole way
            // down. Measured at full height and then cropped, so the words never reflow.
            if (collapse < 1f) {
                Spacer(Modifier.height(Space.s1 * (1f - collapse)))
                Text(
                    stop?.what ?: "Nothing on your list yet",
                    style = Cue.type.body,
                    color = OnTint.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .graphicsLayer { alpha = 1f - collapse }
                        .layout { measurable, constraints ->
                            val placed = measurable.measure(constraints)
                            val height = (placed.height * (1f - collapse)).roundToInt()
                            layout(placed.width, height) { placed.place(0, 0) }
                        },
                )
            }
        }

            // Kept out of the live region above: it is a control, and a screen reader that
            // re-reads three buttons every time the focused tile changes is unusable.
            if (showFilter) {
                Spacer(Modifier.height(Space.s2))
                FilterRow(filter, tint, onFilter)
            }
        }

        Row(
            Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(Space.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (moved > 0) {
                Box(
                    Modifier
                        .defaultMinSize(minHeight = Size.touch)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(
                            onClickLabel = "See the dates that moved",
                            role = Role.Button, onClick = onMoved,
                        )
                        .padding(horizontal = Space.s2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (moved == 1) "1 moved" else "$moved moved",
                        style = Cue.type.micro, color = Color(0xFF08080A),
                    )
                }
            }
            // The week sits next to settings rather than in the dock below: three worded
            // pills already do not fit a 390dp phone, and what airs on Thursday belongs beside
            // the dates it is about, not beside the lists.
            Box(
                Modifier
                    .size(Size.touch)
                    .clip(CircleShape)
                    .background(OnTint.raised(tint))
                    .clickable(role = Role.Button, onClick = onWeek),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.CalendarMonth,
                    contentDescription = "This week",
                    tint = OnTint.ink,
                )
            }
            Box(
                Modifier
                    .size(Size.touch)
                    .clip(CircleShape)
                    .background(OnTint.raised(tint))
                    .clickable(role = Role.Button, onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = "Settings", tint = OnTint.ink)
            }
        }
    }
}

/**
 * Three chips: the whole road, what is out, what is still to come.
 *
 * In the head rather than the dock, because it is about the road rather than about where else
 * you can go, and because the dock is already at the width a 390dp phone will take. The
 * chosen one is white on the tint instead of outlined, so which stretch you are on is legible
 * at arm's length and does not depend on reading a border.
 */
@Composable
private fun FilterRow(current: RoadFilter, tint: Color, onPick: (RoadFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
        RoadFilter.entries.forEach { f ->
            val on = f == current
            Box(
                Modifier
                    .defaultMinSize(minHeight = Size.touch)
                    .clip(CircleShape)
                    .background(if (on) Color.White else OnTint.raised(tint))
                    .clickable(onClickLabel = f.label, role = Role.Button) { onPick(f) }
                    .semantics { selected = on }
                    .padding(horizontal = Space.s2),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    f.label,
                    style = Cue.type.body.copy(fontWeight = FontWeight.W700),
                    color = if (on) Color(0xFF08080A) else OnTint.ink,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/* ----------------------------------------------------------------- the road */

@Composable
private fun Lane(tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(start = LINE_X)
            .width(2.dp)
            .fillMaxSize()
            .background(OnTint.line(tint))
    )
}

/**
 * The name of the stretch of road you are entering.
 *
 * It sits at the page margin, in the same face and weight as the count above it, and the lane
 * stops dead on either side of it. A band is a change of subject - what you can watch now, what
 * is dated, what is only announced - and a line running straight through it would say the
 * opposite.
 */
@Composable
private fun BandMarker(band: Band, tint: Color) {
    Text(
        band.label,
        style = Cue.type.h1,
        color = OnTint.ink,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.s3, end = Space.s2, top = Space.s4, bottom = Space.s2),
    )
}

/**
 * The stretch above a stop, and the moment that stop happens.
 *
 * Its height is the wait itself, so a month of nothing looks like a month of nothing rather
 * than like the gap before next Thursday. The date and its dot sit here, in the break, rather
 * than beside the tile: the line stops because something happens, and this is the something.
 * Beside the tile they only crowded the artwork and left this space doing no work at all.
 */
@Composable
private fun GapRow(height: Int, label: String?, stop: Stop, tint: Color) {
    Box(Modifier.fillMaxWidth().height(height.dp)) {
        Column(
            Modifier.width(LANE).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.fine, Alignment.CenterVertically),
        ) {
            Text(stop.stampTop, style = Cue.type.stamp, color = OnTint.ink, textAlign = TextAlign.Center)
            Text(stop.stampBottom, style = Cue.type.stamp, color = OnTint.ink, textAlign = TextAlign.Center)
            Box(
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .then(
                        // A filled dot is a moment you can act on now; a ring is one that has
                        // not happened yet. The shape carries it, not the colour.
                        if (stop.band == Band.Ready) Modifier.background(OnTint.ink)
                        else Modifier.border(3.dp, OnTint.ink, CircleShape)
                    )
            )
        }
        if (label != null) {
            Text(
                label,
                style = Cue.type.micro,
                color = OnTint.label(tint),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = LANE),
            )
        }
    }
}

@Composable
private fun StopRow(stop: Stop, tint: Color, focused: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (focused) 1f else 0.93f, tween(450), label = "scale")
    val fade by animateFloatAsState(if (focused) 1f else 0.6f, tween(450), label = "fade")

    Box(Modifier.fillMaxWidth().height(TILE_HEIGHT)) {
        Lane(tint)

        Box(
            Modifier
                .padding(start = LANE, end = Space.s2)
                .fillMaxSize()
                .scale(scale)
                .alpha(fade)
                .clip(RoundedCornerShape(Radius.lg + Space.s1))
                .border(
                    Size.hairline,
                    OnTint.edge(tint),
                    RoundedCornerShape(Radius.lg + Space.s1),
                )
                .clickable(onClickLabel = stop.name, role = Role.Button, onClick = onClick)
        ) {
            Cover(stop.art, stop.name, stop.poster, Modifier.fillMaxSize())
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.88f),
                        )
                    )
                    .padding(start = Space.s2, end = Space.s2, top = LANE, bottom = Space.s2),
            ) {
                Text(stop.name, style = Cue.type.h3, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(stop.caption, stop.sub).filter { it.isNotBlank() }.joinToString(" \u00b7 "),
                    style = Cue.type.micro,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** What closes the road: things you have finished or given up on. */
@Composable
private fun ClosingGrid(titles: List<Title>, onOpen: (String) -> Unit) {
    Column(Modifier.padding(start = LANE, end = Space.s2, top = Space.s5)) {
        Text("Already watched", style = Cue.type.h2, color = OnTint.ink)
        Spacer(Modifier.height(Space.s2))
        titles.chunked(3).forEach { rowTitles ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = Space.s1),
                horizontalArrangement = Arrangement.spacedBy(Space.s1),
            ) {
                rowTitles.forEach { t ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(132.dp)
                            .clip(RoundedCornerShape(Radius.lg))
                            .clickable(onClickLabel = t.name, role = Role.Button) { onOpen(t.id) }
                    ) { Cover(t.art, t.name, t.poster, Modifier.fillMaxSize()) }
                }
                repeat(3 - rowTitles.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/* --------------------------------------------------------------- the states */

@Composable
private fun EmptyRoad(tint: Color, onAdd: () -> Unit, onImport: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = Space.s3)
            .padding(top = HEAD_HEIGHT + Space.s3, bottom = DOCK_SPACE),
    ) {
        Text("Add a film, a series or an anime", style = Cue.type.h1, color = OnTint.ink)
        Spacer(Modifier.height(Space.s3))
        TintButton("Add your first title", tint, primary = true, icon = Icons.Rounded.Add, onClick = onAdd)
        Spacer(Modifier.height(Space.s1))
        TintButton("Bring a list you already keep", tint, primary = false, onClick = onImport)
    }
}

/** A button on a tinted screen, where the theme accent would fight the artwork. */
@Composable
private fun TintButton(
    text: String,
    tint: Color,
    primary: Boolean,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(CircleShape)
            .background(if (primary) Color.White else OnTint.raised(tint))
            .clickable(onClickLabel = text, role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.s1, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (primary) Color(0xFF08080A) else OnTint.ink
        if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
        Text(text, style = Cue.type.h3, color = ink)
    }
}

/* ----------------------------------------------------------------- the dock */

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Dock(
    onList: () -> Unit,
    onStats: () -> Unit,
    onAdd: () -> Unit,
) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = Space.s3, start = Space.s2, end = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Pill("My list", onClick = onList)
        Pill("Your year", onClick = onStats)
        AddButton(onAdd)
    }
}

/**
 * Three worded pills do not fit a 390dp phone: measured, they want about 465dp, so the third
 * one silently wrapped its label into a column. The two that name a place keep their words;
 * the one everybody already knows the shape of becomes a circle and keeps its name for a
 * screen reader. It is also the only one that takes the theme accent, because three buttons of
 * equal weight leave nothing looking like the thing to press.
 */
@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .defaultMinSize(minWidth = Size.touch, minHeight = 56.dp)
            .clip(CircleShape)
            .background(Cue.colors.bg2)
            .clickable(onClickLabel = text, role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.s3, vertical = Space.s2),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = Cue.type.body.copy(fontWeight = FontWeight.W700),
            color = Cue.colors.fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Cue.colors.accent)
            .clickable(onClickLabel = "Add a title", role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Add,
            contentDescription = "Add a title",
            tint = Cue.colors.onAccent,
            modifier = Modifier.size(24.dp),
        )
    }
}
