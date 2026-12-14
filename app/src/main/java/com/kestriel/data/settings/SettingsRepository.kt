package com.kestriel.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("kestriel_settings")

data class AppSettings(
    val theme: String = "dark",
    val cobaltUrl: String = "",
    val cobaltKey: String = "",
    val destination: String = "library",
    val sortKey: String = "added",
    val sortDir: String = "desc",
    val filter: String = "all",
    val volume: Float = 1f,
    val muted: Boolean = false,
    val rate: Float = 1f,
    val repeat: String = "off",
    val shuffle: Boolean = false,
    /** Newest-first page URLs, capped. */
    val browserHistory: List<String> = emptyList(),
    val browserBookmarks: List<String> = emptyList(),
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val cobaltUrl = stringPreferencesKey("cobalt_url")
        val destination = stringPreferencesKey("destination")
        val sortKey = stringPreferencesKey("sort_key")
        val sortDir = stringPreferencesKey("sort_dir")
        val filter = stringPreferencesKey("filter")
        val volume = floatPreferencesKey("volume")
        val muted = booleanPreferencesKey("muted")
        val rate = floatPreferencesKey("rate")
        val repeat = stringPreferencesKey("repeat")
        val shuffle = booleanPreferencesKey("shuffle")
        val browserHistory = stringPreferencesKey("browser_history")
        val browserBookmarks = stringPreferencesKey("browser_bookmarks")
    }

    private val secrets by lazy {
        val master = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "kestriel_secrets",
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private fun readCobaltKey(): String = secrets.getString("cobalt_key", "") ?: ""

    private fun writeCobaltKey(value: String) {
        secrets.edit().putString("cobalt_key", value).apply()
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        // One-time migrate plaintext key out of DataStore if present.
        val legacyKey = p[stringPreferencesKey("cobalt_key")]
        if (!legacyKey.isNullOrEmpty() && readCobaltKey().isEmpty()) {
            writeCobaltKey(legacyKey)
        }
        AppSettings(
            theme = p[Keys.theme] ?: "dark",
            cobaltUrl = p[Keys.cobaltUrl] ?: "",
            cobaltKey = readCobaltKey().ifEmpty { legacyKey.orEmpty() },
            destination = p[Keys.destination] ?: "library",
            sortKey = p[Keys.sortKey] ?: "added",
            sortDir = p[Keys.sortDir] ?: "desc",
            filter = p[Keys.filter] ?: "all",
            volume = p[Keys.volume] ?: 1f,
            muted = p[Keys.muted] ?: false,
            rate = p[Keys.rate] ?: 1f,
            repeat = p[Keys.repeat] ?: "off",
            shuffle = p[Keys.shuffle] ?: false,
            browserHistory = parseHistory(p[Keys.browserHistory]),
            browserBookmarks = parseHistory(p[Keys.browserBookmarks]),
        )
    }

    suspend fun patch(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                theme = prefs[Keys.theme] ?: "dark",
                cobaltUrl = prefs[Keys.cobaltUrl] ?: "",
                cobaltKey = readCobaltKey(),
                destination = prefs[Keys.destination] ?: "library",
                sortKey = prefs[Keys.sortKey] ?: "added",
                sortDir = prefs[Keys.sortDir] ?: "desc",
                filter = prefs[Keys.filter] ?: "all",
                volume = prefs[Keys.volume] ?: 1f,
                muted = prefs[Keys.muted] ?: false,
                rate = prefs[Keys.rate] ?: 1f,
                repeat = prefs[Keys.repeat] ?: "off",
                shuffle = prefs[Keys.shuffle] ?: false,
                browserHistory = parseHistory(prefs[Keys.browserHistory]),
                browserBookmarks = parseHistory(prefs[Keys.browserBookmarks]),
            )
            val next = transform(current)
            prefs[Keys.theme] = next.theme
            prefs[Keys.cobaltUrl] = next.cobaltUrl
            // Key only in EncryptedSharedPreferences; strip any legacy plaintext key.
            prefs.remove(stringPreferencesKey("cobalt_key"))
            writeCobaltKey(next.cobaltKey)
            prefs[Keys.destination] = next.destination
            prefs[Keys.sortKey] = next.sortKey
            prefs[Keys.sortDir] = next.sortDir
            prefs[Keys.filter] = next.filter
            prefs[Keys.volume] = next.volume
            prefs[Keys.muted] = next.muted
            prefs[Keys.rate] = next.rate
            prefs[Keys.repeat] = next.repeat
            prefs[Keys.shuffle] = next.shuffle
            prefs[Keys.browserHistory] = next.browserHistory.take(30).joinToString("\n")
            prefs[Keys.browserBookmarks] = next.browserBookmarks.take(50).joinToString("\n")
        }
    }


    private fun parseHistory(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    suspend fun toggleBrowserBookmark(url: String) {
        val clean = url.trim()
        if (clean.isEmpty() || clean == "about:blank") return
        patch { cur ->
            val has = clean in cur.browserBookmarks
            val next = if (has) cur.browserBookmarks.filter { it != clean }
            else listOf(clean) + cur.browserBookmarks
            cur.copy(browserBookmarks = next.take(50))
        }
    }

    suspend fun pushBrowserHistory(url: String) {
        val clean = url.trim()
        if (clean.isEmpty() || clean == "about:blank") return
        patch { cur ->
            val next = listOf(clean) + cur.browserHistory.filter { it != clean }
            cur.copy(browserHistory = next.take(30))
        }
    }
}
