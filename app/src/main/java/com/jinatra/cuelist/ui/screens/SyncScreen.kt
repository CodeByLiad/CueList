package com.jinatra.cuelist.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.InfoRow
import com.jinatra.cuelist.ui.components.NavRow
import com.jinatra.cuelist.ui.components.Panel
import com.jinatra.cuelist.ui.components.Screen
import com.jinatra.cuelist.ui.components.SectionLabel
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Space

/**
 * What the user sees of backup once they are signed in, which is as little as the job allows.
 *
 * Signing in itself is not here any more: it is a sheet that rises from whichever button was
 * pressed, so nobody is taken to a screen to answer one question. This screen says the only
 * three things worth knowing afterwards -- which account, when it last synced, and the button
 * to do it now -- and everything that can destroy something asks first.
 */

/** Everything the screen needs to draw itself, decided by the caller. */
data class SyncUi(
    val configured: Boolean,
    val email: String?,
    val lastSynced: String?,
    val busy: Boolean = false,
    val message: String? = null,
    val failed: Boolean = false,
)

@Composable
fun SyncScreen(
    ui: SyncUi,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteBackup: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Screen(
        heading = "Backup",
        sub = "A copy of your list, so a lost phone is not a lost list.",
        onBack = onBack,
    ) {
        if (!ui.configured) {
            SectionLabel("Not in this build")
            Panel {
                InfoRow(
                    "No server is configured",
                    sub = "This build was made without a backup server, so there is nothing " +
                        "to sign in to. Everything still works; it just stays on this phone.",
                    divider = false,
                )
            }
            return@Screen
        }

        if (ui.email == null) {
            SignedOut(onSignIn)
        } else {
            SignedIn(
                ui = ui,
                onSyncNow = onSyncNow,
                onSignOut = onSignOut,
                onDelete = { confirmDelete = true },
            )
        }

        if (ui.message != null) {
            Spacer(Modifier.height(Space.s2))
            Text(
                ui.message,
                style = Cue.type.micro,
                color = if (ui.failed) Cue.colors.error else Cue.colors.dim,
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Cue.colors.bg2,
            title = { Text("Delete the backup?", style = Cue.type.h2, color = Cue.colors.fg) },
            text = {
                Text(
                    "This removes the copy on the server. The list on this phone is not " +
                        "touched, and it cannot be undone.",
                    style = Cue.type.body,
                    color = Cue.colors.dim,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDeleteBackup() }) {
                    Text("Delete it", style = Cue.type.h3, color = Cue.colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Keep it", style = Cue.type.h3, color = Cue.colors.fg)
                }
            },
        )
    }
}

@Composable
private fun SignedOut(onSignIn: () -> Unit) {
    // Reachable only if a session ends while this screen is open. The sheet does the asking,
    // here as everywhere else, so there is one sign-in form in the app and not two.
    SectionLabel("Not signed in")
    Panel {
        InfoRow(
            "There is no copy on a server",
            sub = "Your list is on this phone and nowhere else. Signing in makes a copy you " +
                "can get back.",
            divider = false,
        )
    }
    Spacer(Modifier.height(Space.s3))
    BigButton("Sign in or sign up", onClick = onSignIn)
}

@Composable
private fun SignedIn(
    ui: SyncUi,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onDelete: () -> Unit,
) {
    SectionLabel("Signed in")
    Panel {
        InfoRow("Account", value = ui.email)
        InfoRow(
            "Last synced",
            value = ui.lastSynced ?: "Not yet",
            divider = false,
        )
    }

    Spacer(Modifier.height(Space.s3))
    BigButton(
        text = if (ui.busy) "Syncing…" else "Sync now",
        enabled = !ui.busy,
        onClick = onSyncNow,
    )

    Spacer(Modifier.height(Space.s4))
    SectionLabel("If two phones disagree")
    Panel {
        InfoRow(
            "The newer one wins",
            sub = "CueList keeps one copy, not a merge. If you marked episodes on two phones " +
                "while both were offline, the phone that syncs second is asked before " +
                "anything is replaced.",
            divider = false,
        )
    }

    Spacer(Modifier.height(Space.s4))
    SectionLabel("Ending it")
    Panel {
        NavRow(
            "Sign out",
            sub = "Leaves the list on this phone and the copy on the server",
            onClick = onSignOut,
        )
        NavRow(
            "Delete the backup",
            sub = "Removes the copy on the server and signs out",
            divider = false,
            onClick = onDelete,
        )
    }
}
