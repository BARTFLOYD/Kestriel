package com.kestriel.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
)

/**
 * App-owned ExoPlayer for in-UI theater. PlaybackService handles media session / background.
 */
class PlayerController(context: Context) {
    private val appContext = context.applicationContext
    val player: ExoPlayer = ExoPlayer.Builder(appContext).build()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(playing = isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.value = _state.value.copy(
                durationMs = player.duration.coerceAtLeast(0),
                positionMs = player.currentPosition.coerceAtLeast(0),
            )
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.value = _state.value.copy(repeatMode = repeatMode)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.value = _state.value.copy(shuffle = shuffleModeEnabled)
        }
    }

    init {
        player.addListener(listener)
    }

    fun playUri(uri: String, title: String, startMs: Long = 0) {
        player.setMediaItem(MediaItem.fromUri(uri), startMs)
        player.prepare()
        player.playWhenReady = true
        _state.value = _state.value.copy(
            title = title,
            playing = true,
            positionMs = startMs,
            durationMs = 0,
        )
    }

    fun toggle() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seek(ms: Long) {
        player.seekTo(ms)
        _state.value = _state.value.copy(positionMs = ms)
    }

    fun seekBy(deltaMs: Long) {
        seek((player.currentPosition + deltaMs).coerceAtLeast(0))
    }

    fun setRate(rate: Float) {
        player.setPlaybackSpeed(rate)
        _state.value = _state.value.copy(rate = rate)
    }

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        player.volume = if (_state.value.muted) 0f else v
        _state.value = _state.value.copy(volume = v)
    }

    fun toggleMute() {
        val muted = !_state.value.muted
        player.volume = if (muted) 0f else _state.value.volume
        _state.value = _state.value.copy(muted = muted)
    }

    fun cycleRepeat() {
        val next = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = next
    }

    fun toggleShuffle() {
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    fun release() {
        player.removeListener(listener)
        player.release()
    }
}
