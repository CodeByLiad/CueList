package com.jinatra.cuelist.data

import android.os.Build
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * One sync: refresh the token if it is tired, ask the server what it has, do what [Sync] says.
 *
 * The caller passes the library in and gets an [Outcome] back; this never writes to the store
 * itself. That keeps the one place that can overwrite somebody's list in the open, where the
 * screen that calls it decides whether a Replaced outcome is allowed to land.
 */
class SyncRunner(private val store: CueStore) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    sealed interface Outcome {
        /** Both sides already agreed. */
        data class Already(val session: Cloud.Session, val stamp: String?) : Outcome

        /** This phone's list is now the server's. */
        data class Pushed(val session: Cloud.Session, val stamp: String?) : Outcome

        /** The server's list is newer; here it is. The caller saves it. */
        data class Replaced(
            val session: Cloud.Session,
            val library: Library,
            val stamp: String,
            /** True when this phone also had unsent edits, which this discards. */
            val lostLocalEdits: Boolean,
        ) : Outcome

        /** Nothing happened and here is why, in words worth showing someone. */
        data class Failed(val reason: String, val signedOut: Boolean = false) : Outcome
    }

    suspend fun run(library: Library, marks: SyncMarks, force: Boolean = false): Outcome {
        val held = marks.session ?: return Outcome.Failed("Not signed in", signedOut = true)

        val session = if (held.stale(System.currentTimeMillis() / 1000)) {
            Cloud.refresh(held).getOrElse {
                // A refresh token the server will not take is not a network problem: the
                // session is over and the user has to sign in again.
                return Outcome.Failed("Signed out. Sign in again to sync.", signedOut = true)
            }
        } else {
            held
        }

        val remote = Cloud.fetch(session).getOrElse { return Outcome.Failed(reason(it)) }

        val here = Sync.fingerprint(library)
        val move = if (force && remote != null) {
            Sync.Move.Push
        } else {
            Sync.decide(here, marks.lastPushed, remote?.updatedAt, marks.lastSeenStamp)
        }

        return when (move) {
            Sync.Move.Nothing -> Outcome.Already(session, remote?.updatedAt)

            Sync.Move.Push, Sync.Move.Conflict -> {
                if (move == Sync.Move.Conflict && !force) {
                    // Both sides moved. The caller asks before anything is overwritten.
                    val taken = pull(session, remote!!) ?: return Outcome.Failed("Unreadable backup")
                    return Outcome.Replaced(session, taken, remote.updatedAt, lostLocalEdits = true)
                }
                Cloud.push(session, json.encodeToString(library), device())
                    .getOrElse { return Outcome.Failed(reason(it)) }
                // Read the stamp the server wrote rather than guessing it: the trigger sets
                // updated_at, and a guess here would make the next sync see a phantom change.
                val after = Cloud.fetch(session).getOrNull()
                Outcome.Pushed(session, after?.updatedAt)
            }

            Sync.Move.Pull -> {
                val taken = pull(session, remote!!) ?: return Outcome.Failed("Unreadable backup")
                Outcome.Replaced(session, taken, remote.updatedAt, lostLocalEdits = false)
            }
        }
    }

    private fun pull(session: Cloud.Session, remote: Cloud.Remote): Library? =
        runCatching { json.decodeFromString<Library>(remote.payload) }.getOrNull()

    private fun device(): String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    /** Exception messages reach the screen, so they have to read like sentences. */
    private fun reason(e: Throwable): String {
        val said = e.message?.takeIf { it.isNotBlank() } ?: "Could not reach the server"
        return when {
            said.contains("Unable to resolve host", true) ||
                said.contains("timeout", true) ||
                said.contains("timed out", true) -> "No connection"
            else -> said
        }
    }
}
