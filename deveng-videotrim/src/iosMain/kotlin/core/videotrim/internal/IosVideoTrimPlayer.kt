@file:OptIn(ExperimentalForeignApi::class, InternalCoreApi::class)

package core.videotrim.internal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import core.presentation.component.videoplayer.InlineVideoAudioSession
import core.util.InternalCoreApi
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVAsset
import platform.AVFoundation.AVLayerVideoGravityResize
import platform.AVFoundation.AVMediaCharacteristicContainsHDRVideo
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerActionAtItemEndPause
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.AVPlayerTimeControlStatusPaused
import platform.AVFoundation.actionAtItemEnd
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.tracksWithMediaCharacteristic
import platform.AVFoundation.videoComposition
import platform.CoreGraphics.CGRectZero
import platform.CoreMedia.kCMTimeZero
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.QuartzCore.CATransaction
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private const val LONGEST_END_REPORT_MILLIS = 100L

internal class IosVideoTrimPlayer(
    asset: AVAsset,
    private val pictureAspectRatio: Float,
) : VideoTrimPlayer {
    private val item = createStandardColorItem(asset)
    private val player = AVPlayer(playerItem = item).apply { actionAtItemEnd = AVPlayerActionAtItemEndPause }
    private val endObserver = NSNotificationCenter.defaultCenter.addObserverForName(
        name = AVPlayerItemDidPlayToEndTimeNotification,
        `object` = item,
        queue = NSOperationQueue.mainQueue,
    ) { _ -> isAtVideoEnd = true }

    override var isAtVideoEnd: Boolean = false
        private set

    override val positionMillis: Long
        get() = player.currentTime().toMillis()

    // The player also pauses at the end, a moment before it reports the end.
    override val isPaused: Boolean
        get() = player.timeControlStatus == AVPlayerTimeControlStatusPaused &&
            positionMillis < item.duration.toMillis() - LONGEST_END_REPORT_MILLIS

    override fun play() {
        InlineVideoAudioSession.prepareFor(player, isMuted = false)
        player.play()
    }

    override fun pause() {
        player.pause()
        InlineVideoAudioSession.stopSound(player)
    }

    override suspend fun seekTo(positionMillis: Long) {
        isAtVideoEnd = false
        suspendCancellableCoroutine { continuation ->
            player.seekToTime(
                time = positionMillis.toMediaTime(),
                toleranceBefore = kCMTimeZero.readValue(),
                toleranceAfter = kCMTimeZero.readValue(),
            ) { _ ->
                dispatch_async(dispatch_get_main_queue()) { if (continuation.isActive) continuation.resume(Unit) }
            }
        }
    }

    override fun release() {
        NSNotificationCenter.defaultCenter.removeObserver(endObserver)
        pause()
        player.replaceCurrentItemWithPlayerItem(null)
    }

    @Composable
    override fun Picture(backgroundColor: Color, modifier: Modifier) {
        val pictureView = remember { VideoPictureView() }

        // Without a color Compose shows the white window through the view until the first picture is there.
        SideEffect { pictureView.backgroundColor = backgroundColor.toUIColor() }

        DisposableEffect(pictureView) {
            pictureView.playerLayer.player = player
            onDispose { pictureView.playerLayer.player = null }
        }

        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            UIKitView(
                factory = { pictureView },
                modifier = Modifier.aspectRatio(pictureAspectRatio),
                properties = UIKitInteropProperties(interactionMode = null, isNativeAccessibilityEnabled = false),
            )
        }
    }
}

/** An HDR video looks different on an HDR screen than its thumbnails and the new file, which have standard colors. */
internal fun createStandardColorItem(asset: AVAsset): AVPlayerItem = AVPlayerItem(asset = asset).apply {
    if (asset.tracksWithMediaCharacteristic(AVMediaCharacteristicContainsHDRVideo).isNotEmpty()) {
        videoComposition = asset.createStandardColorComposition()
    }
}

private fun Color.toUIColor(): UIColor =
    UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())

private class VideoPictureView : UIView(frame = CGRectZero.readValue()) {
    val playerLayer = AVPlayerLayer()

    init {
        playerLayer.videoGravity = AVLayerVideoGravityResize
        layer.addSublayer(playerLayer)
    }

    // Without this the layer glides to its new size with the system's default animation.
    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        playerLayer.frame = bounds
        CATransaction.commit()
    }
}
