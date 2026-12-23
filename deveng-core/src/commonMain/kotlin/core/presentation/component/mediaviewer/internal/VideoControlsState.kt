package core.presentation.component.mediaviewer.internal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

internal const val VIDEO_CONTROLS_HIDE_DELAY_MILLIS = 3000L

internal class VideoControlsState {
    var interactionCount by mutableIntStateOf(0)
        private set
    private var hasFocus = false
    private var isKeepingFocus = false
    private var isRecentlyUsed by mutableStateOf(true)
    private var scrubFraction by mutableStateOf<Float?>(null)

    fun registerInteraction() {
        interactionCount++
    }

    fun updateFocus(hasFocus: Boolean) {
        if (hasFocus && !this.hasFocus && !isKeepingFocus) {
            registerInteraction()
        }
        this.hasFocus = hasFocus
    }

    /** Runs [requestFocus] when the hidden controls held the focus, without counting it as use of the video. */
    suspend fun keepFocus(requestFocus: () -> Unit) {
        if (!hasFocus) return
        isKeepingFocus = true
        try {
            requestFocus()
            withFrameNanos { }
        } finally {
            isKeepingFocus = false
        }
    }

    suspend fun showUntilHideDelayPasses() {
        isRecentlyUsed = true
        delay(timeMillis = VIDEO_CONTROLS_HIDE_DELAY_MILLIS)
        isRecentlyUsed = false
    }

    fun scrubTo(fraction: Float) {
        scrubFraction = fraction
    }

    fun finishScrub(): Float? = scrubFraction.also { scrubFraction = null }

    fun areControlsVisible(isPlaying: Boolean): Boolean = isRecentlyUsed || !isPlaying || scrubFraction != null

    fun controlBarUiState(playbackState: VideoPlaybackState): VideoControlBarUiState {
        val durationSeconds = playbackState.durationSeconds
        val positionSeconds = scrubFraction?.times(durationSeconds ?: 0f) ?: playbackState.positionSeconds

        return VideoControlBarUiState(
            isPauseIconVisible = playbackState.isPlaying,
            isMutedIconVisible = playbackState.isMuted,
            isSeekEnabled = durationSeconds != null,
            playedFraction = if (durationSeconds == null) 0f else (positionSeconds / durationSeconds).coerceIn(0f, 1f),
            positionText = formatVideoTime(seconds = positionSeconds),
            durationText = formatVideoTime(seconds = durationSeconds ?: 0f),
        )
    }
}
