package com.example.data.model

import android.graphics.drawable.Drawable
import kotlinx.serialization.Serializable

enum class TurboProfileMode(
    val title: String,
    val tagline: String,
    val defaultDnd: Boolean,
    val defaultVolumePercent: Int,
    val defaultKeepAwake: Boolean,
    val defaultBrightnessBoost: Float,
    val preferredFps: Int
) {
    ESPORTS(
        title = "Esports",
        tagline = "Max stable FPS target, Focus DND, 85% media audio",
        defaultDnd = true,
        defaultVolumePercent = 85,
        defaultKeepAwake = true,
        defaultBrightnessBoost = 0.85f,
        preferredFps = 120
    ),
    BALANCED(
        title = "Balanced",
        tagline = "Stable frame pacing, balanced thermal & audio",
        defaultDnd = false,
        defaultVolumePercent = 65,
        defaultKeepAwake = true,
        defaultBrightnessBoost = 0.65f,
        preferredFps = 60
    ),
    ENDURANCE(
        title = "Endurance",
        tagline = "60 FPS thermal lock & lower power draw",
        defaultDnd = false,
        defaultVolumePercent = 45,
        defaultKeepAwake = false,
        defaultBrightnessBoost = 0.45f,
        preferredFps = 60
    )
}

@Serializable
enum class SidebarEdge {
    LEFT,
    RIGHT
}

@Serializable
enum class RecordingResolution(
    val label: String,
    val shortSidePx: Int,
    val recommendedBitrateMbps: Int
) {
    SD_480P("480p Fast", 480, 3),
    HD_720P("720p Balanced", 720, 6),
    FHD_1080P("1080p Crisp", 1080, 10)
}

@Serializable
enum class RecordingAudioSource(val label: String) {
    NONE("Silent (No Audio)"),
    INTERNAL("Game / Internal Audio"),
    MIC("Mic Only"),
    INTERNAL_AND_MIC("Internal + Mic")
}

@Serializable
enum class VoicePreset(val label: String, val badge: String) {
    ORIGINAL("Original", "OFF"),
    CHILD("Kid / Child", "KID"),
    LITTLE_GIRL("Little Girl", "GIRL"),
    FEMALE("Female", "WOMAN"),
    MALE("Deep Man", "MAN"),
    ELDER("Elder Voice", "OLD"),
    ROBOT("Cyber Robot", "BOT")
}

@Serializable
data class RecordingSettings(
    val autoDetectStable: Boolean = true,
    val resolution: RecordingResolution = RecordingResolution.HD_720P,
    val fps: Int = 30,
    val bitrateMbps: Int = 6,
    val audioSource: RecordingAudioSource = RecordingAudioSource.INTERNAL
)

data class HardwareRecordingProfile(
    val recommendedResolution: RecordingResolution,
    val maxSafeResolution: RecordingResolution,
    val recommendedFps: Int,
    val maxSafeFps: Int,
    val recommendedBitrateMbps: Int,
    val deviceTierLabel: String,
    val reason: String
)

data class RecordingFileItem(
    val id: Long,
    val displayName: String,
    val uriString: String,
    val sizeMb: Float,
    val durationSec: Int,
    val dateAddedSec: Long
)

data class RecordingStatus(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val isMicMuted: Boolean = false,
    val elapsedSeconds: Int = 0,
    val activeResolutionLabel: String = "",
    val activeFps: Int = 0,
    val activeAudioSource: RecordingAudioSource = RecordingAudioSource.NONE,
    val lastSavedMessage: String? = null
)

data class CleanMemoryResult(
    val freedRamMb: Long,
    val clearedCacheKb: Long,
    val trimmedPackagesCount: Int,
    val timestampMillis: Long
)

@Serializable
data class GameProfile(
    val packageName: String,
    val profileMode: TurboProfileMode = TurboProfileMode.BALANCED,
    val enableDndOnLaunch: Boolean = false,
    val mediaVolumePercent: Int = 70,
    val keepScreenOn: Boolean = true,
    val targetFps: Int = 0,
    val lastLaunchedMillis: Long = 0L,
    val launchCount: Int = 0
)

@Serializable
data class GlobalTurboSettings(
    val activeMode: TurboProfileMode = TurboProfileMode.BALANCED,
    val performanceModeEnabled: Boolean = false,
    val keepScreenOnInApp: Boolean = true,
    val useWindowBrightnessOverride: Boolean = false,
    val windowBrightness: Float = 0.75f,
    val hapticOnLaunch: Boolean = true,
    val launchSoundEnabled: Boolean = true,
    val autoApplyProfileOnLaunch: Boolean = true,
    val autoDetectGames: Boolean = true,
    val sidebarEdge: SidebarEdge = SidebarEdge.LEFT,
    val targetFpsLock: Int = 0,
    val autoCleanOnGameLaunch: Boolean = false,
    val miniWindowLaunchEnabled: Boolean = true,
    val voicePreset: VoicePreset = VoicePreset.ORIGINAL
)

data class TurboSessionStatus(
    val serviceRunning: Boolean = false,
    val previewOverlayActive: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val detectedPackageName: String? = null,
    val detectedAppLabel: String? = null,
    val turboActivated: Boolean = false,
    val activatedAtMillis: Long? = null
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isGameCategory: Boolean,
    val icon: Drawable?
)

enum class ThermalSeverity {
    NOMINAL,
    ELEVATED,
    HIGH,
    CRITICAL,
    UNAVAILABLE
}

data class DeviceTelemetry(
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val ramAvailableMb: Long = 0L,
    val isLowMemory: Boolean = false,
    val batteryPercent: Int = 0,
    val batteryTempCelsius: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val chargingSource: String = "Battery",
    val batteryHealth: String = "Good",
    val thermalStatusLabel: String = "Checking...",
    val thermalSeverity: ThermalSeverity = ThermalSeverity.UNAVAILABLE,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val networkType: String = "Checking...",
    val downstreamMbps: Int = 0,
    val upstreamMbps: Int = 0,
    val displayRefreshHz: Int = 60,
    val supportedRefreshRates: List<Int> = listOf(60),
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val socAbi: String = android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
) {
    val ramUsageFraction: Float
        get() = if (ramTotalMb > 0L) (ramUsedMb.toFloat() / ramTotalMb.toFloat()).coerceIn(0f, 1f) else 0f

    val storageUsageFraction: Float
        get() = if (storageTotalGb > 0f) (storageUsedGb / storageTotalGb).coerceIn(0f, 1f) else 0f
}

sealed interface PingProbeState {
    data object Idle : PingProbeState
    data object Measuring : PingProbeState
    data class Success(
        val targetLabel: String,
        val rttMs: Int,
        val timestampMillis: Long
    ) : PingProbeState
    data class Unavailable(val reason: String) : PingProbeState
}
