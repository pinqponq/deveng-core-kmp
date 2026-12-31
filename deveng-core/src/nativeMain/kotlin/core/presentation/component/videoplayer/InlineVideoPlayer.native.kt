@file:OptIn(ExperimentalForeignApi::class, InternalCoreApi::class)

package core.presentation.component.videoplayer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import core.util.InternalCoreApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.delay
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerActionAtItemEndNone
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.actionAtItemEnd
import platform.AVFoundation.currentItem
import platform.AVFoundation.muted
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.preventsDisplaySleepDuringVideoPlayback
import platform.AVFoundation.seekToTime
import platform.AVFoundation.status
import platform.CoreGraphics.CGRectZero
import platform.CoreMedia.kCMTimeZero
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.QuartzCore.CATransaction
import platform.UIKit.UIView

private const val FIRST_FRAME_POLL_INTERVAL_MILLIS = 50L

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
    val currentIsLooping by rememberUpdatedState(isLooping)
    val currentOnFirstFrameShown by rememberUpdatedState(onFirstFrameShown)
    val currentOnPlaybackFailed by rememberUpdatedState(onPlaybackFailed)
    val playerView = remember { InlineVideoPlayerView() }
    val player = remember(videoUrl) { createInlinePlayer(videoUrl) }

    DisposableEffect(player) {
        playerView.playerLayer.player = player
        val endObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            name = AVPlayerItemDidPlayToEndTimeNotification,
            `object` = player.currentItem,
            queue = NSOperationQueue.mainQueue,
        ) { _ ->
            if (currentIsLooping) player.seekToTime(kCMTimeZero.readValue())
        }
        val failureObserver = NSNotificationCenter.defaultCenter.addObserverForName(
            name = AVPlayerItemFailedToPlayToEndTimeNotification,
            `object` = player.currentItem,
            queue = NSOperationQueue.mainQueue,
        ) { _ -> currentOnPlaybackFailed(player.playbackFailure()) }
        onDispose {
            NSNotificationCenter.defaultCenter.removeObserver(endObserver)
            NSNotificationCenter.defaultCenter.removeObserver(failureObserver)
            InlineVideoAudioSession.stopSound(player)
            player.pause()
            playerView.playerLayer.player = null
        }
    }

    LaunchedEffect(player, isMuted) {
        InlineVideoAudioSession.prepareFor(player, isMuted)
        player.muted = isMuted
    }

    LaunchedEffect(player, isPlaying) { if (isPlaying) player.play() else player.pause() }

    LaunchedEffect(player) {
        if (playerView.awaitFirstFrame(player)) currentOnFirstFrameShown() else currentOnPlaybackFailed(player.playbackFailure())
    }

    UIKitView(
        factory = { playerView },
        modifier = modifier.semantics { contentDescription = videoContentDescription },
        properties = UIKitInteropProperties(
            interactionMode = null,
            isNativeAccessibilityEnabled = false,
        ),
    )
}

// "None" keeps the player running at the end, so it plays on right after it went back to the start.
private fun createInlinePlayer(videoUrl: String): AVPlayer {
    val address = if (videoUrl.startsWith("/")) NSURL.fileURLWithPath(videoUrl) else NSURL.URLWithString(videoUrl)
    val item = address?.let { AVPlayerItem(uRL = it) }
    return AVPlayer(playerItem = item).apply {
        actionAtItemEnd = AVPlayerActionAtItemEndNone
        preventsDisplaySleepDuringVideoPlayback = false
    }
}

private fun AVPlayer.playbackFailure() = IllegalStateException("The video cannot be played: ${currentItem?.error}")

private class InlineVideoPlayerView : UIView(frame = CGRectZero.readValue()) {
    val playerLayer = AVPlayerLayer()

    init {
        playerLayer.videoGravity = AVLayerVideoGravityResizeAspectFill
        layer.addSublayer(playerLayer)
    }

    /** False when the video cannot be loaded. */
    suspend fun awaitFirstFrame(player: AVPlayer): Boolean {
        while (!playerLayer.readyForDisplay) {
            val item = player.currentItem
            if (item == null || item.status == AVPlayerItemStatusFailed) return false
            delay(FIRST_FRAME_POLL_INTERVAL_MILLIS)
        }

        return true
    }

    // Without this the layer glides to its new size with the system's default animation while a list scrolls.
    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        playerLayer.frame = bounds
        CATransaction.commit()
    }
}
