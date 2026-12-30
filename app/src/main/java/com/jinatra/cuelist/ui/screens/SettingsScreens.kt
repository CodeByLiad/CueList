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
        sub = "Counted from what you have marked. Hours are the one estimate here.",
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
        SectionLabel("Month by month, since you started here")
        if (stats.months.isEmpty()) {
            Panel { InfoRow("Nothing yet", sub = "Months fill in as you mark episodes.", divider = false) }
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
                InfoRow(
                    "Nothing set",
                    sub = "Open a title and say where you watch it.",
                    divider = false,
                )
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
                "Tint the app with what is next",
                sub = "The road paints the whole screen in the colour of the title it is on",
                checked = settings.tintFromRoad,
                onCheck = onTint,
            )
            ToggleRow(
                "Show posters",
                sub = "Fetches the artwork for titles that came from AniList or TMDB. " +
                    "Off, every title keeps its painting and nothing is fetched",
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
                "Keep spoilers covered",
                sub = "Hide episode titles until you have watched them",
                checked = settings.hideSpoilers,
                onCheck = onSpoilers,
            )
            NavRow(
                if (checkBusy) "Checking\u2026" else "Check for new episodes",
                // The note replaces the explanation once there is something to report, so the
                // answer appears where the question was asked rather than somewhere else.
                sub = checkNote
                    ?: "Asks AniList and TMDB what has aired since, for the titles they gave you",
                divider = false,
            ) { if (!checkBusy) onCheckEpisodes() }
        }

        SectionLabel("Your data")
        Panel {
            NavRow(
                if (copied) "Copied to the clipboard" else "Export",
                sub = "${library.titles.size} titles as JSON, copied for you to paste anywhere",
            ) {
                clipboard.setText(AnnotatedString(exportJson()))
                copied = true
            }
            NavRow("Paste a list", sub = "Add titles from a list you already keep", onClick = onImport)
            NavRow(
                "Backup",
                sub = if (syncEmail != null) {
                    "Signed in as $syncEmail"
                } else {
                    "Off. Sign in to keep a copy you can get back."
                },
                onClick = onSync,
            )
            NavRow(
                "Erase everything",
                sub = "Deletes every title and every mark on this phone",
                divider = false,
            ) { confirmErase = true }
        }

        SectionLabel("About")
        Panel {
            InfoRow(
                "No analytics, ever",
                sub = "Nothing about what you watch is counted, profiled or sold",
            )
            NavRow("About CueList", sub = "Version, licence, and who the titles come from", divider = false, onClick = onAbout)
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
                    "This deletes all ${library.titles.size} titles, every episode you have " +
                        "marked and every rating. It cannot be undone, and the titles CueList " +
                        "started you with do not come back.",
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
        Text(
            "Colours the buttons, the chips and whatever is chosen. The road keeps each " +
                "title's own colour, so the two never fight over the same pixel.",
            style = Cue.type.body, color = Cue.colors.dim,
        )
        Spacer(Modifier.height(Space.s2))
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
                sub = "Switch with the system light and dark setting",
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
                sub = "There is no account by default and the app works fully without one. " +
                    "Turning on Backup copies your list to one server you sign in to, and " +
                    "you can delete that copy from inside the app.",
            )
            // Two different truths, and the app must not tell the wrong one. A build with
            // its own TMDB key talks to TMDB directly. A published build has no key, so its
            // film searches pass through CueList's own server, which can therefore see the
            // words — a real difference to anyone deciding whether to type a title in.
            if (Lookup.tmdbViaProxy) {
                InfoRow(
                    "Searching asks AniList, and TMDB through our server",
                    sub = "Only the words you type in the search box are sent, and only " +
                        "while you are typing them. Anime goes straight to AniList. Films " +
                        "and series go to CueList's own server, which holds the TMDB key " +
                        "and passes the words on \u2014 so that server sees what you " +
                        "searched for. It is not stored, and it is never joined to your " +
                        "list, what you have watched, or who you are.",
                )
            } else {
                InfoRow(
                    "Searching asks AniList and TMDB",
                    sub = "Only the words you type in the search box are sent, and only " +
                        "while you are typing them. Neither service is told what is on " +
                        "your list, what you have watched, or who you are.",
                )
            }
            InfoRow(
                "Posters come from those two",
                sub = "A poster is fetched once from the service the title came from and " +
                    "then kept on this phone. Turn \u201cShow posters\u201d off in Settings " +
                    "and nothing is ever fetched.",
            )
            InfoRow(
                "No analytics, signed in or not",
                sub = "No advertising network, no crash reporter, no third party. " +
                    "Nothing is counted about you and nothing is profiled",
                divider = false,
            )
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
            "Both licences ship with the source, in app/licenses.",
            style = Cue.type.micro, color = Cue.colors.dim,
        )

        SectionLabel("Artwork")
        Text(
            // This used to end "Nothing is downloaded", which stopped being true the day
            // posters arrived. The drawn picture is still what every title starts with and
            // what it falls back to, so the sentence says that instead of claiming more.
            "Every title's picture is drawn by the app from three colours and one " +
                "composition. A title that came from AniList or TMDB can show that " +
                "service's poster on top, once, if you leave \u201cShow posters\u201d on; " +
                "the drawn one is underneath it and is what you see without it.",
            style = Cue.type.body, color = Cue.colors.dim,
        )

        SectionLabel("Where the titles come from")
        Panel {
            InfoRow(
                "AniList",
                sub = "Anime: names, episode counts and airing dates. " +
                    "Used through their public API, which asks for no key.",
            )
            InfoRow(
                "TMDB",
                sub = "Films, series and cartoons: names, synopses, posters and dates.",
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
