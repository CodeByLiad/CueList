package com.jinatra.cuelist.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jinatra.cuelist.ui.theme.CueAccent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cuelist")

/**
 * Everything CueList keeps, kept on this phone.
 *
 * The phone is the source of truth. A backup can exist on a server you sign in to, but it is a
 * copy of this, never the other way round, and the app is entirely usable having never signed
 * in. The library is stored as one JSON blob because it is small, written rarely and read
 * whole; a database would be machinery for a problem this does not have.
 *
 * The sync bookkeeping lives here too: the session, and the two marks that tell [Sync] what
 * this phone last sent and last saw. They are kept beside the library on purpose, so a restore
 * or an erase cannot leave one without the other.
 */
class CueStore(context: Context) {

    private val store = context.applicationContext.dataStore

    private val json = Json {
        ignoreUnknownKeys = true   // so a newer build can be opened by an older one
        encodeDefaults = true
    }

    val library: Flow<Library> = store.data.map { prefs ->
        val raw = prefs[KEY_LIBRARY]
        // Absent is a fresh install and blank is Erase everything. Both are an empty library:
        // what somebody has not added yet and what they have deliberately thrown away should
        // look the same, and neither should be filled in on their behalf.
        if (raw.isNullOrBlank()) Library()
        else runCatching { json.decodeFromString<Library>(raw) }.getOrElse { Library() }
    }

    val settings: Flow<Settings> = store.data.map { prefs ->
        Settings(
            accent = CueAccent.byName(prefs[KEY_ACCENT]),
            dark = prefs[KEY_DARK] ?: true,
            followSystem = prefs[KEY_FOLLOW] ?: false,
            reminders = prefs[KEY_REMINDERS] ?: true,
            hideSpoilers = prefs[KEY_SPOILERS] ?: false,
            tintFromRoad = prefs[KEY_TINT] ?: true,
            showPosters = prefs[KEY_POSTERS] ?: true,
        )
    }

    suspend fun save(library: Library) {
        store.edit { it[KEY_LIBRARY] = json.encodeToString(library) }
    }

    /**
     * Read, change and write as one step.
     *
     * Every other write starts from the library as Compose last handed it to a screen, which
     * is right for a tap: nothing else is writing. It is wrong for a sweep that writes while
     * its own earlier writes are still settling, because the second write starts from a
     * snapshot taken before the first one landed and quietly undoes it. An import of eight
     * titles came out as an empty list exactly that way: the first batch merged into a
     * library that did not have them yet, and saved that over the top.
     *
     * Reading inside the transaction is what makes that impossible rather than unlikely.
     */
    suspend fun change(f: (Library) -> Library) {
        store.edit { prefs ->
            val raw = prefs[KEY_LIBRARY]
            val now = if (raw.isNullOrBlank()) Library()
            else runCatching { json.decodeFromString<Library>(raw) }.getOrElse { Library() }
            prefs[KEY_LIBRARY] = json.encodeToString(f(now))
        }
    }

    suspend fun eraseLibrary() {
        store.edit { it[KEY_LIBRARY] = "" }
    }

    /**
     * Whether the three intro screens have been seen.
     *
     * Kept apart from [Settings] because it is not a preference anybody sets: it is a fact
     * about this install, written once and never offered in the interface.
     */
    val onboarded: Flow<Boolean> = store.data.map { it[KEY_ONBOARDED] ?: false }

    suspend fun setOnboarded() = store.edit { it[KEY_ONBOARDED] = true }

    suspend fun setAccent(accent: CueAccent) =
        store.edit { it[KEY_ACCENT] = accent.name }

    suspend fun setDark(dark: Boolean) =
        store.edit { it[KEY_DARK] = dark; it[KEY_FOLLOW] = false }

    suspend fun setFollowSystem(follow: Boolean) =
        store.edit { it[KEY_FOLLOW] = follow }

    suspend fun setReminders(on: Boolean) = store.edit { it[KEY_REMINDERS] = on }
    suspend fun setHideSpoilers(on: Boolean) = store.edit { it[KEY_SPOILERS] = on }
    suspend fun setTintFromRoad(on: Boolean) = store.edit { it[KEY_TINT] = on }
    suspend fun setShowPosters(on: Boolean) = store.edit { it[KEY_POSTERS] = on }

    // ------------------------------------------------------------------ sync

    val sync: Flow<SyncMarks> = store.data.map { prefs ->
        SyncMarks(
            session = prefs[KEY_SESSION]?.let {
                runCatching { json.decodeFromString<Cloud.Session>(it) }.getOrNull()
            },
            lastPushed = prefs[KEY_PUSHED],
            lastSeenStamp = prefs[KEY_SEEN],
            lastSyncedAt = prefs[KEY_SYNCED_AT],
        )
    }

    suspend fun setSession(session: Cloud.Session?) = store.edit { prefs ->
        if (session == null) {
            // Signing out drops the marks as well. Keeping them would make the next sign-in,
            // possibly to a different account, compare against another account's history.
            prefs.remove(KEY_SESSION); prefs.remove(KEY_PUSHED)
            prefs.remove(KEY_SEEN); prefs.remove(KEY_SYNCED_AT)
        } else {
            prefs[KEY_SESSION] = json.encodeToString(session)
        }
    }

    suspend fun setMarks(pushed: String, seen: String?, at: Long) = store.edit { prefs ->
        prefs[KEY_PUSHED] = pushed
        if (seen != null) prefs[KEY_SEEN] = seen
        prefs[KEY_SYNCED_AT] = at
    }

    /** What Export writes. Plain JSON, readable, and the same shape Import takes. */
    fun exportJson(library: Library): String = Json { prettyPrint = true }.encodeToString(library)

    companion object {
        private val KEY_LIBRARY = stringPreferencesKey("library")
        private val KEY_ACCENT = stringPreferencesKey("accent")
        private val KEY_DARK = booleanPreferencesKey("dark")
        private val KEY_FOLLOW = booleanPreferencesKey("follow_system")
        private val KEY_REMINDERS = booleanPreferencesKey("reminders")
        private val KEY_SPOILERS = booleanPreferencesKey("hide_spoilers")
        private val KEY_TINT = booleanPreferencesKey("tint_from_road")
        private val KEY_POSTERS = booleanPreferencesKey("show_posters")
        private val KEY_ONBOARDED = booleanPreferencesKey("onboarded")
        private val KEY_SESSION = stringPreferencesKey("sync_session")
        private val KEY_PUSHED = stringPreferencesKey("sync_pushed")
        private val KEY_SEEN = stringPreferencesKey("sync_seen")
        private val KEY_SYNCED_AT = longPreferencesKey("sync_at")
    }
}

data class Settings(
    val accent: CueAccent = CueAccent.Default,
    val dark: Boolean = true,
    val followSystem: Boolean = false,
    val reminders: Boolean = true,
    val hideSpoilers: Boolean = false,
    val tintFromRoad: Boolean = true,
    /**
     * Whether a title may fetch its poster.
     *
     * On, because a tracker of things you watch should show them. Off is a real choice and
     * not a degraded one: the painted artwork every title carries is what the app was built
     * around, and with this off nothing is ever asked of AniList or TMDB for a picture.
     */
    val showPosters: Boolean = true,
)

/** The sync bookkeeping, kept beside the library it describes. */
data class SyncMarks(
    val session: Cloud.Session? = null,
    /** The fingerprint this phone last successfully pushed. */
    val lastPushed: String? = null,
    /** The server's updated_at as this phone last saw it. */
    val lastSeenStamp: String? = null,
    /** Epoch millis of the last successful sync, for the line in Settings. */
    val lastSyncedAt: Long? = null,
)
