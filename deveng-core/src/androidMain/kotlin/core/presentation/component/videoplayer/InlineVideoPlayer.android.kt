package core.presentation.component.videoplayer

import android.content.Context
import android.graphics.Matrix
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer

private const val KEPT_PLAYED_MILLIS = 30_000
private val VIDEO_AUDIO_ATTRIBUTES = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

/**
 * The picture is drawn into a [TextureView]: the surface of a `SurfaceView` is not cut by a Compose clip, so rounded
 * corners would show square.
 */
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
    val context = LocalContext.current
    val currentIsLooping by rememberUpdatedState(isLooping)
    val currentOnFirstFrameShown by rememberUpdatedState(onFirstFrameShown)
    val currentOnPlaybackFailed by rememberUpdatedState(onPlaybackFailed)
    val textureView = remember { CoverTextureView(context) }
    var player by remember(videoUrl) { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(videoUrl) {
        val newPlayer = createInlinePlayer(context)
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) = textureView.showVideoSize(videoSize)

            override fun onRenderedFirstFrame() = currentOnFirstFrameShown()

            override fun onPlayerError(error: PlaybackException) = currentOnPlaybackFailed(error)

            // A repeat mode loads the video again for every round. Going back inside the loaded part does not.
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && currentIsLooping) newPlayer.seekTo(0)
            }

            // Another app took the sound, which also pauses the video.
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady || reason != Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS) return
                newPlayer.useSound(isMuted = true)
                newPlayer.playWhenReady = true
            }
        }
        newPlayer.addListener(listener)
        newPlayer.setVideoTextureView(textureView)
        newPlayer.setMediaItem(MediaItem.fromUri(videoUrl))
        newPlayer.prepare()
        player = newPlayer
        onDispose {
            newPlayer.removeListener(listener)
            newPlayer.release()
            player = null
        }
    }

    LaunchedEffect(player, isMuted) { player?.useSound(isMuted) }
    LaunchedEffect(player, isPlaying) { player?.playWhenReady = isPlaying }

    AndroidView(
        factory = { textureView },
        modifier = modifier.semantics { contentDescription = videoContentDescription },
    )
}

private fun ExoPlayer.useSound(isMuted: Boolean) {
    setAudioAttributes(VIDEO_AUDIO_ATTRIBUTES, /* handleAudioFocus = */ !isMuted)
    volume = if (isMuted) 0f else 1f
}

@OptIn(UnstableApi::class)
private fun createInlinePlayer(context: Context): ExoPlayer = ExoPlayer.Builder(context)
    .setLoadControl(
        DefaultLoadControl.Builder()
            .setBackBuffer(KEPT_PLAYED_MILLIS, /* retainBackBufferFromKeyframe = */ true)
            .build()
    )
    .build()

private class CoverTextureView(context: Context) : TextureView(context) {
    private var videoSize = VideoSize.UNKNOWN

    init {
        isOpaque = false
    }

    fun showVideoSize(videoSize: VideoSize) {
        this.videoSize = videoSize
        updateTransform()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        updateTransform()
    }

    private fun updateTransform() {
        val scale = coverScale(
            viewWidth = width,
            viewHeight = height,
            videoWidth = videoSize.width * videoSize.pixelWidthHeightRatio,
            videoHeight = videoSize.height,
        ) ?: return
        setTransform(Matrix().apply { setScale(scale.x, scale.y, width / 2f, height / 2f) })
    }
}
