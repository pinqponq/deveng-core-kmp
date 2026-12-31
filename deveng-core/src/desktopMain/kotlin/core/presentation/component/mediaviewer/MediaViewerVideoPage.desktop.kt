package core.presentation.component.mediaviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import core.presentation.component.mediaviewer.internal.VideoControls
import core.presentation.component.videoplayer.DesktopVideoPlayerEffects
import core.presentation.component.videoplayer.rememberDesktopVideoPlayerState
import core.presentation.theme.LocalComponentTheme
import core.util.CustomLogger
import io.github.kdroidfilter.composemediaplayer.VideoPlayerSurface

@Composable
actual fun MediaViewerVideoPage(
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
    val playerState = rememberDesktopVideoPlayerState(mediaKey = mediaId, videoUrl = videoUrl)
    val playbackControls = remember(playerState) { DesktopVideoPlaybackControls(playerState = playerState) }

    VideoPlaybackEffects(
        playbackControls = playbackControls,
        isActive = isActive,
        isPlaybackPaused = isPlaybackPaused,
        seekRequest = seekRequest,
        onPlaybackProgress = onPlaybackProgress,
        onPlaybackEnded = onPlaybackEnded,
    )
    LaunchedEffect(playbackControls) { playbackControls.followPlayer() }
    DesktopVideoPlayerEffects(
        playerState = playerState,
        isPlaying = playbackControls.isPlayRequested,
        isMuted = playbackControls.isMuted,
        isLooping = true,
        onFirstFrameShown = playbackControls::startReporting,
        onPlaybackFailed = { error -> CustomLogger.log("[MediaViewerVideoPage] mediaId=$mediaId ${error.message}") },
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color = Color.Black)
            .semantics { contentDescription = videoContentDescription },
        contentAlignment = Alignment.Center,
    ) {
        VideoPlayerSurface(playerState = playerState, modifier = Modifier.fillMaxSize())
        if (arePlayerControlsVisible && playbackControls.isLoading) {
            CircularProgressIndicator(color = LocalComponentTheme.current.mediaViewerHeader.closeIconTint)
        }
        if (arePlayerControlsVisible) {
            VideoControls(
                playbackState = playbackControls.playbackState,
                onPlayPauseButtonClick = playbackControls::togglePlayback,
                onMuteButtonClick = playbackControls::toggleMute,
                onSeek = playbackControls::seekToFraction,
            )
        }
    }
}
