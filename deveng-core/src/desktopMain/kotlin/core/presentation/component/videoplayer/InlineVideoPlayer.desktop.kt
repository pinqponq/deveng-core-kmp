package core.presentation.component.videoplayer

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.kdroidfilter.composemediaplayer.VideoPlayerSurface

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
    val playerState = rememberDesktopVideoPlayerState(mediaKey = videoUrl, videoUrl = videoUrl)

    DesktopVideoPlayerEffects(
        playerState = playerState,
        isPlaying = isPlaying,
        isMuted = isMuted,
        isLooping = isLooping,
    )
    DesktopVideoPlayerReports(
        playerState = playerState,
        onFirstFrameShown = onFirstFrameShown,
        onPlaybackFailed = onPlaybackFailed,
    )

    Box(
        modifier = modifier
            .clipToBounds()
            .semantics { contentDescription = videoContentDescription },
    ) {
        VideoPlayerSurface(
            playerState = playerState,
            modifier = Modifier.coverWithVideo(videoAspectRatio = playerState.aspectRatio),
            contentScale = ContentScale.FillBounds,
        )
    }
}
