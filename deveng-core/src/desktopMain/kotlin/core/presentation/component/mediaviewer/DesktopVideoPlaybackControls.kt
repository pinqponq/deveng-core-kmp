package core.presentation.component.mediaviewer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import core.presentation.component.mediaviewer.internal.VideoPlaybackState
import io.github.kdroidfilter.composemediaplayer.VideoPlayerState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private const val PLAYER_SEEK_RANGE = 1000f
private const val PAUSED_SEEK_REPEAT_COUNT = 5
private const val PAUSED_SEEK_REPEAT_INTERVAL_MILLIS = 200L

internal class DesktopVideoPlaybackControls(
    private val playerState: VideoPlayerState,
) : VideoPlaybackControls {
    var isPlayRequested by mutableStateOf(false)
        private set
    var isMuted by mutableStateOf(false)
        private set
    private var hasEnded by mutableStateOf(false)
    private var pausedSeek by mutableStateOf<PausedSeek?>(null)
    private var onEvent: ((VideoPlaybackEvent) -> Unit)? = null

    val playbackState: VideoPlaybackState
        get() = VideoPlaybackState(
            isPlaying = playerState.isPlaying,
            isMuted = isMuted,
            positionSeconds = playerState.currentTime.toFloat(),
            durationSeconds = playerState.duration.takeIf { it > 0.0 }?.toFloat(),
        )

    init {
        // Called on a thread of the player, so the end is only noted here and reported by [followPlayer].
        playerState.onPlaybackEnded = { hasEnded = true }
    }

    override fun play() {
        if (hasEnded) {
            hasEnded = false
            playerState.seekTo(0f)
        }
        isPlayRequested = true
    }

    override fun pause() {
        isPlayRequested = false
    }

    override fun seekTo(seconds: Float) {
        val durationSeconds = playerState.duration.toFloat()
        if (durationSeconds <= 0f) return
        hasEnded = false
        val position = (seconds / durationSeconds).coerceIn(0f, 1f) * PLAYER_SEEK_RANGE
        playerState.seekTo(position)
        pausedSeek = if (playerState.isPlaying) null else PausedSeek(position = position)
    }

    override fun setOnEvent(onEvent: ((VideoPlaybackEvent) -> Unit)?) {
        this.onEvent = onEvent
    }

    fun togglePlayback() {
        if (playerState.isPlaying) pause() else play()
    }

    fun toggleMute() {
        isMuted = !isMuted
    }

    fun seekToFraction(fraction: Float) = seekTo(seconds = fraction * playerState.duration.toFloat())

    suspend fun followPlayer() = coroutineScope {
        launch {
            snapshotFlow { playerState.duration.toFloat() }
                .filter { totalSeconds -> totalSeconds > 0f }
                .collect { totalSeconds -> onEvent?.invoke(VideoPlaybackEvent.TotalTimeChange(totalSeconds = totalSeconds)) }
        }
        launch {
            snapshotFlow { playerState.currentTime.toFloat() }
                .collect { currentSeconds -> onEvent?.invoke(VideoPlaybackEvent.CurrentTimeChange(currentSeconds = currentSeconds)) }
        }
        launch {
            snapshotFlow { hasEnded }
                .filter { hasEnded -> hasEnded }
                .collect {
                    isPlayRequested = false
                    onEvent?.invoke(VideoPlaybackEvent.MediaEnd)
                }
        }
        launch {
            snapshotFlow { pausedSeek }.filterNotNull().collectLatest { seek -> showPictureAt(seek = seek) }
        }
    }

    /**
     * On macOS the player takes the picture of a paused seek before the decoder has it, and keeps the old one. The
     * same seek shows the picture once the decoder is ready, and the player does not tell when that is.
     */
    private suspend fun showPictureAt(seek: PausedSeek) {
        repeat(PAUSED_SEEK_REPEAT_COUNT) {
            delay(PAUSED_SEEK_REPEAT_INTERVAL_MILLIS)
            if (isPlayRequested) return
            playerState.seekTo(seek.position)
        }
    }
}

/** Not a data class: a second seek to the same place is a new one. */
private class PausedSeek(val position: Float)
