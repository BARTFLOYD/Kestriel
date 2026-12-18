package com.kestriel.player

import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout

data class TrackChoice(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean,
)

/** Lightweight probe snapshot shown in chrome (from MediaProbe extras or live tracks). */
data class MediaProbeInfo(
    val width: Int? = null,
    val height: Int? = null,
    val hdr: Boolean = false,
    val videoTrackCount: Int = 0,
    val audioTrackCount: Int = 0,
    val textTrackCount: Int = 0,
)

data class PlayerUiState(
    val title: String = "",
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val rate: Float = 1f,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffle: Boolean = false,
    /** AspectRatioFrameLayout resize mode. */
    val resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
    val audioTracks: List<TrackChoice> = emptyList(),
    val textTracks: List<TrackChoice> = emptyList(),
    val probe: MediaProbeInfo = MediaProbeInfo(),
)
