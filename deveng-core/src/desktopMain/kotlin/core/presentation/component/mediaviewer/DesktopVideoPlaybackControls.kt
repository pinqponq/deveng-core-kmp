package core.presentation.component.mediaviewer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import core.presentation.component.mediaviewer.internal.VideoPlaybackState
import core.presentation.component.videoplayer.MUTED_VOLUME
import io.github.kdroidfilter.composemediaplayer.VideoPlayerState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val PLAYER_POSITION_RANGE = 1000f
private const val PAUSED_SEEK_REPEAT_COUNT = 5
private const val PAUSED_SEEK_REPEAT_INTERVAL_MILLIS = 200L

/**
 * Drives a [playerState] that loops. At its end the video goes back to its first picture and stops there: on Windows
 * the player shows no new pictures after an end without looping.
 */
internal class DesktopVideoPlaybackControls(
    private val playerState: VideoPlayerState,
) : VideoPlaybackControls {
    var isPlayRequested by mutableStateOf(false)
        private set
    var isMuted by mutableStateOf(false)
        private set
    private var isReporting by mutableStateOf(false)
    private var isPositionReported by mutableStateOf(false)
    private var hasEnded by mutableStateOf(false)
    private var pausedSeek by mutableStateOf<PausedSeek?>(null)
    private var onEvent: ((VideoPlaybackEvent) -> Unit)? = null

    val isLoading: Boolean
        get() = !isReporting && playerState.error == null

    val playbackState: VideoPlaybackState
        get() {
            val time = readTime()
            return VideoPlaybackState(
                isPlaying = isPlayRequested,
                isMuted = isMuted,
                positionSeconds = time?.positionSeconds ?: 0f,
                durationSeconds = time?.durationSeconds,
            )
        }

    init {
        // Called on a thread of the player, so the end is only noted here and reported by [followPlayer].
        playerState.onRestart = {
            playerState.volume = MUTED_VOLUME
            isPlayRequested = false
            isPositionReported = false
            pausedSeek = null
            hasEnded = true
        }
    }

    override fun play() {
        hasEnded = false
        isPositionReported = true
        pausedSeek = null
        isPlayRequested = true
    }

    override fun pause() {
        isPlayRequested = false
    }

    override fun seekTo(seconds: Float) {
        val durationSeconds = readTime()?.durationSeconds ?: return
        val position = (seconds / durationSeconds).coerceIn(0f, 1f) * PLAYER_POSITION_RANGE
        hasEnded = false
        isPositionReported = true
        playerState.seekTo(position)
        pausedSeek = PausedSeek(position = position)
    }

    override fun setOnEvent(onEvent: ((VideoPlaybackEvent) -> Unit)?) {
        this.onEvent = onEvent
    }

    fun togglePlayback() {
        if (isPlayRequested) pause() else play()
    }

    fun toggleMute() {
        isMuted = !isMuted
    }

    fun seekToFraction(fraction: Float) {
        val durationSeconds = readTime()?.durationSeconds ?: return
        seekTo(seconds = fraction * durationSeconds)
    }

    /** Called when the first picture is there. The position before that belongs to the silent start of the player. */
    fun startReporting() {
        isReporting = true
    }

    suspend fun followPlayer() = coroutineScope {
        launch {
            snapshotFlow { readTime()?.durationSeconds }
                .filterNotNull()
                .collect { durationSeconds -> onEvent?.invoke(VideoPlaybackEvent.TotalTimeChange(totalSeconds = durationSeconds)) }
        }
        launch {
            snapshotFlow { readTime().takeIf { isPositionReported } }
                .filterNotNull()
                .map { time -> time.positionSeconds }
                .distinctUntilChanged()
                .collect { positionSeconds -> onEvent?.invoke(VideoPlaybackEvent.CurrentTimeChange(currentSeconds = positionSeconds)) }
        }
        launch {
            snapshotFlow { hasEnded }
                .filter { hasEnded -> hasEnded }
                .collect { onEvent?.invoke(VideoPlaybackEvent.MediaEnd) }
        }
        launch {
            snapshotFlow { pausedSeek }.collectLatest { seek -> if (seek != null) showPictureAt(seek = seek) }
        }
    }

    /** Null while the video loads, and for a live stream, which has no duration. */
    private fun readTime(): PlaybackTime? {
        if (!isReporting) return null
        // On Linux the position is the only one of the two that is a Compose state, so it is always read first.
        val position = playerState.sliderPos
        val durationSeconds = playerState.duration.toFloat()
        if (durationSeconds <= 0f) return null
        return PlaybackTime(
            positionSeconds = position / PLAYER_POSITION_RANGE * durationSeconds,
            durationSeconds = durationSeconds,
        )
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

private data class PlaybackTime(
    val positionSeconds: Float,
    val durationSeconds: Float,
)

/** Not a data class: a second seek to the same place is a new one. */
private class PausedSeek(val position: Float)
