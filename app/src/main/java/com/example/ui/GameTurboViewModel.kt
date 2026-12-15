package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ArenaStats
import com.example.data.model.DeviceTelemetry
import com.example.data.model.GameProfile
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.InstalledAppInfo
import com.example.data.model.PingProbeState
import com.example.data.model.TurboProfileMode
import com.example.data.repository.TurboPreferencesRepository
import com.example.data.system.SystemControlManager
import com.example.data.system.SystemTelemetryMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PinnedGameItem(
    val app: InstalledAppInfo,
    val profile: GameProfile
)

data class GameTurboUiState(
    val isLoadingApps: Boolean = true,
    val allLaunchableApps: List<InstalledAppInfo> = emptyList(),
    val pinnedGames: List<PinnedGameItem> = emptyList(),
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val pingState: PingProbeState = PingProbeState.Idle,
    val globalSettings: GlobalTurboSettings = GlobalTurboSettings(),
    val arenaStats: ArenaStats = ArenaStats(),
    val dndAccessGranted: Boolean = false,
    val dndCurrentlyActive: Boolean = false,
    val mediaVolumePercent: Int = 70
)

class GameTurboViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TurboPreferencesRepository(application)
    private val telemetryMonitor = SystemTelemetryMonitor(application)
    private val controlManager = SystemControlManager(application)

    private val installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val isLoadingApps = MutableStateFlow(true)
    private val telemetry = MutableStateFlow(telemetryMonitor.readSnapshot())
    private val pingState = MutableStateFlow<PingProbeState>(PingProbeState.Idle)
    private val systemControlState = MutableStateFlow(readSystemControlSnapshot())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val appInventoryFlow = combine(
        isLoadingApps,
        installedApps,
        repository.pinnedPackagesFlow,
        repository.gameProfilesFlow
    ) { loading, apps, pinnedPackages, profiles ->
        val pinnedItems = apps
            .filter { it.packageName in pinnedPackages }
            .map { app ->
                val profile = profiles[app.packageName] ?: GameProfile(packageName = app.packageName)
                PinnedGameItem(app = app, profile = profile)
            }
            .sortedWith(
                compareByDescending<PinnedGameItem> { it.profile.lastLaunchedMillis }
                    .thenBy { it.app.label.lowercase() }
            )
        Triple(loading, apps, pinnedItems)
    }

    val uiState: StateFlow<GameTurboUiState> = combine(
        appInventoryFlow,
        telemetry,
        pingState,
        repository.globalSettingsFlow,
        repository.arenaStatsFlow,
        systemControlState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val inventory = values[0] as Triple<Boolean, List<InstalledAppInfo>, List<PinnedGameItem>>
        val deviceTelemetry = values[1] as DeviceTelemetry
        val ping = values[2] as PingProbeState
        val global = values[3] as GlobalTurboSettings
        val arena = values[4] as ArenaStats
        val sysState = values[5] as SystemControlSnapshot

        GameTurboUiState(
            isLoadingApps = inventory.first,
            allLaunchableApps = inventory.second,
            pinnedGames = inventory.third,
            telemetry = deviceTelemetry,
            pingState = ping,
            globalSettings = global,
            arenaStats = arena,
            dndAccessGranted = sysState.dndGranted,
            dndCurrentlyActive = sysState.dndActive,
            mediaVolumePercent = sysState.mediaVolumePercent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GameTurboUiState()
    )

    init {
        refreshInstalledApps()
        startTelemetryPolling()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            isLoadingApps.value = true
            val apps = telemetryMonitor.loadLaunchableApps()
            installedApps.value = apps
            val detectedGames = apps.filter { it.isGameCategory }.map { it.packageName }
            repository.ensureDefaultGamesPinned(detectedGames)
            isLoadingApps.value = false
        }
    }

    fun refreshSystemControlState() {
        systemControlState.value = readSystemControlSnapshot()
        telemetry.value = telemetryMonitor.readSnapshot()
    }

    private fun startTelemetryPolling() {
        viewModelScope.launch {
            while (isActive) {
                telemetry.value = telemetryMonitor.readSnapshot()
                systemControlState.value = readSystemControlSnapshot()
                delay(1500L)
            }
        }
    }

    private fun readSystemControlSnapshot(): SystemControlSnapshot {
        return SystemControlSnapshot(
            dndGranted = controlManager.isDndAccessGranted(),
            dndActive = controlManager.isDndEnabled(),
            mediaVolumePercent = controlManager.getMediaVolumePercent()
        )
    }

    fun togglePinApp(packageName: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.setAppPinned(packageName, pinned)
        }
    }

    fun saveGameProfile(profile: GameProfile) {
        viewModelScope.launch {
            repository.saveGameProfile(profile)
            _events.tryEmit("Saved profile for ${profile.profileMode.title} mode")
        }
    }

    fun launchGameWithTurbo(item: PinnedGameItem) {
        viewModelScope.launch {
            val global = uiState.value.globalSettings
            val profile = item.profile
            var appliedNotes = mutableListOf<String>()

            if (global.autoApplyProfileOnLaunch) {
                controlManager.setMediaVolumePercent(profile.mediaVolumePercent)
                appliedNotes.add("Audio ${profile.mediaVolumePercent}%")

                if (profile.enableDndOnLaunch) {
                    if (controlManager.isDndAccessGranted()) {
                        controlManager.setDndEnabled(true)
                        appliedNotes.add("Focus DND On")
                    } else {
                        appliedNotes.add("DND skipped (permission not granted)")
                    }
                }
            }

            repository.recordGameLaunch(item.app.packageName)
            systemControlState.value = readSystemControlSnapshot()

            val launched = controlManager.launchInstalledApp(item.app.packageName)
            if (launched) {
                val summary = if (appliedNotes.isEmpty()) "" else " (${appliedNotes.joinToString(", ")})"
                _events.tryEmit("Launched ${item.app.label}$summary")
            } else {
                _events.tryEmit("Unable to launch ${item.app.label}")
            }
        }
    }

    fun selectGlobalMode(mode: TurboProfileMode) {
        viewModelScope.launch {
            repository.updateGlobalSettings { current ->
                current.copy(
                    activeMode = mode,
                    keepScreenOnInApp = mode.defaultKeepAwake,
                    windowBrightness = mode.defaultBrightnessBoost
                )
            }
            controlManager.setMediaVolumePercent(mode.defaultVolumePercent)
            if (controlManager.isDndAccessGranted()) {
                controlManager.setDndEnabled(mode.defaultDnd)
            }
            systemControlState.value = readSystemControlSnapshot()
            _events.tryEmit("${mode.title} preset applied")
        }
    }

    fun setDndEnabled(enabled: Boolean) {
        if (!controlManager.isDndAccessGranted()) {
            controlManager.openDndAccessSettings()
            return
        }
        controlManager.setDndEnabled(enabled)
        systemControlState.value = readSystemControlSnapshot()
    }

    fun openDndAccessSettings() {
        controlManager.openDndAccessSettings()
    }

    fun setMediaVolumePercent(percent: Int) {
        controlManager.setMediaVolumePercent(percent)
        systemControlState.value = readSystemControlSnapshot()
    }

    fun updateGlobalSettings(transform: (GlobalTurboSettings) -> GlobalTurboSettings) {
        viewModelScope.launch {
            repository.updateGlobalSettings(transform)
        }
    }

    fun measurePing() {
        viewModelScope.launch {
            pingState.value = PingProbeState.Measuring
            telemetry.value = telemetryMonitor.readSnapshot()
            pingState.value = telemetryMonitor.measureTcpPing()
        }
    }

    fun recordReactionAttempt(reactionMs: Int) {
        viewModelScope.launch {
            repository.recordReactionAttempt(reactionMs)
        }
    }

    fun updatePeakTouchHz(hz: Int) {
        viewModelScope.launch {
            repository.updatePeakTouchHz(hz)
        }
    }

    fun clearArenaStats() {
        viewModelScope.launch {
            repository.clearArenaStats()
            _events.tryEmit("Arena records cleared")
        }
    }

    private data class SystemControlSnapshot(
        val dndGranted: Boolean,
        val dndActive: Boolean,
        val mediaVolumePercent: Int
    )
}
