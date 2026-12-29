package com.jinatra.cuelist.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
 * There is no account, no sync and no network call here, and that is a product decision rather
 * than an unfinished one: CueList is for one person's own list. The library is stored as one
 * JSON blob because it is small, written rarely and read whole; a database would be machinery
 * for a problem this does not have.
 */
class CueStore(context: Context) {

    private val store = context.applicationContext.dataStore

    private val json = Json {
        ignoreUnknownKeys = true   // so a newer build can be opened by an older one
        encodeDefaults = true
    }

    val library: Flow<Library> = store.data.map { prefs ->
        val raw = prefs[KEY_LIBRARY]
        when {
            // Absent means a fresh install, so the seed goes in. An empty string means the
            // user chose Erase everything, and that must stay empty.
            raw == null -> Library()
            raw.isBlank() -> Library(titles = emptyList())
            else -> runCatching { json.decodeFromString<Library>(raw) }
                .getOrElse { Library() }
        }
    }

    val settings: Flow<Settings> = store.data.map { prefs ->
        Settings(
            accent = CueAccent.byName(prefs[KEY_ACCENT]),
            dark = prefs[KEY_DARK] ?: true,
            followSystem = prefs[KEY_FOLLOW] ?: false,
            reminders = prefs[KEY_REMINDERS] ?: true,
            hideSpoilers = prefs[KEY_SPOILERS] ?: false,
            tintFromRoad = prefs[KEY_TINT] ?: true,
        )
    }

    suspend fun save(library: Library) {
        store.edit { it[KEY_LIBRARY] = json.encodeToString(library) }
    }

    /** Leaves an empty string, not an absent key, so the seed does not come back. */
    suspend fun eraseLibrary() {
        store.edit { it[KEY_LIBRARY] = "" }
    }

    suspend fun setAccent(accent: CueAccent) =
        store.edit { it[KEY_ACCENT] = accent.name }

    suspend fun setDark(dark: Boolean) =
        store.edit { it[KEY_DARK] = dark; it[KEY_FOLLOW] = false }

    suspend fun setFollowSystem(follow: Boolean) =
        store.edit { it[KEY_FOLLOW] = follow }

    suspend fun setReminders(on: Boolean) = store.edit { it[KEY_REMINDERS] = on }
    suspend fun setHideSpoilers(on: Boolean) = store.edit { it[KEY_SPOILERS] = on }
    suspend fun setTintFromRoad(on: Boolean) = store.edit { it[KEY_TINT] = on }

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
    }
}

data class Settings(
    val accent: CueAccent = CueAccent.Default,
    val dark: Boolean = true,
    val followSystem: Boolean = false,
    val reminders: Boolean = true,
    val hideSpoilers: Boolean = false,
    val tintFromRoad: Boolean = true,
)
