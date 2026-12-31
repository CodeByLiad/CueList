package com.jinatra.cuelist.data

/**
 * When to push, when to pull, and when to leave well alone.
 *
 * Kept apart from [Cloud] and from anything Android on purpose: this is the part that can lose
 * somebody's list, so it is plain functions over plain values and the tests can reach all of
 * it. The networking is the easy half.
 *
 * The rule is last-write-wins on the server's clock, with one exception that matters: a push
 * only happens when this phone actually changed something since it last synced. Without that
 * exception, opening the app on a second device would push its older copy over a newer one
 * just by being opened.
 *
 * Last-write-wins does lose edits when two phones change the same list while both are offline.
 * That is a real limitation and the Settings screen says so rather than pretending otherwise.
 * Fixing it properly means per-title timestamps and a merge, which is a different and much
 * larger design, and is not worth building before a second device exists.
 */
object Sync {

    enum class Move {
        /** The server has nothing, or this phone has edits it has not sent. */
        Push,

        /** The server is ahead of what this phone last sent, and this phone has no new edits. */
        Pull,

        /** Both sides agree, or there is nothing to agree about. */
        Nothing,

        /**
         * Both changed since the last sync. The server wins, because something has to, and the
         * loser is this phone's unsent edits. The caller warns rather than doing it silently.
         */
        Conflict,
    }

    /**
     * @param localFingerprint a stable digest of the library on this phone right now
     * @param lastPushed the fingerprint this phone last successfully pushed, or null if never
     * @param remoteStamp the server's updated_at, or null when the server holds no row
     * @param lastSeenStamp the remote stamp this phone saw at its last sync, or null
     */
    fun decide(
        localFingerprint: String,
        lastPushed: String?,
        remoteStamp: String?,
        lastSeenStamp: String?,
    ): Move {
        val localChanged = localFingerprint != lastPushed
        val remoteChanged = remoteStamp != null && remoteStamp != lastSeenStamp

        return when {
            // Nothing up there yet. Whatever is here is the only copy, so send it.
            remoteStamp == null -> if (localFingerprint.isEmpty()) Move.Nothing else Move.Push

            // This phone has never synced and the server already has something. Take it: the
            // alternative is a fresh install's seed data overwriting a real list.
            lastPushed == null && lastSeenStamp == null -> Move.Pull

            localChanged && remoteChanged -> Move.Conflict
            localChanged -> Move.Push
            remoteChanged -> Move.Pull
            else -> Move.Nothing
        }
    }

    /**
     * A digest of what the user would notice changing.
     *
     * Not a hash of the serialised blob: that moves when a field is added to the format or a
     * list is reordered harmlessly, and every such move would look like an edit worth pushing.
     * This is built from the things a person would say had changed.
     */
    fun fingerprint(library: Library): String {
        if (library.titles.isEmpty() && library.events.isEmpty()) return ""
        val titles = library.titles.sortedBy { it.id }.joinToString("|") { t ->
            // Lists of your own are yours, so they belong here: without them, putting a
            // title on a shelf and then tapping Back up would be told there was nothing to
            // back up. Poster, synopsis, source and running time deliberately stay out --
            // those come from the services and are fetched again rather than carried. They
            // still travel in the backup itself; what they must not do is make checking for
            // new episodes look like a change worth pushing.
            "${t.id}:${t.status}:${t.seen}:${t.aired}:${t.episodes}:${t.rating}:" +
                "${t.kind}:${t.remind}:${t.where}:${t.dues.size}:" +
                t.lists.map { it.lowercase() }.sorted().joinToString(",")
        }
        val events = library.events.sortedWith(
            compareBy({ it.titleId }, { it.day }, { it.episodes })
        ).joinToString("|") { "${it.titleId}@${it.day}+${it.episodes}" }
        return "${titles}#${events}"
    }
}
