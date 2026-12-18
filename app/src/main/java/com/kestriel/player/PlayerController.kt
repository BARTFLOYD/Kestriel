package com.kestriel.player

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import com.kestriel.library.MediaProbe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

        override fun onTracksChanged(tracks: Tracks) {
            refreshTracks(tracks)
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_POSITION_DISCONTINUITY) ||
                events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED)
            ) {
                _state.value = _state.value.copy(
                    positionMs = player.currentPosition.coerceAtLeast(0),
                    durationMs = player.duration.coerceAtLeast(0),
                )
            }
        }
    }

    init {
        player.addListener(listener)
    }

    /**
     * Play from a [ParcelFileDescriptor] (vault memfd or wiped open file).
     * Dups the FD for the data source; closes the passed [pfd] when setup finishes.
     */
    fun playFd(pfd: ParcelFileDescriptor, title: String, startMs: Long = 0) {
        val factory = androidx.media3.datasource.DataSource.Factory {
            object : androidx.media3.datasource.BaseDataSource(false) {
                private var stream: ParcelFileDescriptor.AutoCloseInputStream? = null
                private var opened = false

                override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
                    val s = ParcelFileDescriptor.AutoCloseInputStream(
                        ParcelFileDescriptor.dup(pfd.fileDescriptor),
                    )
                    stream = s
                    opened = true
                    transferStarted(dataSpec)
                    return s.channel.size().coerceAtLeast(0L)
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    if (length == 0) return 0
                    val n = stream?.read(buffer, offset, length) ?: -1
                    if (n > 0) bytesTransferred(n)
                    return n
                }

                override fun getUri(): Uri = Uri.EMPTY

                override fun close() {
                    stream?.close()
                    stream = null
                    if (opened) {
                        transferEnded()
                        opened = false
                    }
                }
            }
        }
        val source = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(factory)
            .createMediaSource(MediaItem.fromUri(Uri.EMPTY))
        player.setMediaSource(source, startMs)
        player.prepare()
        player.playWhenReady = true
        _state.value = _state.value.copy(
            title = title,
            playing = true,
            positionMs = startMs,
            durationMs = 0,
            audioTracks = emptyList(),
            textTracks = emptyList(),
        )
        try {
            pfd.close()
        } catch (_: Exception) {
        }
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
            audioTracks = emptyList(),
            textTracks = emptyList(),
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

    fun cycleResizeMode() {
        val next = when (_state.value.resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        _state.value = _state.value.copy(resizeMode = next)
    }

    fun cycleAudioTrack() {
        val tracks = _state.value.audioTracks
        if (tracks.isEmpty()) return
        val current = tracks.indexOfFirst { it.selected }.let { if (it < 0) 0 else it }
        val next = tracks[(current + 1) % tracks.size]
        selectTrack(C.TRACK_TYPE_AUDIO, next.groupIndex, next.trackIndex)
    }

    fun cycleTextTrack() {
        val tracks = _state.value.textTracks
        if (tracks.isEmpty()) {
            // Disable text if none listed
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            return
        }
        val current = tracks.indexOfFirst { it.selected }
        // Off -> first -> ... -> off
        if (current < 0) {
            val first = tracks.first()
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
            selectTrack(C.TRACK_TYPE_TEXT, first.groupIndex, first.trackIndex)
        } else if (current >= tracks.lastIndex) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .build()
            refreshTracks(player.currentTracks)
        } else {
            val next = tracks[current + 1]
            selectTrack(C.TRACK_TYPE_TEXT, next.groupIndex, next.trackIndex)
        }
    }

    private fun selectTrack(type: Int, groupIndex: Int, trackIndex: Int) {
        val groups = player.currentTracks.groups
        if (groupIndex !in groups.indices) return
        val group = groups[groupIndex]
        if (group.type != type) return
        val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex))
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(type, false)
            .setOverrideForType(override)
            .build()
    }

    private fun refreshTracks(tracks: Tracks) {
        val audio = mutableListOf<TrackChoice>()
        val text = mutableListOf<TrackChoice>()
        tracks.groups.forEachIndexed { gi, group ->
            for (ti in 0 until group.length) {
                if (!group.isTrackSupported(ti)) continue
                val format = group.getTrackFormat(ti)
                val label = format.label
                    ?: format.language
                    ?: "${group.type}/$ti"
                val choice = TrackChoice(
                    groupIndex = gi,
                    trackIndex = ti,
                    label = label,
                    selected = group.isTrackSelected(ti),
                )
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> audio += choice
                    C.TRACK_TYPE_TEXT -> text += choice
                }
            }
        }
        val videoCount = tracks.groups.count { it.type == C.TRACK_TYPE_VIDEO && it.length > 0 }
        val prev = _state.value.probe
        _state.value = _state.value.copy(
            audioTracks = audio,
            textTracks = text,
            probe = prev.copy(
                videoTrackCount = videoCount.coerceAtLeast(prev.videoTrackCount),
                audioTrackCount = audio.size.coerceAtLeast(prev.audioTrackCount),
                textTrackCount = text.size.coerceAtLeast(prev.textTrackCount),
            ),
        )
    }

    fun pollPosition() {
        _state.value = _state.value.copy(
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = player.duration.coerceAtLeast(0),
            playing = player.isPlaying,
        )
    }

    /** Apply offline MediaProbe / extras snapshot into chrome state. */
    fun applyProbe(info: MediaProbe.MediaInfo) {
        _state.value = _state.value.copy(
            probe = MediaProbeInfo(
                width = info.width,
                height = info.height,
                hdr = info.hdr,
                videoTrackCount = info.videoTrackCount,
                audioTrackCount = info.audioTrackCount,
                textTrackCount = info.textTrackCount,
            ),
            durationMs = if (info.durationMs > 0) info.durationMs else _state.value.durationMs,
        )
    }

    fun applyProbeExtras(extrasJson: String?) {
        applyProbe(MediaProbe.parseExtras(extrasJson))
    }

    fun release() {
        player.removeListener(listener)
        player.release()
    }
}
