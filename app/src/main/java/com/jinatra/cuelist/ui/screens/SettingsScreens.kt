package com.jinatra.cuelist.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.R
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Settings
import com.jinatra.cuelist.data.Stats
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

/* --------------------------------------------------------------- your year */

/**
 * The year, as a shape rather than a table.
 *
 * What was here before was five grey boxes down the screen: four identical number tiles and two
 * panels of rows. Every figure was the same size, so nothing was the headline, and twelve months
 * were twelve lines of text when the only thing anyone wants from them is which way the year
 * went. So the counted total takes the road's own voice -- the one that makes the home screen
 * readable across a room, used once here because this screen has no road of its own -- and the
 * months become a row of bars you read in a glance.
 */
@Composable
fun StatsScreen(library: Library, today: LocalDate, onBack: () -> Unit) {
    val stats = remember(library, today) { library.stats(today) }
    val tint = Cue.colors.accent

    Screen(heading = "Your year", onBack = onBack) {
        Spacer(Modifier.height(Space.s3))
        YearPlate(today.year, stats, tint)

        // The totals above count every episode marked seen, however it got there. A month can
        // only hold what was ticked in the app, so the two will not agree for a list brought in
        // with progress already on it. The label says which is which.
        SectionLabel("Month by month")
        if (stats.months.isEmpty()) {
            EmptyNote("Nothing ticked off yet.", tight = true)
        } else {
            MonthBars(stats.months, tint)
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
 * The headline. One figure at the road's size, with its unit beside it in two lines, exactly as
 * a stop on the road is built -- this screen is the same app, so it should sound like it.
 *
 * The big number is whichever of the two was actually counted: someone who only watches films
 * should not be met with a giant zero over the word "episodes".
 */
@Composable
private fun YearPlate(year: Int, stats: Stats, tint: Color) {
    val onEpisodes = stats.episodes > 0 || stats.films == 0
    val count = if (onEpisodes) stats.episodes else stats.films
    val unit = if (onEpisodes) "episodes\nwatched" else "films\nwatched"
    // OnTint is the road's ink, and the road wears artwork colours, which are dark by
    // construction. An accent fill is a different surface: Graphite is near-white in dark mode,
    // so white on it is unreadable. onAccent is the ink measured against each accent, and
    // because the worst of those pairs is 4.54:1 it is used at full strength -- dimming a
    // secondary label with alpha would put it under the body floor. The tiers here are carried
    // by size and weight instead.
    val ink = Cue.colors.onAccent
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(tint)
            .padding(Space.s3),
    ) {
        Text("$year", style = Cue.type.micro, color = ink)
        Spacer(Modifier.height(Space.s2))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$count", style = Cue.type.road, color = ink)
            Spacer(Modifier.width(Space.s2))
            Text(unit, style = Cue.type.roadUnit, color = ink)
        }
        Spacer(Modifier.height(Space.s3))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s4)) {
            Figure(
                if (onEpisodes) "${stats.films}" else "${stats.episodes}",
                if (onEpisodes) "films" else "episodes",
                ink,
            )
            // The one figure here that is not counted, so it says so rather than looking exact.
            Figure("${stats.hours}", "hours, roughly", ink)
            Figure("${stats.wishlist}", "on the wishlist", ink)
        }
    }
}

@Composable
private fun Figure(number: String, label: String, ink: Color) {
    Column {
        Text(number, style = Cue.type.display, color = ink)
        Spacer(Modifier.height(Space.fine))
        Text(label, style = Cue.type.micro, color = ink)
    }
}

/** Every month of the year, so the gaps are part of the shape rather than missing rows. */
@Composable
private fun MonthBars(months: List<Pair<String, Int>>, tint: Color) {
    val counted = months.toMap()
    val all = Library.MONTH_NAMES.map { it to (counted[it] ?: 0) }
    val peak = all.maxOf { it.second }.coerceAtLeast(1)
    val best = all.maxByOrNull { it.second }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.fine),
        verticalAlignment = Alignment.Bottom,
    ) {
        all.forEach { (name, n) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        // A month with nothing in it keeps a hairline, so the baseline runs the
                        // width of the year and an empty month reads as empty rather than absent.
                        .height((CHART * (n / peak.toFloat())).coerceAtLeast(Size.hairline))
                        .clip(RoundedCornerShape(Radius.xs))
                        .background(if (n > 0) tint else Cue.colors.hairline),
                )
                Spacer(Modifier.height(Space.s1))
                Text(
                    name.take(1),
                    style = Cue.type.micro,
                    color = Cue.colors.dim,
                    maxLines = 1,
                )
            }
        }
    }
    // Only worth saying once there is a year to compare across. "Most in December, 1" under a
    // chart with one bar in it tells nobody anything they cannot already see.
    if (best != null && months.size > 1) {
        Spacer(Modifier.height(Space.s1))
        Text(
            "Most in ${best.first}, ${best.second}.",
            style = Cue.type.micro,
            color = Cue.colors.dim,
        )
    }
}

/** A ranked row with its share drawn under it, instead of a panel of numbers. */
@Composable
private fun ServiceBar(name: String, count: Int, share: Float, tint: Color) {
    Column(Modifier.fillMaxWidth().padding(bottom = Space.s2)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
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

/** As tall as the chart gets. Six units of the grid, so the bars sit on it like everything else. */
private val CHART = 48.dp * 2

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
            NavRow("Erase everything", divider = false) { confirmErase = true }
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
