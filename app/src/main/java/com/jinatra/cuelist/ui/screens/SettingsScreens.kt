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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.R
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Settings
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
import com.jinatra.cuelist.ui.theme.Space
import java.time.LocalDate

/* --------------------------------------------------------------- your year */

@Composable
fun StatsScreen(library: Library, today: LocalDate, onBack: () -> Unit) {
    val stats = remember(library, today) { library.stats(today) }

    Screen(
        heading = "Your year",
        sub = "Hours are an estimate.",
        onBack = onBack,
    ) {
        Spacer(Modifier.height(Space.s3))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
            NumberTile("${stats.episodes}", "episodes watched", Modifier.weight(1f))
            NumberTile("${stats.films}", "films watched", Modifier.weight(1f))
        }
        Spacer(Modifier.height(Space.s1))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
            NumberTile("${stats.wishlist}", "on your wishlist", Modifier.weight(1f))
            NumberTile("${stats.hours} h", "roughly, in front of them", Modifier.weight(1f))
        }

        // The totals above count every episode marked seen, however it got there. A month can
        // only hold what was ticked in the app, so the two will not agree for a list brought in
        // with progress already on it. The label says which is which.
        SectionLabel("Month by month")
        if (stats.months.isEmpty()) {
            Panel { InfoRow("Nothing yet", divider = false) }
        } else {
            Panel {
                stats.months.forEachIndexed { i, (month, n) ->
                    InfoRow(
                        month,
                        value = if (n == 1) "1 episode" else "$n episodes",
                        divider = i < stats.months.lastIndex,
                    )
                }
            }
        }

        SectionLabel("Where you watched them")
        if (stats.services.isEmpty()) {
            Panel {
                InfoRow("Nothing set", sub = "Set it on a title.", divider = false)
            }
        } else {
            Panel {
                stats.services.forEachIndexed { i, (service, n) ->
                    InfoRow(service, value = "$n", divider = i < stats.services.lastIndex)
                }
            }
        }
    }
}

@Composable
private fun NumberTile(number: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(Radius.lg))
            .background(Cue.colors.bg2)
            .padding(Space.s2),
    ) {
        Text(number, style = Cue.type.display, color = Cue.colors.fg)
        Spacer(Modifier.height(Space.fine))
        Text(label, style = Cue.type.micro, color = Cue.colors.dim)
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
