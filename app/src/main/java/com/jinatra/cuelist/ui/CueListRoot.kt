package com.jinatra.cuelist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.ui.components.Hairline
import com.jinatra.cuelist.ui.components.NowWatchingBar
import com.jinatra.cuelist.ui.home.HomeScreen
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.CueAccent
import com.jinatra.cuelist.ui.theme.Size
import com.jinatra.cuelist.ui.theme.Space

enum class Tab(val label: String) { Home("Home"), Search("Search"), Library("Library"), Stats("Stats") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CueListRoot(
    accent: CueAccent,
    dark: Boolean,
    onAccent: (CueAccent) -> Unit,
    onDark: (Boolean) -> Unit,
) {
    var library by remember { mutableStateOf(Library()) }
    var tab by remember { mutableStateOf(Tab.Home) }
    var openTitle by remember { mutableStateOf<Title?>(null) }
    var showAppearance by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()

    val next = library.nextUp()
    val progress = next?.let {
        val (done, total) = library.seasonProgress(it.title, it.episode.season)
        if (total == 0) 0f else done.toFloat() / total
    } ?: 1f

    Column(
        Modifier
            .fillMaxSize()
            .background(Cue.colors.bg0)
            .statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("CueList", style = Cue.type.micro, color = Cue.colors.dim, modifier = Modifier.weight(1f))
            IconButton(onClick = { showAppearance = true }) {
                Icon(Icons.Rounded.Palette, contentDescription = "Appearance", tint = Cue.colors.dim)
            }
        }

        Box(Modifier.weight(1f)) {
            when {
                openTitle != null -> NotBuiltYet(
                    "Title", "Seasons and episodes land in the next pass.",
                )
                tab == Tab.Home -> HomeScreen(library, onOpenTitle = { openTitle = it })
                tab == Tab.Search -> NotBuiltYet("Search", "TMDB and AniList are not wired yet.")
                tab == Tab.Library -> NotBuiltYet("Your library", "Filters and search land next.")
                else -> NotBuiltYet("Stats", "Built once there is viewing history to count.")
            }
        }

        NowWatchingBar(
            next = next,
            progress = progress,
            onMark = { next?.let { library = library.toggle(it.title, it.episode) } },
            onOpen = { next?.let { openTitle = it.title } },
        )
        NavBar(tab) { tab = it; openTitle = null }
    }

    if (showAppearance) {
        ModalBottomSheet(
            onDismissRequest = { showAppearance = false },
            sheetState = sheetState,
            containerColor = Cue.colors.bg1,
        ) {
            AppearanceSheet(accent, dark, onAccent, onDark)
        }
    }
}

@Composable
private fun NavBar(current: Tab, onSelect: (Tab) -> Unit) {
    Column {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .background(Cue.colors.bg0)
                .navigationBarsPadding(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { t ->
                val selected = t == current
                Column(
                    Modifier
                        .weight(1f)
                        .selectable(selected, role = Role.Tab) { onSelect(t) }
                        .padding(vertical = Space.s2),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Space.fine),
                ) {
                    Icon(
                        when (t) {
                            Tab.Home -> Icons.Rounded.Home
                            Tab.Search -> Icons.Rounded.Search
                            Tab.Library -> Icons.Rounded.VideoLibrary
                            Tab.Stats -> Icons.Rounded.BarChart
                        },
                        contentDescription = null,
                        tint = if (selected) Cue.colors.accent else Cue.colors.dim,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        t.label,
                        style = Cue.type.micro,
                        color = if (selected) Cue.colors.accent else Cue.colors.dim,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSheet(
    accent: CueAccent,
    dark: Boolean,
    onAccent: (CueAccent) -> Unit,
    onDark: (Boolean) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.s2)
            .padding(bottom = Space.s4),
        verticalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        Text("Appearance", style = Cue.type.h2, color = Cue.colors.fg)
        Text("Theme", style = Cue.type.micro, color = Cue.colors.dim)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
            CueAccent.entries.forEach { a ->
                val selected = a == accent
                Box(
                    Modifier
                        .size(Size.touch)
                        .selectable(selected, role = Role.RadioButton) { onAccent(a) }
                        .then(
                            // A ring in the ink colour, not a size change: the selected swatch
                            // has to be unmistakable against four others of equal weight.
                            if (selected) Modifier.border(2.dp, Cue.colors.fg, CircleShape)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(Size.mark)
                            .clip(CircleShape)
                            .background(a.accent(dark))
                    )
                }
            }
        }
        Text("Mode", style = Cue.type.micro, color = Cue.colors.dim)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
            listOf(false to "Light", true to "Dark").forEach { (value, label) ->
                val selected = value == dark
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(if (selected) Cue.colors.fg else Cue.colors.bg2)
                        .selectable(selected, role = Role.RadioButton) { onDark(value) }
                        .padding(horizontal = Space.s2, vertical = Space.s1),
                ) {
                    Text(
                        label,
                        style = Cue.type.micro,
                        color = if (selected) Cue.colors.bg0 else Cue.colors.dim,
                    )
                }
            }
        }
    }
}

/** An honest empty state, not a dead tab. */
@Composable
private fun NotBuiltYet(heading: String, detail: String) {
    Column(
        Modifier.fillMaxSize().padding(Space.s2),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(heading, style = Cue.type.h2, color = Cue.colors.fg)
        Text(detail, style = Cue.type.body, color = Cue.colors.dim)
    }
}
