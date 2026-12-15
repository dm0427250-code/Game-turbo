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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.TurboProfileMode
import com.example.ui.GameTurboUiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TurboEmerald
import kotlin.math.roundToInt

@Composable
fun TuningScreen(
    state: GameTurboUiState,
    onSelectMode: (TurboProfileMode) -> Unit,
    onSetDndEnabled: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onSetMediaVolume: (Int) -> Unit,
    onUpdateGlobalSettings: ((GlobalTurboSettings) -> GlobalTurboSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val global = state.globalSettings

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
                        text = "Turbo Profiles & Controls",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Real Android audio, focus, and display session controls",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Preset Profiles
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
                            Icon(Icons.Default.Tune, contentDescription = null, tint = ElectricCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("Active Performance Preset", style = MaterialTheme.typography.titleMedium)
                        }
                        TurboProfileMode.entries.forEach { mode ->
                            val selected = global.activeMode == mode
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) ElectricCyan.copy(alpha = 0.14f) else ObsidianSurface,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selected) ElectricCyan else MaterialTheme.colorScheme.outline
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
                                            color = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurface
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
                                            tint = ElectricCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Focus Mode (Do Not Disturb)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DoNotDisturbOn,
                                    contentDescription = null,
                                    tint = if (state.dndCurrentlyActive) TurboEmerald else ElectricCyan
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Focus Mode (Do Not Disturb)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (state.dndAccessGranted) {
                                            if (state.dndCurrentlyActive) "Active — non-priority alerts silenced"
                                            else "Ready — toggle to silence alerts"
                                        } else {
                                            "System DND policy access needed"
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
                        if (!state.dndAccessGranted) {
                            Button(
                                onClick = onOpenDndSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("grant_dnd_button")
                            ) {
                                Text(stringResource(R.string.action_grant_dnd))
                            }
                        }
                    }
                }
            }

            // Real Media Audio Volume Control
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                                    color = ElectricCyan
                                )
                                Spacer(Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        onSetMediaVolume(if (state.mediaVolumePercent == 0) 70 else 0)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("mute_media_button")
                                ) {
                                    Icon(
                                        imageVector = if (state.mediaVolumePercent == 0) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                        contentDescription = if (state.mediaVolumePercent == 0) "Unmute media" else "Mute media"
                                    )
                                }
                            }
                        }
                        Slider(
                            value = state.mediaVolumePercent.toFloat(),
                            onValueChange = { onSetMediaVolume(it.roundToInt()) },
                            valueRange = 0f..100f,
                            modifier = Modifier.testTag("media_volume_slider")
                        )
                    }
                }
            }

            // Screen & Launch Behavior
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
                        Text("Cockpit & Launch Behavior", style = MaterialTheme.typography.titleMedium)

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
                                        color = ElectricCyan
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

                        SettingToggleRow(
                            icon = Icons.Default.Tune,
                            title = "Auto-Apply Game Profile",
                            subtitle = "Apply saved DND & audio settings when launching a game",
                            checked = global.autoApplyProfileOnLaunch,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(autoApplyProfileOnLaunch = checked) }
                            },
                            testTag = "auto_apply_switch"
                        )
                    }
                }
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
            Icon(icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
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
