package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.SidebarEdge
import com.example.data.model.TurboProfileMode
import com.example.data.repository.TurboPreferencesRepository
import com.example.ui.GameTurboUiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TurboEmerald
import com.example.ui.theme.turboAccent
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuningScreen(
    state: GameTurboUiState,
    onSelectMode: (TurboProfileMode) -> Unit,
    onTogglePerformanceMode: () -> Unit,
    onSetTargetFpsLock: (Int) -> Unit,
    onSetDndEnabled: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onSetMediaVolume: (Int) -> Unit,
    onSetSidebarEdge: (SidebarEdge) -> Unit,
    onToggleSidebarQuickApp: (String) -> Unit,
    onMoveSidebarQuickApp: (String, Int) -> Unit,
    onCleanMemory: () -> Unit,
    onUpdateGlobalSettings: ((GlobalTurboSettings) -> GlobalTurboSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val global = state.globalSettings
    val accent = MaterialTheme.turboAccent
    var showQuickAppSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Game Turbo Settings",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "FPS stability lock, background cleanup, sidebar edge, and permissions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Performance Mode & FPS Stability Target
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Speed,
                                contentDescription = null,
                                tint = if (global.performanceModeEnabled) CrimsonAlert else TurboEmerald
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Performance & FPS Stability Lock", style = MaterialTheme.typography.titleMedium)
                        }

                        // Dedicated Red Performance Boost Switch
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (global.performanceModeEnabled) CrimsonAlert.copy(alpha = 0.22f) else ObsidianSurface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (global.performanceModeEnabled) CrimsonAlert else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onTogglePerformanceMode)
                                .testTag("tuning_performance_mode_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (global.performanceModeEnabled) "Performance Mode: ON (Max Boost)" else "Performance Mode Boost",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (global.performanceModeEnabled) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Prioritizes highest FPS & stability for gaming. Battery drain and device heat will increase while enabled.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (global.performanceModeEnabled) Color(0xFFFFB3BE) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Switch(
                                    checked = global.performanceModeEnabled,
                                    onCheckedChange = { onTogglePerformanceMode() },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = CrimsonAlert,
                                        checkedBorderColor = CrimsonAlert
                                    ),
                                    modifier = Modifier.testTag("tuning_performance_mode_switch")
                                )
                            }
                        }

                        TurboProfileMode.entries.forEach { mode ->
                            val selected = global.activeMode == mode
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) accent.copy(alpha = 0.14f) else ObsidianSurface,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectMode(mode) }
                                    .testTag("tuning_preset_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mode.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = mode.tagline,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Active preset",
                                            tint = accent
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Display Refresh & Frame Rate Target",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val options = (listOf(0) + state.telemetry.supportedRefreshRates).distinct()
                            options.forEach { fps ->
                                FilterChip(
                                    selected = global.targetFpsLock == fps,
                                    onClick = { onSetTargetFpsLock(fps) },
                                    label = { Text(if (fps == 0) "Auto" else "$fps FPS") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Memory & Cache Cleaner Card
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.CleaningServices, contentDescription = null, tint = TurboEmerald)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Memory & Cache Cleanup", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = state.lastCleanResult?.let {
                                            "Last run: ${it.freedRamMb} MB freed • ${it.clearedCacheKb} KB cache"
                                        } ?: "Trims background processes & clears app cache",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onCleanMemory,
                                enabled = !state.isCleaningMemory,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_clean_now_button")
                            ) {
                                Text(if (state.isCleaningMemory) "..." else "Clean")
                            }
                        }

                        SettingToggleRow(
                            icon = Icons.Default.Tune,
                            title = "Auto-Clean When Game Launches",
                            subtitle = "Automatically trims background processes before game starts",
                            checked = global.autoCleanOnGameLaunch,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(autoCleanOnGameLaunch = checked) }
                            },
                            testTag = "auto_clean_switch"
                        )
                    }
                }
            }

            // Sidebar & Detection Behavior
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ViewSidebar, contentDescription = null, tint = accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Sidebar & Launch Behavior", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Thin Edge Bar Position", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SidebarEdge.entries.forEach { edge ->
                                    FilterChip(
                                        selected = global.sidebarEdge == edge,
                                        onClick = { onSetSidebarEdge(edge) },
                                        label = { Text(if (edge == SidebarEdge.LEFT) "Left" else "Right") },
                                        modifier = Modifier.testTag("edge_${edge.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        SettingToggleRow(
                            icon = Icons.Default.OpenInNew,
                            title = "Mini-Window Sidebar Apps",
                            subtitle = "Launch sidebar apps in a compact floating window while gaming",
                            checked = global.miniWindowLaunchEnabled,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(miniWindowLaunchEnabled = checked) }
                            },
                            testTag = "mini_window_launch_switch"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Apps, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Sidebar Quick-Launch Apps", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${state.sidebarQuickApps.size} / ${TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS} apps pinned to sidebar rail",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showQuickAppSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("customize_quick_apps_button")
                            ) {
                                Text("Customize")
                            }
                        }

                        SettingToggleRow(
                            icon = Icons.Default.GraphicEq,
                            title = "Engine Rev & Turbo Launch Sound",
                            subtitle = "Plays muscle-car / superbike exhaust roar when Game Turbo activates",
                            checked = global.launchSoundEnabled,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(launchSoundEnabled = checked) }
                            },
                            testTag = "launch_sound_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.Radar,
                            title = "Auto-Detect External Game Launches",
                            subtitle = "Activate Gaming Mode & edge bar when a game opens from home screen",
                            checked = global.autoDetectGames,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(autoDetectGames = checked) }
                            },
                            testTag = "auto_detect_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.ScreenLockPortrait,
                            title = "Keep Cockpit Screen Awake",
                            subtitle = "Applies FLAG_KEEP_SCREEN_ON while monitoring",
                            checked = global.keepScreenOnInApp,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(keepScreenOnInApp = checked) }
                            },
                            testTag = "keep_awake_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.BrightnessHigh,
                            title = "Cockpit Brightness Override",
                            subtitle = "Locks in-app display brightness level",
                            checked = global.useWindowBrightnessOverride,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(useWindowBrightnessOverride = checked) }
                            },
                            testTag = "brightness_override_switch"
                        )

                        if (global.useWindowBrightnessOverride) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Brightness Level", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "${(global.windowBrightness * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent
                                    )
                                }
                                Slider(
                                    value = global.windowBrightness,
                                    onValueChange = { level ->
                                        onUpdateGlobalSettings { it.copy(windowBrightness = level) }
                                    },
                                    valueRange = 0.1f..1.0f
                                )
                            }
                        }

                        SettingToggleRow(
                            icon = Icons.Default.Vibration,
                            title = "Haptic Launch Feedback",
                            subtitle = "Tactile confirmation on Turbo Launch",
                            checked = global.hapticOnLaunch,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(hapticOnLaunch = checked) }
                            },
                            testTag = "haptic_launch_switch"
                        )
                    }
                }
            }

            // System Media Audio & Focus DND
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.DoNotDisturbOn,
                                    contentDescription = null,
                                    tint = if (state.dndCurrentlyActive) TurboEmerald else accent
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Focus Mode (Do Not Disturb)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (state.dndAccessGranted) {
                                            if (state.dndCurrentlyActive) "Active — non-priority alerts silenced"
                                            else "Ready — toggle to silence alerts"
                                        } else {
                                            "Requires DND policy access"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (state.dndAccessGranted) MaterialTheme.colorScheme.onSurfaceVariant else AmberAlert
                                    )
                                }
                            }
                            if (state.dndAccessGranted) {
                                Switch(
                                    checked = state.dndCurrentlyActive,
                                    onCheckedChange = onSetDndEnabled,
                                    modifier = Modifier.testTag("dnd_toggle_switch")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (state.mediaVolumePercent == 0) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    tint = TurboEmerald
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("System Media Volume", style = MaterialTheme.typography.titleMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${state.mediaVolumePercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                                IconButton(
                                    onClick = { onSetMediaVolume(if (state.mediaVolumePercent == 0) 70 else 0) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (state.mediaVolumePercent == 0) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                        contentDescription = "Toggle mute"
                                    )
                                }
                            }
                        }
                        Slider(
                            value = state.mediaVolumePercent.toFloat(),
                            onValueChange = { onSetMediaVolume(it.roundToInt()) },
                            valueRange = 0f..100f
                        )
                    }
                }
            }

            // Unified Permissions Hub
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("System Permissions", style = MaterialTheme.typography.titleMedium)
                        PermissionActionRow(
                            icon = Icons.Default.Radar,
                            title = "Usage Access (App Detection)",
                            granted = state.usageAccessGranted,
                            onAction = onOpenUsageAccess
                        )
                        PermissionActionRow(
                            icon = Icons.Default.Layers,
                            title = "Display Over Other Apps (Sidebar)",
                            granted = state.overlayPermissionGranted,
                            onAction = onOpenOverlaySettings
                        )
                        PermissionActionRow(
                            icon = Icons.Default.DoNotDisturbOn,
                            title = "Do Not Disturb Policy Access",
                            granted = state.dndAccessGranted,
                            onAction = onOpenDndSettings
                        )
                        PermissionActionRow(
                            icon = Icons.Default.Mic,
                            title = "Microphone (Voice Changer & Recording)",
                            granted = state.micPermissionGranted,
                            onAction = onRequestMicPermission
                        )
                    }
                }
            }
        }
    }

    if (showQuickAppSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickAppSheet = false },
            containerColor = ObsidianSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Sidebar Quick Apps (${state.sidebarQuickApps.size} / ${TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS})",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Select up to 20 apps to display in the vertical scrollable edge sidebar for mini-window launch.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val pinnedOrder = state.sidebarQuickApps
                    val orderedApps = state.allLaunchableApps.sortedWith(
                        compareBy<com.example.data.model.InstalledAppInfo> { app ->
                            val idx = pinnedOrder.indexOf(app.packageName)
                            if (idx >= 0) idx else Int.MAX_VALUE
                        }.thenBy { it.label.lowercase() }
                    )
                    items(orderedApps, key = { it.packageName }) { app ->
                        val isAdded = app.packageName in state.sidebarQuickApps
                        val limitReached = state.sidebarQuickApps.size >= TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (isAdded) accent.copy(alpha = 0.14f) else ObsidianSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = isAdded || !limitReached) {
                                    onToggleSidebarQuickApp(app.packageName)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconAvatar(drawable = app.icon, contentDescription = app.label)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAdded) {
                                    IconButton(
                                        onClick = { onMoveSidebarQuickApp(app.packageName, -1) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = accent)
                                    }
                                    IconButton(
                                        onClick = { onMoveSidebarQuickApp(app.packageName, +1) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = accent)
                                    }
                                }
                                Checkbox(
                                    checked = isAdded,
                                    enabled = isAdded || !limitReached,
                                    onCheckedChange = { onToggleSidebarQuickApp(app.packageName) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = if (granted) TurboEmerald else AmberAlert, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Check, contentDescription = "Granted", tint = TurboEmerald, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Granted", style = MaterialTheme.typography.labelSmall, color = TurboEmerald)
            }
        } else {
            Button(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Grant", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.turboAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
