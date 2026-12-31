package core.presentation.component.mediaviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import chaintech.videoplayer.host.MediaPlayerEvent
import chaintech.videoplayer.host.MediaPlayerHost
import chaintech.videoplayer.model.ScreenResize
import chaintech.videoplayer.model.VideoPlayerConfig
import chaintech.videoplayer.ui.video.VideoPlayerComposable

/**
 * Shared Compose Multiplatform Media Player implementation used on Android and iOS.
 */
@Composable
internal fun SharedPlayerMediaViewerVideoPage(
    mediaId: Int,
    videoUrl: String,
    videoContentDescription: String,
    modifier: Modifier,
    arePlayerControlsVisible: Boolean,
    isActive: Boolean,
    isPlaybackPaused: Boolean,
    seekRequest: MediaSeekRequest?,
    onPlaybackProgress: (progress: Float) -> Unit,
    onPlaybackEnded: () -> Unit,
) {
    val playerHost = remember(mediaId, videoUrl) {
        MediaPlayerHost(
            mediaUrl = videoUrl,
            autoPlay = false,
            isLooping = false,
            initialVideoFitMode = ScreenResize.FIT,
        )
    }

    val playbackControls = remember(playerHost) { MediaPlayerHostPlaybackControls(playerHost = playerHost) }
    VideoPlaybackEffects(
        playbackControls = playbackControls,
        isActive = isActive,
        isPlaybackPaused = isPlaybackPaused,
        seekRequest = seekRequest,
        onPlaybackProgress = onPlaybackProgress,
        onPlaybackEnded = onPlaybackEnded,
    )

    val playerConfig = remember(arePlayerControlsVisible) {
        VideoPlayerConfig(
            showControls = arePlayerControlsVisible,
            isSpeedControlEnabled = false,
            isMuteControlEnabled = false,
            enablePIPControl = false,
            isScreenLockEnabled = false,
            isFullScreenEnabled = false,
            isScreenResizeEnabled = false,
            isFastForwardBackwardEnabled = arePlayerControlsVisible,
            isDurationVisible = arePlayerControlsVisible,
            isZoomEnabled = arePlayerControlsVisible,
            isGestureVolumeControlEnabled = false,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color = Color.Black)
            .semantics { contentDescription = videoContentDescription },
        contentAlignment = Alignment.Center,
    ) {
        VideoPlayerComposable(
            modifier = Modifier.fillMaxSize(),
            playerHost = playerHost,
            playerConfig = playerConfig,
        )
    }
}

private class MediaPlayerHostPlaybackControls(
    private val playerHost: MediaPlayerHost,
) : VideoPlaybackControls {
    override fun play() = playerHost.play()
    override fun pause() = playerHost.pause()
    override fun seekTo(seconds: Float) = playerHost.seekTo(seconds = seconds)
    override fun setOnEvent(onEvent: ((VideoPlaybackEvent) -> Unit)?) {
        playerHost.onEvent = onEvent?.let { sendEvent ->
            { playerEvent -> playerEvent.toVideoPlaybackEvent()?.let(sendEvent) }
        }
    }
}

private fun MediaPlayerEvent.toVideoPlaybackEvent(): VideoPlaybackEvent? = when (this) {
    is MediaPlayerEvent.TotalTimeChange -> VideoPlaybackEvent.TotalTimeChange(totalSeconds = totalTime)
    is MediaPlayerEvent.CurrentTimeChange -> VideoPlaybackEvent.CurrentTimeChange(currentSeconds = currentTime)
    is MediaPlayerEvent.MediaEnd -> VideoPlaybackEvent.MediaEnd
    else -> null
}
