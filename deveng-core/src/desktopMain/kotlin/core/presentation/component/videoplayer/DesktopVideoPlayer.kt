package core.presentation.component.videoplayer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import io.github.kdroidfilter.composemediaplayer.InitialPlayerState
import io.github.kdroidfilter.composemediaplayer.VideoPlayerState
import io.github.kdroidfilter.composemediaplayer.createVideoPlayerState
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

internal const val MUTED_VOLUME = 0f
private const val FULL_VOLUME = 1f

/**
 * A player that decodes with the operating system: AVPlayer on macOS, Media Foundation on Windows, GStreamer on Linux.
 */
@Composable
internal fun rememberDesktopVideoPlayerState(
    mediaKey: Any,
    videoUrl: String,
    createPlayerState: () -> VideoPlayerState = ::createVideoPlayerState,
): VideoPlayerState {
    val playerState = remember(mediaKey, videoUrl) { createPlayerState() }
    DisposableEffect(playerState) {
        // Set after the composition: the threads of the player do not see a state that is written during it.
        playerState.volume = MUTED_VOLUME
        // On macOS a video opened paused shows no picture, so [DesktopVideoPlayerEffects] pauses it after its first one.
        playerState.openUri(uri = videoUrl, initializeplayerState = InitialPlayerState.PLAY)
        onDispose { playerState.dispose() }
    }
    return playerState
}

/** Keeps [playerState] in the asked state, also when that changes while the video is still loading. */
@Composable
internal fun DesktopVideoPlayerEffects(
    playerState: VideoPlayerState,
    isPlaying: Boolean,
    isMuted: Boolean,
    isLooping: Boolean,
    onFirstFrameShown: () -> Unit,
    onPlaybackFailed: (error: Throwable) -> Unit,
) {
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentOnFirstFrameShown by rememberUpdatedState(onFirstFrameShown)
    val currentOnPlaybackFailed by rememberUpdatedState(onPlaybackFailed)
    var isFirstFrameShown by remember(playerState) { mutableStateOf(false) }

    LaunchedEffect(playerState) {
        playerState.awaitFirstFrame()
        if (!currentIsPlaying) playerState.seekTo(0f)
        isFirstFrameShown = true
        currentOnFirstFrameShown()
    }
    LaunchedEffect(playerState) {
        snapshotFlow { playerState.error }.filterNotNull().collect { error ->
            currentOnPlaybackFailed(IllegalStateException("The desktop player cannot play the video: $error"))
        }
    }
    LaunchedEffect(playerState, isPlaying, isFirstFrameShown) {
        if (isPlaying && isFirstFrameShown) playerState.play()
    }
    // The player ignores a pause while an earlier play still waits for it, so its own state is followed too.
    LaunchedEffect(playerState, isPlaying, isFirstFrameShown, playerState.isPlaying) {
        if (!isPlaying && isFirstFrameShown && playerState.isPlaying) playerState.pause()
    }
    LaunchedEffect(playerState, isMuted, isPlaying) {
        playerState.volume = if (isMuted || !isPlaying) MUTED_VOLUME else FULL_VOLUME
    }
    LaunchedEffect(playerState, isLooping) { playerState.loop = isLooping }
}

/**
 * Makes the content as large as needed to cover the bounds with the shape of the video. The player decodes in the
 * size of its surface, so a surface with the size of the bounds would give a blurred picture after the cut.
 */
internal fun Modifier.coverWithVideo(videoAspectRatio: Float): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val scale = coverScale(viewWidth = width, viewHeight = height, videoWidth = videoAspectRatio, videoHeight = 1)
    val placeable = measurable.measure(
        Constraints.fixed(
            width = (width * (scale?.x ?: 1f)).roundToInt(),
            height = (height * (scale?.y ?: 1f)).roundToInt(),
        )
    )
    layout(width, height) {
        placeable.place(x = (width - placeable.width) / 2, y = (height - placeable.height) / 2)
    }
}

/**
 * The player also stops loading when no picture arrives for some seconds, so the video has to move as well.
 * On Linux only the position from 0 to 1000 is a Compose state; the time in seconds is not.
 */
private suspend fun VideoPlayerState.awaitFirstFrame() {
    snapshotFlow { hasMedia && !isLoading && (sliderPos > 0f || currentTime > 0.0) }
        .first { isFirstFrameShown -> isFirstFrameShown }
}
