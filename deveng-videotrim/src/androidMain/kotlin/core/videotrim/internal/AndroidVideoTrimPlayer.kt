package core.videotrim.internal

import android.content.Context
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import core.util.CustomLogger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

private const val LONGEST_SEEK_MILLIS = 3_000L
private val VIDEO_AUDIO_ATTRIBUTES = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

internal class AndroidVideoTrimPlayer(context: Context, uri: Uri) : VideoTrimPlayer {
    private var pictureAspectRatio by mutableFloatStateOf(1f)
    private var isPictureVisible = false
    private val player = ExoPlayer.Builder(context).build().apply {
        setAudioAttributes(VIDEO_AUDIO_ATTRIBUTES, /* handleAudioFocus = */ true)
        addListener(
            object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.height == 0) return
                    pictureAspectRatio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }

                override fun onRenderedFirstFrame() {
                    isPictureVisible = true
                }

                override fun onPlayerError(error: PlaybackException) {
                    CustomLogger.log("The video to trim cannot be played: ${error.stackTraceToString()}")
                }
            }
        )
        setMediaItem(MediaItem.fromUri(uri))
        prepare()
    }

    override val positionMillis: Long
        get() = player.currentPosition

    override val isAtVideoEnd: Boolean
        get() = player.playbackState == Player.STATE_ENDED

    override val isPaused: Boolean
        get() = !player.playWhenReady || player.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE

    override fun play() = player.play()

    override fun pause() = player.pause()

    // The timeout keeps the timeline usable when no picture can be drawn, for example while the screen is not visible.
    override suspend fun seekTo(positionMillis: Long) {
        // The player ignores a seek to the time it already shows, so no new picture would be reported.
        if (isPictureVisible && player.playbackState == Player.STATE_READY && player.currentPosition == positionMillis) return

        isPictureVisible = false
        val firstPicture = CompletableDeferred<Unit>()
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstPicture.complete(Unit)
            }
        }
        player.addListener(listener)
        try {
            player.seekTo(positionMillis)
            withTimeoutOrNull(LONGEST_SEEK_MILLIS) { firstPicture.await() }
        } finally {
            player.removeListener(listener)
        }
    }

    override fun release() = player.release()

    @Composable
    override fun Picture(backgroundColor: Color, modifier: Modifier) {
        val context = LocalContext.current
        val textureView = remember { TextureView(context) }

        DisposableEffect(textureView) {
            player.setVideoTextureView(textureView)
            onDispose { player.clearVideoTextureView(textureView) }
        }

        Box(modifier = modifier.background(backgroundColor), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = { textureView },
                modifier = Modifier.aspectRatio(pictureAspectRatio),
            )
        }
    }
}
