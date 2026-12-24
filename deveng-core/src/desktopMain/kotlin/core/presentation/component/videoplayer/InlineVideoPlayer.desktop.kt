package core.presentation.component.videoplayer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import chaintech.videoplayer.host.MediaPlayerError
import chaintech.videoplayer.host.MediaPlayerEvent
import chaintech.videoplayer.host.MediaPlayerHost
import chaintech.videoplayer.model.ScreenResize
import chaintech.videoplayer.model.VideoPlayerConfig
import chaintech.videoplayer.ui.video.VideoPlayerComposable

private val NO_CONTROLS = VideoPlayerConfig(
    showControls = false,
    isFastForwardBackwardEnabled = false,
    isZoomEnabled = false,
    isGestureVolumeControlEnabled = false,
)

@Composable
actual fun InlineVideoPlayer(
    videoUrl: String,
    videoContentDescription: String,
    modifier: Modifier,
    isPlaying: Boolean,
    isMuted: Boolean,
    isLooping: Boolean,
    onFirstFrameShown: () -> Unit,
    onPlaybackFailed: (error: Throwable) -> Unit,
) {
    val currentOnFirstFrameShown by rememberUpdatedState(onFirstFrameShown)
    val currentOnPlaybackFailed by rememberUpdatedState(onPlaybackFailed)
    val playerHost = remember(videoUrl) {
        MediaPlayerHost(
            mediaUrl = videoUrl,
            autoPlay = isPlaying,
            isMuted = isMuted,
            initialVideoFitMode = ScreenResize.FILL,
            isLooping = isLooping,
        )
    }

    DisposableEffect(playerHost) {
        var isFirstFrameReported = false
        playerHost.onEvent = { event ->
            if (event is MediaPlayerEvent.BufferChange && !event.isBuffering && !isFirstFrameReported) {
                isFirstFrameReported = true
                currentOnFirstFrameShown()
            }
        }
        playerHost.onError = { error: MediaPlayerError -> currentOnPlaybackFailed(IllegalStateException(error.toString())) }
        onDispose {
            playerHost.onEvent = null
            playerHost.onError = null
            playerHost.pause()
        }
    }

    LaunchedEffect(playerHost, isPlaying) { if (isPlaying) playerHost.play() else playerHost.pause() }
    LaunchedEffect(playerHost, isMuted) { if (isMuted) playerHost.mute() else playerHost.unmute() }
    LaunchedEffect(playerHost, isLooping) { playerHost.setLooping(isLooping) }

    Box(modifier = modifier.semantics { contentDescription = videoContentDescription }) {
        VideoPlayerComposable(modifier = Modifier.fillMaxSize(), playerHost = playerHost, playerConfig = NO_CONTROLS)
    }
}
