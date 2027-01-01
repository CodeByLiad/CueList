package com.jinatra.cuelist.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.jinatra.cuelist.R
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Settings
import com.jinatra.cuelist.data.Shot
import com.jinatra.cuelist.data.Stats
import com.jinatra.cuelist.data.Stub
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.ButtonTone
import com.jinatra.cuelist.ui.components.Chip
import com.jinatra.cuelist.ui.components.EmptyNote
import com.jinatra.cuelist.ui.components.InfoRow
import com.jinatra.cuelist.ui.components.NavRow
import com.jinatra.cuelist.ui.components.Panel
import com.jinatra.cuelist.ui.components.Screen
import com.jinatra.cuelist.ui.components.SectionLabel
import com.jinatra.cuelist.ui.components.Swatch
import com.jinatra.cuelist.ui.components.ToggleRow
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.CueAccent
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space
import java.time.LocalDate
import kotlinx.coroutines.launch

/* --------------------------------------------------------------- your year */

/**
 * The year as a ticket stub.
 *
 * What was here before was five grey boxes, then a stat card that was dead on arrival with
 * nothing in it. A ticket survives being empty, because an unused ticket is still a ticket --
 * it reads as something waiting to be stamped rather than as a screen that failed to load.
 *
 * The counts are things you got to the end of, not episodes. Finishing a series is the thing
 * that takes a year; the episode tally was the smaller achievement wearing the bigger number.
 * The episodes are still in here, as the barcode: twelve bars, one per month, so the shape of
 * the year is printed into the stub rather than listed under it.
 */
@Composable
fun StatsScreen(
    library: Library,
    today: LocalDate,
    onDiary: () -> Unit = {},
    onBack: () -> Unit,
) {
    val stats = remember(library, today) { library.stats(today) }
    val tint = Cue.colors.accent
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf<String?>(null) }

    // The ticket is recorded as it is drawn, so what gets saved is the thing on the screen and
    // not a second copy of it built for export that could drift out of step.
    val shot = rememberGraphicsLayer()

    Screen(heading = "Your year", onBack = onBack) {
        Spacer(Modifier.height(Space.s3))
        Box(
            Modifier
                .drawWithContent {
                    // Recorded inside the draw scope, so the bitmap comes out at this screen's
                    // own size and density rather than at some default.
                    shot.record { this@drawWithContent.drawContent() }
                    drawLayer(shot)
                }
                // The ground is inside the recording on purpose. A layer keeps only what is
                // drawn into it, so without this the saved file is a transparent cut-out whose
                // punched notches come out as solid dots, and transparency is the one thing a
                // picture sent to someone else cannot rely on.
                .background(Cue.colors.bg1)
                .padding(Space.s2),
        ) {
            Ticket(today.year, stats, tint, Cue.colors.bg1)
        }

        Spacer(Modifier.height(Space.s3))
        BigButton(
            if (saving) "Saving\u2026" else "Save as PNG",
            tone = ButtonTone.Ghost,
            onClick = {
                if (!saving) {
                    saving = true
                    scope.launch {
                        val image = shot.toImageBitmap().asAndroidBitmap()
                        said = Shot.save(context, image, "CueList-${today.year}")
                        saving = false
                    }
                }
            },
        )
        if (said != null) {
            Spacer(Modifier.height(Space.s1))
            Text(said!!, style = Cue.type.micro, color = Cue.colors.dim)
        }

        SectionLabel("Day by day")
        Panel {
            NavRow(
                "Diary",
                sub = "The months, and what you watched on each day",
                divider = false,
                onClick = onDiary,
            )
        }

        SectionLabel("Where you watched them")
        if (stats.services.isEmpty()) {
            EmptyNote("Set it on a title.", tight = true)
        } else {
            val most = stats.services.first().second.coerceAtLeast(1)
            stats.services.forEach { (service, n) ->
                ServiceBar(service, n, n / most.toFloat(), tint)
            }
        }
    }
}

/**
 * The stub.
 *
 * [plate] is the colour behind the ticket, which the two notches are punched out in. It is
 * passed rather than read from the theme because this draws into a bitmap as well as onto the
 * screen, and the bitmap has no background of its own.
 */
@Composable
private fun Ticket(year: Int, stats: Stats, tint: Color, plate: Color) {
    val ink = Cue.colors.onAccent
    val any = stats.done.values.sum() > 0 || stats.minutes > 0
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(if (any) tint else Cue.colors.bg2),
    ) {
        val on = if (any) ink else Cue.colors.fg
        val faint = if (any) ink else Cue.colors.dim
        Column(Modifier.padding(start = Space.s2, end = Space.s2, top = Space.s2)) {
            Text(
                "ADMIT ONE \u00b7 CUELIST",
                style = Cue.type.micro.copy(fontWeight = FontWeight.W800, letterSpacing = 0.14.em),
                color = faint,
            )
            Spacer(Modifier.height(Space.s1))
            Text("$year", style = Cue.type.road.copy(fontSize = 56.sp), color = on)
        }
        Spacer(Modifier.height(Space.s1))
        Perforation(plate, if (any) ink else Cue.colors.hairline)
        Column(Modifier.padding(horizontal = Space.s2, vertical = Space.s2)) {
            Stub.rows(stats).forEach { (label, value) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = Space.fine),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        label,
                        style = Cue.type.micro.copy(
                            fontWeight = FontWeight.W700, letterSpacing = 0.1.em,
                        ),
                        color = faint,
                    )
                    Text(value, style = Cue.type.h2, color = on)
                }
            }
            Spacer(Modifier.height(Space.s1))
            Text(
                Stub.fine(stats),
                style = Cue.type.micro.copy(fontWeight = FontWeight.W700, letterSpacing = 0.06.em),
                color = faint,
            )
            Spacer(Modifier.height(Space.s2))
            Barcode(stats.months, if (any) ink else Cue.colors.hairline)
            if (!any) {
                Spacer(Modifier.height(Space.s2))
                Stamp()
            }
        }
    }
}

/**
 * The mark on an unused ticket.
 *
 * Set on the slant and in the accent, because the point of the empty state is that it reads as
 * a ticket waiting to be torn rather than as a screen that failed to find anything.
 */
@Composable
private fun Stamp() {
    Text(
        "NOT YET TORN",
        style = Cue.type.micro.copy(fontWeight = FontWeight.W800, letterSpacing = 0.14.em),
        color = Cue.colors.accent,
        modifier = Modifier
            .graphicsLayer { rotationZ = -6f }
            .border(Size.hairline * 2, Cue.colors.accent, RoundedCornerShape(Radius.xs))
            .padding(horizontal = Space.s1, vertical = Space.fine),
    )
}

/** The tear line, with a notch bitten out of each edge in the colour behind the ticket. */
@Composable
private fun Perforation(plate: Color, ink: Color) {
    Canvas(Modifier.fillMaxWidth().height(Space.s2)) {
        val y = size.height / 2
        drawLine(
            color = ink.copy(alpha = 0.32f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f)),
        )
        val r = size.height * 0.62f
        drawCircle(plate, r, Offset(0f, y))
        drawCircle(plate, r, Offset(size.width, y))
    }
}

/**
 * Twelve bars, one per month, January on the left.
 *
 * Every month is drawn whether or not anything happened in it: a barcode with gaps in it is
 * still a barcode, and a year with a quiet June should look like one.
 */
@Composable
private fun Barcode(months: List<Pair<String, Int>>, ink: Color) {
    val counted = months.toMap()
    val all = Library.MONTH_NAMES.map { counted[it] ?: 0 }
    val peak = all.max().coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(BAR_TALL),
        horizontalArrangement = Arrangement.spacedBy(Space.fine / 2),
        verticalAlignment = Alignment.Bottom,
    ) {
        all.forEach { n ->
            Box(
                Modifier
                    .weight(1f)
                    // Every bar starts from a floor rather than from nothing. Scaled from zero,
                    // one busy month in an otherwise quiet year draws a single black block beside
                    // eleven hairlines, which reads as a fault rather than as a year.
                    .height(BAR_SHORT + (BAR_TALL - BAR_SHORT) * (n / peak.toFloat()))
                    .background(ink.copy(alpha = if (n > 0) 1f else 0.35f)),
            )
        }
    }
}

private val BAR_SHORT = Space.s1
private val BAR_TALL = Space.s4

/** A ranked row with its share drawn under it, instead of a panel of numbers. */
@Composable
private fun ServiceBar(name: String, count: Int, share: Float, tint: Color) {
    Column(Modifier.fillMaxWidth().padding(bottom = Space.s2)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = Cue.type.body, color = Cue.colors.fg, maxLines = 1)
            Text("$count", style = Cue.type.micro, color = Cue.colors.dim)
        }
        Spacer(Modifier.height(Space.fine))
        Box(
            Modifier
                .fillMaxWidth()
                .height(Size.progress)
                .clip(CircleShape)
                .background(Cue.colors.hairline),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(share)
                    .height(Size.progress)
                    .clip(CircleShape)
                    .background(tint),
            )
        }
    }
}

/* ----------------------------------------------------------------- settings */

@Composable
fun SettingsScreen(
    library: Library,
    settings: Settings,
    version: String,
    onBack: () -> Unit,
    onAppearance: () -> Unit,
    onImport: () -> Unit,
    onAbout: () -> Unit,
    onSync: () -> Unit,
    onTint: (Boolean) -> Unit,
    onReminders: (Boolean) -> Unit,
    onSpoilers: (Boolean) -> Unit,
    onPosters: (Boolean) -> Unit,
    onCheckEpisodes: () -> Unit,
    checkBusy: Boolean,
    checkNote: String?,
    onErase: () -> Unit,
    exportJson: () -> String,
    syncEmail: String? = null,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var confirmErase by remember { mutableStateOf(false) }

    Screen(heading = "Settings", onBack = onBack) {
        SectionLabel("Look and feel")
        Panel {
            NavRow(
                "Appearance",
                sub = "${settings.accent.label}, ${if (Cue.colors.isDark) "Dark" else "Light"}",
                onClick = onAppearance,
            )
            ToggleRow(
                "Tint from the road",
                checked = settings.tintFromRoad,
                onCheck = onTint,
            )
            ToggleRow(
                "Show posters",
                checked = settings.showPosters,
                divider = false,
                onCheck = onPosters,
            )
        }

        SectionLabel("Watching")
        Panel {
            ToggleRow(
                "Airing reminders",
                sub = "The day before, at 8:00 PM",
                checked = settings.reminders,
                onCheck = onReminders,
            )
            ToggleRow(
                "Hide episode titles until watched",
                checked = settings.hideSpoilers,
                onCheck = onSpoilers,
            )
            NavRow(
                if (checkBusy) "Checking\u2026" else "Check for new episodes",
                // The answer appears where the question was asked, and nothing stands in
                // for it beforehand: the row's own name already says what it will do.
                sub = checkNote,
                divider = false,
            ) { if (!checkBusy) onCheckEpisodes() }
        }

        SectionLabel("Your data")
        Panel {
            NavRow(
                if (copied) "Copied to the clipboard" else "Export",
                sub = "${library.titles.size} titles as JSON",
            ) {
                clipboard.setText(AnnotatedString(exportJson()))
                copied = true
            }
            NavRow("Paste a list", onClick = onImport)
            NavRow(
                "Backup",
                sub = syncEmail ?: "Off",
                onClick = onSync,
            )
            NavRow("Erase everything", divider = false, danger = true) { confirmErase = true }
        }

        // "No analytics, ever" used to sit here as well as on the About screen. Saying it
        // twice did not make it twice as true.
        SectionLabel("About")
        Panel {
            NavRow("About CueList", divider = false, onClick = onAbout)
        }

        Spacer(Modifier.height(Space.s4))
        Text(
            "CueList $version \u00b7 by Jinatra \u00b7 GPL-3.0",
            style = Cue.type.micro, color = Cue.colors.dim,
        )
    }

    if (confirmErase) {
        AlertDialog(
            onDismissRequest = { confirmErase = false },
            containerColor = Cue.colors.bg2,
            title = { Text("Erase everything?", style = Cue.type.h2, color = Cue.colors.fg) },
            text = {
                Text(
                    "All ${library.titles.size} titles and every mark. This cannot be undone.",
                    style = Cue.type.body, color = Cue.colors.dim,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmErase = false; onErase() }) {
                    Text("Erase everything", style = Cue.type.h3, color = Cue.colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmErase = false }) {
                    Text("Keep it", style = Cue.type.h3, color = Cue.colors.fg)
                }
            },
        )
    }
}

/* --------------------------------------------------------------- appearance */

@Composable
fun AppearanceScreen(
    settings: Settings,
    onBack: () -> Unit,
    onAccent: (CueAccent) -> Unit,
    onDark: (Boolean) -> Unit,
    onFollowSystem: (Boolean) -> Unit,
) {
    Screen(
        heading = "Appearance",
        onBack = onBack,
    ) {
        SectionLabel("Accent")
        Spacer(Modifier.height(Space.s1))
        CueAccent.entries.chunked(4).forEach { row ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = Space.s2),
                horizontalArrangement = Arrangement.spacedBy(Space.s1),
            ) {
                row.forEach { a ->
                    Box(Modifier.weight(1f), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Swatch(
                            color = a.accent(Cue.colors.isDark),
                            label = a.label,
                            selected = a == settings.accent,
                        ) { onAccent(a) }
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        SectionLabel("Mode")
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
            // Following the phone still puts the app in one of these two, so show which one
            // rather than leaving both blank; the switch below says where the choice comes from.
            Chip("Light", !Cue.colors.isDark) { onDark(false) }
            Chip("Dark", Cue.colors.isDark) { onDark(true) }
        }
        Spacer(Modifier.height(Space.s2))
        Panel {
            ToggleRow(
                "Follow the phone",
                checked = settings.followSystem,
                divider = false,
                onCheck = onFollowSystem,
            )
        }
    }
}

/* -------------------------------------------------------------------- about */

@Composable
fun AboutScreen(version: String, onBack: () -> Unit) {
    Screen(
        heading = "About CueList",
        sub = "A tracker for one person's own list.",
        onBack = onBack,
    ) {
        SectionLabel("This build")
        Panel {
            InfoRow("Version", value = version)
            InfoRow("Licence", value = "GPL-3.0")
            InfoRow("Package", value = "com.jinatra.cuelist", divider = false)
        }

        SectionLabel("Where your list goes")
        Panel {
            InfoRow(
                "Nowhere, until you sign in",
                sub = "Backup puts a copy on one server. You can delete it from here.",
            )
            // Two different truths, and the app must not tell the wrong one. A build with
            // its own TMDB key talks to TMDB directly. A published build has no key, so its
            // film searches pass through CueList's own server, which can therefore see the
            // words — a real difference to anyone deciding whether to type a title in.
            if (Lookup.tmdbViaProxy) {
                InfoRow(
                    "Searching asks AniList, and TMDB through our server",
                    sub = "Only the words you type. Not stored, not tied to you.",
                )
            } else {
                InfoRow(
                    "Searching asks AniList and TMDB",
                    sub = "Only the words you type. Not tied to you.",
                )
            }
            InfoRow(
                "Posters come from those two",
                sub = "Fetched once, then kept here. Off in Settings, never fetched.",
            )
            InfoRow("No analytics, signed in or not", divider = false)
        }

        SectionLabel("Fonts")
        Panel {
            InfoRow(
                "Unbounded",
                sub = "The Unbounded Project Authors \u00b7 SIL Open Font Licence 1.1",
            )
            InfoRow(
                "Onest",
                sub = "The Onest Project Authors \u00b7 SIL Open Font Licence 1.1",
            )
            InfoRow(
                "Big Shoulders",
                sub = "The Big Shoulders Project Authors \u00b7 SIL Open Font Licence 1.1",
                divider = false,
            )
        }
        Spacer(Modifier.height(Space.s2))
        Text(
            "Licences ship with the source, in app/licenses.",
            style = Cue.type.micro, color = Cue.colors.dim,
        )

        SectionLabel("Artwork")
        Text(
            // Still has to be two facts and not one: the drawn picture is what every title
            // starts with, and a poster only ever sits on top of it.
            "Drawn by the app. A poster sits on top when one exists.",
            style = Cue.type.body, color = Cue.colors.dim,
        )

        SectionLabel("Where the titles come from")
        Panel {
            InfoRow(
                "AniList",
                sub = "Anime: names, episodes, airing dates.",
            )
            InfoRow(
                "TMDB",
                sub = "Films, series and cartoons.",
                divider = false,
            )
        }
        Spacer(Modifier.height(Space.s2))
        // TMDB's terms require both their logo and this exact sentence wherever their API
        // is used. It is not a courtesy line and must not be shortened or reworded.
        Image(
            painter = painterResource(R.drawable.tmdb_logo),
            contentDescription = "The Movie Database",
            modifier = Modifier.height(16.dp),
        )
        Spacer(Modifier.height(Space.s1))
        Text(
            "This product uses the TMDB API but is not endorsed or certified by TMDB.",
            style = Cue.type.micro, color = Cue.colors.dim,
        )
    }
}
