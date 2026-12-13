package com.kestriel.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.kestriel.player.PlayerController
import com.kestriel.ui.theme.spacing

/**
 * Theater chrome: PlayerView + compact transport, secondary controls in one surface.
 */
@Composable
fun PlayerChrome(
    controller: PlayerController,
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsState()
    val space = MaterialTheme.spacing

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
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                update = { it.player = controller.player },
            )

            if (state.title.isBlank()) {
                Text(
                    "Nothing playing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Choose something from your library.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    state.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { controller.seekBy(-10_000) }) {
                        Text("−10s")
                    }
                    FilledIconButton(onClick = { controller.toggle() }) {
                        Icon(
                            if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.playing) "Pause" else "Play",
                        )
                    }
                    TextButton(onClick = { controller.seekBy(10_000) }) {
                        Text("+10s")
                    }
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
                    }) {
                        Text("${state.rate}×")
                    }
                    IconButton(onClick = { controller.toggleMute() }) {
                        Icon(
                            if (state.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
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
            }
        }
    }
}
