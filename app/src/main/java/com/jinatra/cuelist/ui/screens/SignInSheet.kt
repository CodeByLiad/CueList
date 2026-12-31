package com.jinatra.cuelist.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.ui.components.BigButton
import com.jinatra.cuelist.ui.components.ButtonTone
import com.jinatra.cuelist.ui.components.CueMark
import com.jinatra.cuelist.ui.components.Disclosure
import com.jinatra.cuelist.ui.components.Field
import com.jinatra.cuelist.ui.components.InfoRow
import com.jinatra.cuelist.ui.components.Panel
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Radius
import com.jinatra.cuelist.ui.theme.Space
import kotlinx.coroutines.delay

/**
 * Signing in, as a sheet over whatever you were looking at.
 *
 * It used to be a screen of its own, pushed onto the stack. That was wrong twice over: it took
 * the app away from you to ask one question, and it made signing in feel like a place you had
 * gone to rather than a thing you were doing. A sheet rises from the button you pressed, asks
 * for an address, takes the code, and goes away again leaving you where you were.
 *
 * There is no password anywhere, so the whole of it is two fields, one after the other.
 */

/** Everything the sheet needs, decided by the caller. */
data class SignInUi(
    val configured: Boolean,
    val busy: Boolean = false,
    /** The address a code went to, or null while the sheet is still asking for one. */
    val sentTo: String? = null,
    /** When it went, so the resend button can say how much longer it has to wait. */
    val sentAt: Long = 0L,
    val message: String? = null,
    val failed: Boolean = false,
)

/**
 * How long before the code can be asked for again.
 *
 * Supabase will not send a second one any sooner, so a button that looks willing before then
 * would only earn an error. Better to say plainly how long is left.
 */
const val RESEND_WAIT_SECONDS = 60

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInSheet(
    ui: SignInUi,
    onDismiss: () -> Unit,
    onSendCode: (String) -> Unit,
    onVerify: (String) -> Unit,
    onStartOver: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = Cue.colors.bg1,
        contentColor = Cue.colors.fg,
        scrimColor = Color.Black.copy(alpha = 0.64f),
        shape = RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Cue.colors.hairline) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // Before the scroll, for the same reason every screen does it: edge to edge
                // means the window never shrinks, so without this the keyboard simply covers
                // the field the sheet exists to offer.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.s3)
                .navigationBarsPadding()
                .padding(bottom = Space.s4),
        ) {
            if (!ui.configured) {
                Unavailable(onDismiss)
                return@Column
            }

            CueMark(size = 36.dp, color = Cue.colors.accent)
            Spacer(Modifier.height(Space.s2))

            if (ui.sentTo == null) {
                AskAddress(
                    busy = ui.busy,
                    email = email,
                    onEmail = { email = it },
                    onSend = { onSendCode(email.trim()) },
                )
            } else {
                AskCode(
                    ui = ui,
                    code = code,
                    onCode = { code = it },
                    onVerify = { onVerify(code.trim()) },
                    onResend = { onSendCode(ui.sentTo) },
                    onStartOver = { code = ""; onStartOver() },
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
    }
}

@Composable
private fun Unavailable(onDismiss: () -> Unit) {
    CueMark(size = 36.dp, color = Cue.colors.accent)
    Spacer(Modifier.height(Space.s2))
    Text("No server in this build", style = Cue.type.h1, color = Cue.colors.fg)
    Spacer(Modifier.height(Space.s1))
    Text(
        "This copy of CueList was built without a backup server, so there is nothing to sign " +
            "in to. Everything else works; your list just stays on this phone.",
        style = Cue.type.body,
        color = Cue.colors.dim,
    )
    Spacer(Modifier.height(Space.s3))
    BigButton("Close", tone = ButtonTone.Ghost, onClick = onDismiss)
}

@Composable
private fun AskAddress(
    busy: Boolean,
    email: String,
    onEmail: (String) -> Unit,
    onSend: () -> Unit,
) {
    Text("Sign in or sign up", style = Cue.type.h1, color = Cue.colors.fg)
    Spacer(Modifier.height(Space.s1))
    // One line. The same address signs in and signs up, which is the only thing worth
    // knowing before you type, and saying it stops anyone hunting for a Create account.
    Text(
        "One address does both. We send a code; there is no password to make.",
        style = Cue.type.body,
        color = Cue.colors.dim,
    )

    Spacer(Modifier.height(Space.s3))
    Field(
        label = "Email address",
        value = email,
        onValue = onEmail,
        hint = "you@example.com",
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Send,
    )
    Spacer(Modifier.height(Space.s3))
    BigButton(
        text = if (busy) "Sending…" else "Send me a code",
        enabled = !busy && email.contains("@") && email.trim().length > 3,
        onClick = onSend,
    )

    Spacer(Modifier.height(Space.s3))
    Panel {
        Disclosure("What the server is told", divider = false) {
            Text(
                "Your list and your email address, and nothing else. No analytics, no " +
                    "advertising. " +
                    if (Lookup.tmdbViaProxy) {
                        "Searching is separate: anime goes straight to AniList, films and " +
                            "series are relayed by this same server, and neither is ever " +
                            "told what is on your list or who you are."
                    } else {
                        "Searching a title asks AniList and TMDB, which is separate, and " +
                            "never tells them what is on your list."
                    },
                style = Cue.type.micro,
                color = Cue.colors.dim,
            )
        }
    }
}

@Composable
private fun AskCode(
    ui: SignInUi,
    code: String,
    onCode: (String) -> Unit,
    onVerify: () -> Unit,
    onResend: () -> Unit,
    onStartOver: () -> Unit,
) {
    // A clock, not a one-shot timer: the button has to count down in front of somebody who is
    // staring at it waiting for the mail to arrive, and it restarts whenever a code goes out.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ui.sentAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val left = (RESEND_WAIT_SECONDS - ((now - ui.sentAt) / 1_000).toInt()).coerceIn(0, RESEND_WAIT_SECONDS)

    Text("Check your email", style = Cue.type.h1, color = Cue.colors.fg)
    Spacer(Modifier.height(Space.s1))
    Text(
        "We sent a six-digit code to ${ui.sentTo}. It is good for an hour.",
        style = Cue.type.body,
        color = Cue.colors.dim,
    )

    Spacer(Modifier.height(Space.s3))
    Field(
        label = "The code",
        value = code,
        onValue = onCode,
        hint = "000000",
        help = "The sign-in link in the same email works too, pasted whole.",
        keyboardType = KeyboardType.Number,
        imeAction = ImeAction.Done,
    )
    Spacer(Modifier.height(Space.s3))
    BigButton(
        text = if (ui.busy) "Checking…" else "Sign in",
        enabled = !ui.busy && code.trim().length >= 6,
        onClick = onVerify,
    )
    Spacer(Modifier.height(Space.s1))
    BigButton(
        text = when {
            left > 0 -> "Send it again in ${left}s"
            ui.busy -> "Sending…"
            else -> "Send it again"
        },
        tone = ButtonTone.Ghost,
        enabled = !ui.busy && left == 0,
        onClick = onResend,
    )
    Spacer(Modifier.height(Space.s1))
    BigButton(
        text = "Use a different address",
        tone = ButtonTone.Ghost,
        enabled = !ui.busy,
        onClick = onStartOver,
    )

    Spacer(Modifier.height(Space.s3))
    Panel {
        InfoRow(
            "Nothing arrived?",
            sub = "Look in spam, and check the address above is the one you meant. A new " +
                "code can be sent a minute after the last one.",
            divider = false,
        )
    }
}
