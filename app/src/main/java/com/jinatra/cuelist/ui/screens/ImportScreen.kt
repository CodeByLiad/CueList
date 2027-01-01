package com.jinatra.cuelist.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.Imports
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.data.Watch
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.ButtonTone
import com.jinatra.cuelist.ui.components.Field
import com.jinatra.cuelist.ui.components.InfoRow
import com.jinatra.cuelist.ui.components.Panel
import com.jinatra.cuelist.ui.components.Screen
import com.jinatra.cuelist.ui.components.SectionLabel
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bringing in a list you already keep somewhere else.
 *
 * This used to be a paste box and nothing else, with a comment saying a file picker and a
 * parser per service would be the honest version. It is now that version for the two services
 * people actually export from. Everything is still read on this phone: the file is opened,
 * parsed in memory and closed, and nothing about it is sent anywhere.
 */
@Composable
fun ImportScreen(
    library: Library,
    onBack: () -> Unit,
    onAdd: (List<Title>, List<Watch>) -> Unit,
) {
    // Two sources, never mixed. A file's contents deliberately do not land in the paste box:
    // a MyAnimeList export is a thousand lines of XML, and putting it in a text field pushed
    // every other thing on this screen — including the button — off the bottom of it.
    var pasted by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf<String?>(null) }
    var fileName by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            // A MyAnimeList export of a long list is a few hundred kilobytes of XML, so it is
            // read off the main thread even though it is quick.
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                }.getOrNull()
            }
            val shown = withContext(Dispatchers.IO) { displayName(context, uri) }
            if (read.isNullOrBlank()) {
                problem = "That file is empty, or could not be read."
            } else {
                problem = null
                fileName = shown
                loaded = read
            }
        }
    }

    val text = loaded ?: pasted
    val parsed = remember(text) { Imports.parse(text) }
    val existing = remember(library) { library.titles.map { it.name.lowercase() }.toSet() }
    // Two rows of the same export can name the same title; the second is as much a duplicate
    // as one already on your list.
    val fresh = remember(parsed, existing) {
        val seen = existing.toMutableSet()
        parsed.items.filter { seen.add(it.name.lowercase()) }
    }

    Screen(
        heading = "Bring a list you keep",
        sub = "Read on this phone, never uploaded.",
        onBack = onBack,
    ) {
        Spacer(Modifier.height(Space.s3))

        if (loaded == null) {
            BigButton("Choose a file", tone = ButtonTone.Ghost) {
                problem = null
                // MyAnimeList hands you XML, IMDb hands you CSV, and some file providers
                // report neither type properly, so plain text and the catch-all are in too.
                pick.launch(
                    arrayOf(
                        "text/xml", "application/xml", "text/csv",
                        "text/comma-separated-values", "text/plain", "*/*",
                    ),
                )
            }
            if (problem != null) {
                Spacer(Modifier.height(Space.s1))
                Text(problem!!, style = Cue.type.micro, color = Cue.colors.error)
            }

            SectionLabel("Or paste it here")
            Field(
                label = "Your list",
                value = pasted,
                onValue = { pasted = it },
                hint = "Severance\nFrieren\nDune: Part Two",
                singleLine = false,
                minHeight = 160.dp,
                imeAction = ImeAction.Default,
            )
        } else {
            Panel {
                InfoRow(
                    fileName ?: "The file you chose",
                    divider = false,
                )
            }
            Spacer(Modifier.height(Space.s2))
            BigButton("Choose a different file", tone = ButtonTone.Ghost) {
                loaded = null; fileName = null; problem = null
            }
        }

        SectionLabel("What will be added")
        Text(summary(parsed, fresh.size), style = Cue.type.body, color = Cue.colors.dim)
        if (parsed.skipped > 0) {
            Spacer(Modifier.height(Space.s1))
            Text(
                if (parsed.skipped == 1) "1 row skipped." else "${parsed.skipped} rows skipped.",
                style = Cue.type.micro, color = Cue.colors.dim,
            )
        }

        Spacer(Modifier.height(Space.s3))
        BigButton(
            if (fresh.size == 1) "Add 1 title" else "Add ${fresh.size} titles",
            enabled = fresh.isNotEmpty(),
        ) {
            val taken = library.titles.map { it.id }.toMutableSet()
            val note = "Brought in from ${parsed.format.label}"
            val made = fresh.map { incoming ->
                val t = incoming.toTitle(taken, note)
                taken += t.id
                t to incoming.watchedOn
            }
            // The days come through with the titles, so a Letterboxd diary arrives as a
            // diary rather than as a list of films you apparently watched all at once today.
            onAdd(
                made.map { it.first },
                made.mapNotNull { (t, day) -> day?.let { Watch(t.id, it, 1) } },
            )
        }
    }
}

/** What the screen says it found, in the words of whatever it turned out to be. */
private fun summary(parsed: Imports.Parsed, fresh: Int): String {
    val found = parsed.items.size
    return when {
        found == 0 -> "Nothing yet."
        fresh == 0 -> "All $found are already on your list."
        fresh == found && parsed.format == Imports.Format.Lines -> "$found titles, all new."
        fresh == found -> "$found titles from ${parsed.format.label}, all new."
        else -> "$fresh new from ${parsed.format.label}, ${found - fresh} already on your list."
    }
}

/**
 * The name the user would recognise, not the one the provider stores it under.
 *
 * A document URI's last path segment is something like "document:1000000049". Asking the
 * provider for its display name is the only way to get "animelist.xml" back, and a file picker
 * that cannot tell you which file you picked is one you cannot check.
 */
private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
}.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
