package com.kestriel.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.kestriel.player.PlayerController
import com.kestriel.util.Format
import com.kestriel.ui.theme.spacing

/**
 * Theater chrome: PlayerView + transport + aspect / tracks / PiP affordances.
 */
@Composable
fun PlayerChrome(
    controller: PlayerController,
    modifier: Modifier = Modifier,
    onPip: (() -> Unit)? = null,
) {
    val state by controller.state.collectAsState()
    val space = MaterialTheme.spacing
    var showAdvanced by remember { mutableStateOf(false) }
    // Keep position/duration fresh while playing (slider).
    LaunchedEffect(controller) {
        while (true) {
            controller.pollPosition()
            delay(500)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            Modifier.padding(space.sm),
            verticalArrangement = Arrangement.spacedBy(space.xs),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = controller.player
                        useController = true
                        resizeMode = state.resizeMode
                        keepScreenOn = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = space.playerMin, max = space.playerMin * 2),
                update = {
                    it.player = controller.player
                    it.resizeMode = state.resizeMode
                },
            )

            if (state.title.isNotBlank()) {
                Text(state.title, style = MaterialTheme.typography.titleSmall)
            }

            // Meta without middle-dot chains (Taste/Hallmark).
            val resolution = state.probe.width?.let { w ->
                state.probe.height?.let { h -> "${w}×${h}" }
            }
            val trackBits = listOfNotNull(
                state.probe.videoTrackCount.takeIf { it > 0 }?.let { "${it}V" },
                state.probe.audioTrackCount.takeIf { it > 0 }?.let { "${it}A" },
                state.probe.textTrackCount.takeIf { it > 0 }?.let { "${it}T" },
            )
            if (resolution != null || state.probe.hdr || trackBits.isNotEmpty()) {
                val line1 = buildString {
                    if (resolution != null) append(resolution)
                    if (state.probe.hdr) {
                        if (isNotEmpty()) append("  ")
                        append("HDR")
                    }
                }
                if (line1.isNotEmpty()) {
                    Text(
                        line1,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (trackBits.isNotEmpty()) {
                    Text(
                        trackBits.joinToString("  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.durationMs > 0) {
                Slider(
                    value = state.positionMs.coerceIn(0, state.durationMs).toFloat(),
                    onValueChange = { controller.seek(it.toLong()) },
                    valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Format.durationMs(state.positionMs), style = MaterialTheme.typography.labelSmall)
                    Text(Format.durationMs(state.durationMs), style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { controller.seekBy(-10_000) }) { Text("−10s", style = MaterialTheme.typography.labelLarge) }
                FilledIconButton(onClick = { controller.toggle() }) {
                    Icon(
                        if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.playing) "Pause" else "Play",
                    )
                }
                TextButton(onClick = { controller.seekBy(10_000) }) { Text("+10s", style = MaterialTheme.typography.labelLarge) }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = {
                    val next = when (state.rate) {
                        1f -> 1.25f
                        1.25f -> 1.5f
                        1.5f -> 2f
                        else -> 1f
                    }
                    controller.setRate(next)
                }) { Text("${state.rate}×") }

                IconButton(onClick = { controller.toggleMute() }) {
                    Icon(
                        if (state.muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = if (state.muted) "Unmute" else "Mute",
                    )
                }
                IconButton(onClick = { controller.cycleRepeat() }) {
                    Icon(
                        Icons.Default.Replay,
                        contentDescription = when (state.repeatMode) {
                            Player.REPEAT_MODE_ONE -> "Repeat one"
                            Player.REPEAT_MODE_ALL -> "Repeat all"
                            else -> "Repeat off"
                        },
                    )
                }
                IconButton(onClick = { controller.toggleShuffle() }) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = if (state.shuffle) "Shuffle on" else "Shuffle off",
                    )
                }
            }

            TextButton(onClick = { showAdvanced = !showAdvanced }) {
                Text(
                    if (showAdvanced) "Less" else "More",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (showAdvanced) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { controller.cycleResizeMode() }) {
                        val label = when (state.resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Aspect zoom"
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Aspect fill"
                            else -> "Aspect fit"
                        }
                        Icon(Icons.Default.AspectRatio, contentDescription = label)
                    }
                    IconButton(
                        onClick = { controller.cycleAudioTrack() },
                        enabled = state.audioTracks.size > 1,
                    ) {
                        Icon(
                            Icons.Default.Audiotrack,
                            contentDescription = "Cycle audio track",
                        )
                    }
                    IconButton(onClick = { controller.cycleTextTrack() }) {
                        Icon(
                            Icons.Default.ClosedCaption,
                            contentDescription = "Cycle subtitles",
                        )
                    }
                    if (onPip != null) {
                        IconButton(onClick = onPip) {
                            Icon(
                                Icons.Default.PictureInPictureAlt,
                                contentDescription = "Picture in picture",
                            )
                        }
                    }
                }
            }
        }
    }
}
