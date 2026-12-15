package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ArenaStats
import com.example.data.model.GameProfile
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.TurboProfileMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.turboDataStore: DataStore<Preferences> by preferencesDataStore(name = "game_turbo_prefs")

class TurboPreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val PINNED_PACKAGES = stringSetPreferencesKey("pinned_packages")
        val GAME_PROFILES_JSON = stringPreferencesKey("game_profiles_json")
        val GLOBAL_SETTINGS_JSON = stringPreferencesKey("global_settings_json")
        val ARENA_STATS_JSON = stringPreferencesKey("arena_stats_json")
    }

    val pinnedPackagesFlow: Flow<Set<String>> = context.turboDataStore.data.map { prefs ->
        prefs[Keys.PINNED_PACKAGES] ?: emptySet()
    }

    val gameProfilesFlow: Flow<Map<String, GameProfile>> = context.turboDataStore.data.map { prefs ->
        val raw = prefs[Keys.GAME_PROFILES_JSON] ?: return@map emptyMap()
        runCatching { json.decodeFromString<Map<String, GameProfile>>(raw) }.getOrDefault(emptyMap())
    }

    val globalSettingsFlow: Flow<GlobalTurboSettings> = context.turboDataStore.data.map { prefs ->
        val raw = prefs[Keys.GLOBAL_SETTINGS_JSON] ?: return@map GlobalTurboSettings()
        runCatching { json.decodeFromString<GlobalTurboSettings>(raw) }.getOrDefault(GlobalTurboSettings())
    }

    val arenaStatsFlow: Flow<ArenaStats> = context.turboDataStore.data.map { prefs ->
        val raw = prefs[Keys.ARENA_STATS_JSON] ?: return@map ArenaStats()
        runCatching { json.decodeFromString<ArenaStats>(raw) }.getOrDefault(ArenaStats())
    }

    suspend fun setAppPinned(packageName: String, pinned: Boolean) {
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (pinned) {
                current.add(packageName)
            } else {
                current.remove(packageName)
            }
            prefs[Keys.PINNED_PACKAGES] = current

            if (pinned) {
                val profiles = decodeProfiles(prefs[Keys.GAME_PROFILES_JSON]).toMutableMap()
                if (!profiles.containsKey(packageName)) {
                    profiles[packageName] = GameProfile(packageName = packageName)
                    prefs[Keys.GAME_PROFILES_JSON] = json.encodeToString(profiles)
                }
            }
        }
    }

    suspend fun ensureDefaultGamesPinned(gamePackageNames: List<String>) {
        if (gamePackageNames.isEmpty()) return
        context.turboDataStore.edit { prefs ->
            val existing = prefs[Keys.PINNED_PACKAGES]
            if (existing == null) {
                prefs[Keys.PINNED_PACKAGES] = gamePackageNames.toSet()
                val profiles = gamePackageNames.associateWith { pkg ->
                    GameProfile(
                        packageName = pkg,
                        profileMode = TurboProfileMode.ESPORTS,
                        enableDndOnLaunch = true,
                        mediaVolumePercent = 80,
                        keepScreenOn = true
                    )
                }
                prefs[Keys.GAME_PROFILES_JSON] = json.encodeToString(profiles)
            }
        }
    }

    suspend fun saveGameProfile(profile: GameProfile) {
        context.turboDataStore.edit { prefs ->
            val profiles = decodeProfiles(prefs[Keys.GAME_PROFILES_JSON]).toMutableMap()
            profiles[profile.packageName] = profile
            prefs[Keys.GAME_PROFILES_JSON] = json.encodeToString(profiles)
        }
    }

    suspend fun recordGameLaunch(packageName: String) {
        context.turboDataStore.edit { prefs ->
            val profiles = decodeProfiles(prefs[Keys.GAME_PROFILES_JSON]).toMutableMap()
            val current = profiles[packageName] ?: GameProfile(packageName = packageName)
            profiles[packageName] = current.copy(
                lastLaunchedMillis = System.currentTimeMillis(),
                launchCount = current.launchCount + 1
            )
            prefs[Keys.GAME_PROFILES_JSON] = json.encodeToString(profiles)
        }
    }

    suspend fun updateGlobalSettings(transform: (GlobalTurboSettings) -> GlobalTurboSettings) {
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.GLOBAL_SETTINGS_JSON]?.let {
                runCatching { json.decodeFromString<GlobalTurboSettings>(it) }.getOrNull()
            } ?: GlobalTurboSettings()
            prefs[Keys.GLOBAL_SETTINGS_JSON] = json.encodeToString(transform(current))
        }
    }

    suspend fun recordReactionAttempt(reactionMs: Int) {
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.ARENA_STATS_JSON]?.let {
                runCatching { json.decodeFromString<ArenaStats>(it) }.getOrNull()
            } ?: ArenaStats()
            val updatedRecent = (listOf(reactionMs) + current.recentReactionMs).take(5)
            val updatedBest = current.bestReactionMs?.let { minOf(it, reactionMs) } ?: reactionMs
            prefs[Keys.ARENA_STATS_JSON] = json.encodeToString(
                current.copy(
                    bestReactionMs = updatedBest,
                    recentReactionMs = updatedRecent
                )
            )
        }
    }

    suspend fun updatePeakTouchHz(hz: Int) {
        if (hz <= 0) return
        context.turboDataStore.edit { prefs ->
            val current = prefs[Keys.ARENA_STATS_JSON]?.let {
                runCatching { json.decodeFromString<ArenaStats>(it) }.getOrNull()
            } ?: ArenaStats()
            if (hz > current.peakTouchHz) {
                prefs[Keys.ARENA_STATS_JSON] = json.encodeToString(
                    current.copy(peakTouchHz = hz)
                )
            }
        }
    }

    suspend fun clearArenaStats() {
        context.turboDataStore.edit { prefs ->
            prefs[Keys.ARENA_STATS_JSON] = json.encodeToString(ArenaStats())
        }
    }

    private fun decodeProfiles(raw: String?): Map<String, GameProfile> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, GameProfile>>(raw) }.getOrDefault(emptyMap())
    }
}
