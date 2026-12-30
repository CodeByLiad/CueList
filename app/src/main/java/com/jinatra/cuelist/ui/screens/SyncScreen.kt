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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.ButtonTone
import com.jinatra.cuelist.ui.components.Disclosure
import com.jinatra.cuelist.ui.components.Field
import com.jinatra.cuelist.ui.components.InfoRow
import com.jinatra.cuelist.ui.components.NavRow
import com.jinatra.cuelist.ui.components.Panel
import com.jinatra.cuelist.ui.components.Screen
import com.jinatra.cuelist.ui.components.SectionLabel
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Space

/**
 * What the user sees of sync, which is as little as the job allows.
 *
 * Signed out, it is one sentence and an email box. There is no password anywhere, because the
 * code in the email is the proof; a password would be one more thing to lose and one more
 * thing to leak.
 *
 * Signed in, it says the only three things worth knowing: which account, when it last synced,
 * and the button to do it now. Everything that can destroy something asks first.
 */

/** Everything the screen needs to draw itself, decided by the caller. */
data class SyncUi(
    val configured: Boolean,
    val email: String?,
    val lastSynced: String?,
    val busy: Boolean = false,
    val codeSent: Boolean = false,
    val message: String? = null,
    val failed: Boolean = false,
)

@Composable
fun SyncScreen(
    ui: SyncUi,
    onBack: () -> Unit,
    onSendCode: (String) -> Unit,
    onVerify: (String) -> Unit,
    onStartOver: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteBackup: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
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
            SignedOut(
                ui = ui,
                email = email,
                code = code,
                onEmail = { email = it },
                onCode = { code = it },
                onSendCode = { onSendCode(email.trim()) },
                onVerify = { onVerify(code.trim()) },
                onStartOver = { code = ""; onStartOver() },
            )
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
private fun SignedOut(
    ui: SyncUi,
    email: String,
    code: String,
    onEmail: (String) -> Unit,
    onCode: (String) -> Unit,
    onSendCode: () -> Unit,
    onVerify: () -> Unit,
    onStartOver: () -> Unit,
) {
    // The field first. Sending a code is the only thing anybody opened this screen to do,
    // and what the server is told -- a real commitment, and worth keeping -- used to sit above
    // it in two paragraphs that pushed the email box under the keyboard.
    if (!ui.codeSent) {
        Spacer(Modifier.height(Space.s3))
        Field(
            label = "Email address",
            value = email,
            onValue = onEmail,
            hint = "you@example.com",
            help = "We send a code. There is no password to make or remember.",
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Send,
        )
        Spacer(Modifier.height(Space.s3))
        BigButton(
            text = if (ui.busy) "Sending…" else "Send me a code",
            enabled = !ui.busy && email.contains("@") && email.trim().length > 3,
            onClick = onSendCode,
        )
        Spacer(Modifier.height(Space.s4))
        Panel {
            Disclosure("What the server is told", divider = false) {
                Text(
                    // This used to end "no other server is contacted", which was true when
                    // backup was the only thing that left the phone. Searching now asks two
                    // catalogues, and in a published build the TMDB half is relayed by this
                    // same server, so the sentence has to stop implying the two never meet.
                    "Your list and your email address, and nothing else. No analytics, no " +
                        "advertising. " +
                        if (Lookup.tmdbViaProxy) {
                            "Searching is separate: anime goes straight to AniList, films " +
                                "and series are relayed by this same server, and neither is " +
                                "ever told what is on your list or who you are."
                        } else {
                            "Searching a title asks AniList and TMDB, which is separate, and " +
                                "never tells them what is on your list."
                        },
                    style = Cue.type.micro,
                    color = Cue.colors.dim,
                )
            }
        }
    } else {
        Spacer(Modifier.height(Space.s3))
        // Not "the six-digit code": which of the two things the email holds depends on the
        // project's template, and the person reading the email should not have to know that.
        Field(
            label = "Code or link from the email",
            value = code,
            onValue = onCode,
            hint = "000000, or paste the whole link",
            help = "Check $email. A code or a link, either expires in an hour.",
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Done,
        )
        Spacer(Modifier.height(Space.s3))
        BigButton(
            text = if (ui.busy) "Checking…" else "Sign in",
            enabled = !ui.busy && code.trim().length >= 6,
            onClick = onVerify,
        )
        Spacer(Modifier.height(Space.s2))
        BigButton(
            text = "Use a different address",
            tone = ButtonTone.Ghost,
            enabled = !ui.busy,
            onClick = onStartOver,
        )
    }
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
