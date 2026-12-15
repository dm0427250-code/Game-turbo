package com.example.data.model

import android.graphics.drawable.Drawable
import kotlinx.serialization.Serializable

enum class TurboProfileMode(
    val title: String,
    val tagline: String,
    val defaultDnd: Boolean,
    val defaultVolumePercent: Int,
    val defaultKeepAwake: Boolean,
    val defaultBrightnessBoost: Float
) {
    ESPORTS(
        title = "Esports",
        tagline = "Focus DND on, 85% media audio, max screen awake",
        defaultDnd = true,
        defaultVolumePercent = 85,
        defaultKeepAwake = true,
        defaultBrightnessBoost = 0.85f
    ),
    BALANCED(
        title = "Balanced",
        tagline = "Standard audio, adaptive screen awake, clean alerts",
        defaultDnd = false,
        defaultVolumePercent = 65,
        defaultKeepAwake = true,
        defaultBrightnessBoost = 0.65f
    ),
    ENDURANCE(
        title = "Endurance",
        tagline = "Lower brightness & audio for longer battery sessions",
        defaultDnd = false,
        defaultVolumePercent = 45,
        defaultKeepAwake = false,
        defaultBrightnessBoost = 0.45f
    )
}

@Serializable
data class GameProfile(
    val packageName: String,
    val profileMode: TurboProfileMode = TurboProfileMode.BALANCED,
    val enableDndOnLaunch: Boolean = false,
    val mediaVolumePercent: Int = 70,
    val keepScreenOn: Boolean = true,
    val lastLaunchedMillis: Long = 0L,
    val launchCount: Int = 0
)

@Serializable
data class GlobalTurboSettings(
    val activeMode: TurboProfileMode = TurboProfileMode.BALANCED,
    val keepScreenOnInApp: Boolean = true,
    val useWindowBrightnessOverride: Boolean = false,
    val windowBrightness: Float = 0.75f,
    val hapticOnLaunch: Boolean = true,
    val autoApplyProfileOnLaunch: Boolean = true
)

@Serializable
data class ArenaStats(
    val bestReactionMs: Int? = null,
    val recentReactionMs: List<Int> = emptyList(),
    val peakTouchHz: Int = 0
) {
    val averageReactionMs: Int?
        get() = if (recentReactionMs.isEmpty()) null else recentReactionMs.average().toInt()
}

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
