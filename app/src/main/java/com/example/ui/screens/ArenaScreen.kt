package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.GameTurboUiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TurboEmerald
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class ReflexPhase {
    IDLE,
    ARMED,
    GO,
    TOO_EARLY,
    RESULT
}

@Composable
fun ArenaScreen(
    state: GameTurboUiState,
    onRecordReaction: (Int) -> Unit,
    onUpdatePeakTouchHz: (Int) -> Unit,
    onClearStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    var reflexPhase by remember { mutableStateOf(ReflexPhase.IDLE) }
    var goTimestampNs by remember { mutableLongStateOf(0L) }
    var lastReactionMs by remember { mutableIntStateOf(0) }
    var roundCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(reflexPhase, roundCounter) {
        if (reflexPhase == ReflexPhase.ARMED) {
            val waitMillis = Random.nextLong(1400L, 3600L)
            delay(waitMillis)
            goTimestampNs = SystemClock.elapsedRealtimeNanos()
            reflexPhase = ReflexPhase.GO
        }
    }

    val activePointers = remember { mutableStateMapOf<Long, Offset>() }
    var liveTouchHz by remember { mutableIntStateOf(0) }
    var lastTouchSampleNs by remember { mutableLongStateOf(0L) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Reflex & Touch Arena",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Real-time reaction timer & multi-touch sampling rate tester",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onClearStats,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_arena_stats_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Clear arena records",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Reaction Timer Card
            item {
                val panelColor = when (reflexPhase) {
                    ReflexPhase.IDLE -> ObsidianSurface
                    ReflexPhase.ARMED -> AmberAlert.copy(alpha = 0.22f)
                    ReflexPhase.GO -> TurboEmerald.copy(alpha = 0.28f)
                    ReflexPhase.TOO_EARLY -> CrimsonAlert.copy(alpha = 0.25f)
                    ReflexPhase.RESULT -> ElectricCyan.copy(alpha = 0.16f)
                }
                val borderColor = when (reflexPhase) {
                    ReflexPhase.IDLE -> MaterialTheme.colorScheme.outline
                    ReflexPhase.ARMED -> AmberAlert
                    ReflexPhase.GO -> TurboEmerald
                    ReflexPhase.TOO_EARLY -> CrimsonAlert
                    ReflexPhase.RESULT -> ElectricCyan
                }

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Bolt, contentDescription = null, tint = TurboEmerald)
                                Spacer(Modifier.width(8.dp))
                                Text("Reflex Reaction Trainer", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = state.arenaStats.bestReactionMs?.let { "Best: ${it}ms" } ?: "No runs yet",
                                style = MaterialTheme.typography.labelMedium,
                                color = TurboEmerald
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(panelColor)
                                .border(1.5.dp, borderColor, MaterialTheme.shapes.medium)
                                .clickable {
                                    when (reflexPhase) {
                                        ReflexPhase.IDLE,
                                        ReflexPhase.TOO_EARLY,
                                        ReflexPhase.RESULT -> {
                                            roundCounter++
                                            reflexPhase = ReflexPhase.ARMED
                                        }
                                        ReflexPhase.ARMED -> {
                                            reflexPhase = ReflexPhase.TOO_EARLY
                                        }
                                        ReflexPhase.GO -> {
                                            val deltaMs = ((SystemClock.elapsedRealtimeNanos() - goTimestampNs) / 1_000_000L)
                                                .toInt()
                                                .coerceAtLeast(1)
                                            lastReactionMs = deltaMs
                                            reflexPhase = ReflexPhase.RESULT
                                            onRecordReaction(deltaMs)
                                        }
                                    }
                                }
                                .testTag("reflex_tap_pad"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                when (reflexPhase) {
                                    ReflexPhase.IDLE -> {
                                        Text("TAP TO START", style = MaterialTheme.typography.headlineSmall, color = ElectricCyan)
                                        Text(
                                            "Wait for green, then tap as fast as possible",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    ReflexPhase.ARMED -> {
                                        Text("HOLD STEADY...", style = MaterialTheme.typography.headlineSmall, color = AmberAlert)
                                        Text("Wait for the green flash", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    ReflexPhase.GO -> {
                                        Text("TAP NOW!", style = MaterialTheme.typography.displaySmall, color = TurboEmerald)
                                    }
                                    ReflexPhase.TOO_EARLY -> {
                                        Text("TOO EARLY", style = MaterialTheme.typography.headlineSmall, color = CrimsonAlert)
                                        Text("Tap to retry", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    ReflexPhase.RESULT -> {
                                        Text("${lastReactionMs} ms", style = MaterialTheme.typography.displaySmall, color = ElectricCyan)
                                        Text("Tap anywhere here to run again", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ArenaMetricPill(
                                label = "BEST",
                                value = state.arenaStats.bestReactionMs?.let { "${it} ms" } ?: "--",
                                accent = TurboEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            ArenaMetricPill(
                                label = "5-RUN AVG",
                                value = state.arenaStats.averageReactionMs?.let { "${it} ms" } ?: "--",
                                accent = ElectricCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Touch Sampling & Multi-Touch Canvas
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.TouchApp, contentDescription = null, tint = ElectricCyan)
                                Spacer(Modifier.width(8.dp))
                                Text("Multi-Touch & Sampling Lab", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Peak: ${state.arenaStats.peakTouchHz} Hz",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(ObsidianBg)
                                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val nowNs = SystemClock.elapsedRealtimeNanos()
                                            if (event.type == PointerEventType.Move && lastTouchSampleNs > 0L) {
                                                val deltaNs = nowNs - lastTouchSampleNs
                                                if (deltaNs > 500_000L) {
                                                    val hz = (1_000_000_000L / deltaNs).toInt().coerceIn(1, 1000)
                                                    liveTouchHz = hz
                                                    if (hz > state.arenaStats.peakTouchHz) {
                                                        onUpdatePeakTouchHz(hz)
                                                    }
                                                }
                                            }
                                            if (event.type == PointerEventType.Move || event.type == PointerEventType.Press) {
                                                lastTouchSampleNs = nowNs
                                            }

                                            activePointers.clear()
                                            event.changes.forEach { change ->
                                                if (change.pressed) {
                                                    activePointers[change.id.value] = change.position
                                                }
                                            }
                                            if (activePointers.isEmpty()) {
                                                lastTouchSampleNs = 0L
                                            }
                                        }
                                    }
                                }
                                .testTag("touch_sampling_pad")
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = 36.dp.toPx()
                                val gridColor = Color(0xFF1A2436)
                                var x = step
                                while (x < size.width) {
                                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                    x += step
                                }
                                var y = step
                                while (y < size.height) {
                                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                    y += step
                                }

                                activePointers.values.forEach { pos ->
                                    drawLine(
                                        color = ElectricCyan.copy(alpha = 0.4f),
                                        start = Offset(pos.x, 0f),
                                        end = Offset(pos.x, size.height),
                                        strokeWidth = 2f
                                    )
                                    drawLine(
                                        color = ElectricCyan.copy(alpha = 0.4f),
                                        start = Offset(0f, pos.y),
                                        end = Offset(size.width, pos.y),
                                        strokeWidth = 2f
                                    )
                                    drawCircle(
                                        color = TurboEmerald.copy(alpha = 0.28f),
                                        radius = 34.dp.toPx(),
                                        center = pos
                                    )
                                    drawCircle(
                                        color = ElectricCyan,
                                        radius = 24.dp.toPx(),
                                        center = pos,
                                        style = Stroke(width = 3f)
                                    )
                                }
                            }

                            if (activePointers.isEmpty()) {
                                Text(
                                    text = "Drag 1 or more fingers here to test touch tracking",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ArenaMetricPill(
                                label = "ACTIVE TOUCHES",
                                value = "${activePointers.size}",
                                accent = TurboEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            ArenaMetricPill(
                                label = "LIVE REPORT RATE",
                                value = if (liveTouchHz > 0) "$liveTouchHz Hz" else "--",
                                accent = ElectricCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArenaMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = ObsidianSurface
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent
            )
        }
    }
}
