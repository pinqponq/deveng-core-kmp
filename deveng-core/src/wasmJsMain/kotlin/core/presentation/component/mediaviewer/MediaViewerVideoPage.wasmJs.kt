@file:OptIn(ExperimentalWasmJsInterop::class)

package core.presentation.component.mediaviewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import core.domain.camera.ensureWasmCameraBootstrap
import core.presentation.component.mediaviewer.internal.VideoControls
import core.presentation.component.mediaviewer.internal.VideoPlaybackState
import core.presentation.component.mediaviewer.internal.VideoSeekPosition
import core.util.CustomLogger
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.browser.document
import kotlinx.coroutines.delay
import org.w3c.dom.HTMLVideoElement

private const val PLAYBACK_POLL_INTERVAL_MILLIS = 200L
private const val VIDEO_BEHIND_CANVAS_Z_INDEX = "-1"

/**
 * Notified when [MediaViewerVideoPage] creates its HTML5 `<video>` element on the web, e.g. to attach
 * an app's own diagnostics listeners. Provide it with [LocalWebVideoElementObserver].
 */
fun interface WebVideoElementObserver {
    fun onVideoElementCreated(mediaId: Int, videoElement: HTMLVideoElement)
}

val LocalWebVideoElementObserver = staticCompositionLocalOf<WebVideoElementObserver?> { null }

/**
 * Web video page backed by a native HTML5 `<video>` element.
 *
 * The bundled Shaka-based player cannot decode progressive MP4 files (it parses an empty
 * codec string and yields zero playable tracks), so the frame never renders. A native
 * `<video>` element plays these files without any MSE/codec negotiation.
 *
 * The element lives outside the Compose canvas, so its viewport rectangle is kept in sync
 * with the composable's bounds. Bounds and element creation arrive in either order, so the
 * latest bounds are cached and re-applied whenever the element appears.
 *
 * The element is mounted on `document.documentElement`, not `document.body`: `ComposeViewport`
 * makes `<body>` a shadow host without a `<slot>`, so a child of the body is never drawn. The
 * element sits behind the canvas and this composable clears its own bounds with `BlendMode.Clear`,
 * the same way the camera preview does. Compose content drawn over the page (a viewer's header, a
 * menu, a dialog) then stays visible on top of the video. The browser's own controls would sit
 * behind the canvas too, where they cannot be clicked, so [VideoControls] replaces them.
 * An ancestor that is drawn offscreen first (`Modifier.alpha` below 1, an offscreen compositing
 * strategy) keeps the clear inside its own layer and hides the video. An ancestor that only moves or
 * scales the page is fine.
 */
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
    val density = LocalDensity.current.density
    val videoElementObserver = LocalWebVideoElementObserver.current
    val videoSurface = remember { NativeVideoSurface(videoElementObserver) }
    val currentOnPlaybackProgress by rememberUpdatedState(onPlaybackProgress)
    val currentOnPlaybackEnded by rememberUpdatedState(onPlaybackEnded)

    var playbackState by remember(mediaId, videoUrl) { mutableStateOf(VideoPlaybackState()) }

    DisposableEffect(mediaId, videoUrl) {
        videoSurface.attach(
            mediaId = mediaId,
            videoUrl = videoUrl,
            shouldStartPlaying = isActive && !isPlaybackPaused,
        )
        onDispose {
            videoSurface.detach()
        }
    }

    // Bidirectional, unlike isPlaybackPaused below: a reels feed's off-screen neighbors attach
    // with shouldStartPlaying = false, then flip to true once they become the settled page.
    LaunchedEffect(isActive) {
        if (isActive) {
            if (!isPlaybackPaused) {
                videoSurface.resumePlayback()
            }
        } else {
            videoSurface.pausePlayback()
            playbackState = videoSurface.readPlaybackState()
        }
    }

    LaunchedEffect(isPlaybackPaused) {
        if (isPlaybackPaused) {
            videoSurface.pausePlayback()
            playbackState = videoSurface.readPlaybackState()
        }
    }

    LaunchedEffect(seekRequest) {
        val requestedFraction = seekRequest?.fraction ?: return@LaunchedEffect
        videoSurface.seekToFraction(fraction = requestedFraction)
    }

    // Progress is polled rather than driven by `timeupdate`/`ended` listeners, so nothing has to be
    // unregistered from the element: only the page in focus polls, and the loop ends with this effect
    // when the page loses focus or leaves the screen.
    LaunchedEffect(mediaId, videoUrl, isActive) {
        if (!isActive) return@LaunchedEffect
        var hasReportedEnd = false
        while (true) {
            delay(timeMillis = PLAYBACK_POLL_INTERVAL_MILLIS)
            playbackState = videoSurface.readPlaybackState()
            val progress = videoSurface.readProgress() ?: continue
            if (videoSurface.hasEnded()) {
                if (!hasReportedEnd) {
                    hasReportedEnd = true
                    currentOnPlaybackProgress(1f)
                    currentOnPlaybackEnded()
                }
            } else {
                hasReportedEnd = false
                currentOnPlaybackProgress(progress)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawRect(color = Color.Transparent, blendMode = BlendMode.Clear) }
            .semantics { contentDescription = videoContentDescription }
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInWindow()
                // The size in the window, so a scaled ancestor (zoom, swipe-to-dismiss) scales the video too.
                val size = coordinates.localToWindow(
                    Offset(x = coordinates.size.width.toFloat(), y = coordinates.size.height.toFloat()),
                ) - position
                videoSurface.updateBounds(
                    left = (position.x / density).toDouble(),
                    top = (position.y / density).toDouble(),
                    width = (size.x / density).toDouble(),
                    height = (size.y / density).toDouble(),
                )
            },
    ) {
        if (arePlayerControlsVisible) {
            VideoControls(
                playbackState = playbackState,
                onPlayPauseButtonClick = {
                    videoSurface.togglePlayback()
                    playbackState = videoSurface.readPlaybackState()
                },
                onMuteButtonClick = {
                    videoSurface.toggleMute()
                    playbackState = videoSurface.readPlaybackState()
                },
                onSeek = { fraction ->
                    videoSurface.seekToFraction(fraction = fraction)
                    playbackState = videoSurface.readPlaybackState()
                },
            )
        }
    }
}

/**
 * Owns the DOM `<video>` element and keeps it aligned with the composable's viewport bounds.
 */
private class NativeVideoSurface(
    private val videoElementObserver: WebVideoElementObserver?,
) {
    private var element: HTMLVideoElement? = null
    private var mediaId: Int = 0
    private var left = 0.0
    private var top = 0.0
    private var width = 0.0
    private var height = 0.0
    private val seekPosition = VideoSeekPosition()

    fun attach(mediaId: Int, videoUrl: String, shouldStartPlaying: Boolean) {
        this.mediaId = mediaId
        val video = createNativeVideoElement(
            mediaId = mediaId,
            url = videoUrl,
            shouldAutoPlay = shouldStartPlaying,
        )
        element = video
        videoElementObserver?.onVideoElementCreated(mediaId, video)
        ensureWasmCameraBootstrap()
        document.documentElement?.appendChild(video)
        applyBounds(video, left, top, width, height)
        if (shouldStartPlaying) {
            startPlayback(mediaId, video)
        }
    }

    fun updateBounds(left: Double, top: Double, width: Double, height: Double) {
        this.left = left
        this.top = top
        this.width = width
        this.height = height
        element?.let { applyBounds(it, left, top, width, height) }
    }

    fun pausePlayback() {
        element?.pause()
    }

    fun togglePlayback() {
        if (isPlaying()) pausePlayback() else resumePlayback()
    }

    fun toggleMute() {
        element?.let { video -> video.muted = !video.muted }
    }

    fun readPlaybackState(): VideoPlaybackState {
        val video = element ?: return VideoPlaybackState()
        return VideoPlaybackState(
            isPlaying = isPlaying(),
            isMuted = video.muted,
            positionSeconds = video.currentTime.toFloat(),
            durationSeconds = video.duration.takeIf { it.isFinite() && it > 0.0 }?.toFloat(),
        )
    }

    fun hasEnded(): Boolean = element?.ended == true

    /** Elapsed fraction of the video, or null while its duration is still unknown. */
    fun readProgress(): Float? {
        applyPendingSeek()
        val video = element ?: return null
        return seekPosition.progress(currentTimeSeconds = video.currentTime, durationSeconds = video.duration)
    }

    fun seekToFraction(fraction: Float) {
        seekPosition.requestSeek(fraction = fraction)
        applyPendingSeek()
    }

    /** Bidirectional counterpart to [pausePlayback], used when a reels page regains focus. */
    fun resumePlayback() {
        element?.let { startPlayback(mediaId, it) }
    }

    fun detach() {
        element?.let { releaseElement(it) }
        element = null
    }

    private fun isPlaying(): Boolean = element?.let { video -> !video.paused && !video.ended } == true

    private fun applyPendingSeek() {
        val video = element ?: return
        val seekTime = seekPosition.takeSeekTime(durationSeconds = video.duration) ?: return
        video.currentTime = seekTime
    }
}

private fun createNativeVideoElement(
    mediaId: Int,
    url: String,
    shouldAutoPlay: Boolean,
): HTMLVideoElement =
    (document.createElement("video") as HTMLVideoElement).apply {
        src = url
        autoplay = shouldAutoPlay
        setAttribute("playsinline", "")
        setAttribute("preload", "metadata")
        style.position = "fixed"
        style.margin = "0px"
        style.objectFit = "contain"
        style.background = "black"
        style.zIndex = VIDEO_BEHIND_CANVAS_Z_INDEX
        style.setProperty("pointer-events", "none")
        setAttribute("data-media-id", mediaId.toString())
    }

private fun applyBounds(
    video: HTMLVideoElement,
    left: Double,
    top: Double,
    width: Double,
    height: Double,
): Unit = js(
    """
{
    video.style.left = left + 'px';
    video.style.top = top + 'px';
    video.style.width = width + 'px';
    video.style.height = height + 'px';
}
"""
)

private fun startPlayback(mediaId: Int, video: HTMLVideoElement) {
    video.play().catch { error ->
        CustomLogger.log(message = "[NativeVideo] mediaId=$mediaId play() rejected: $error")
        null
    }
}

private fun releaseElement(video: HTMLVideoElement): Unit = js(
    """
{
    video.pause();
    video.removeAttribute('src');
    video.load();
    if (video.parentNode) {
        video.parentNode.removeChild(video);
    }
}
"""
)
