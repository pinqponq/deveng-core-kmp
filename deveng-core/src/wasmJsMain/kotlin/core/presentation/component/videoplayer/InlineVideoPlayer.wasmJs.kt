@file:OptIn(ExperimentalWasmJsInterop::class)

package core.presentation.component.videoplayer

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import core.domain.camera.ensureWasmCameraBootstrap
import core.presentation.component.mediaviewer.releaseElement
import core.util.CustomLogger
import core.util.web.ViewportBounds
import core.util.web.clearCanvas
import core.util.web.onViewportBoundsChange
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.browser.document
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event

private const val VIDEO_BEHIND_CANVAS_Z_INDEX = "-1"
private const val FIRST_FRAME_EVENT = "loadeddata"
private const val FAILURE_EVENT = "error"

/**
 * The `<video>` element sits behind the Compose canvas and shows through a part this composable makes transparent.
 * [core.presentation.component.mediaviewer.MediaViewerVideoPage] explains why the bundled player is not used.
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
    val density = LocalDensity.current.density
    val currentOnFirstFrameShown by rememberUpdatedState(onFirstFrameShown)
    val currentOnPlaybackFailed by rememberUpdatedState(onPlaybackFailed)
    val video = remember(videoUrl) { createInlineVideoElement(videoUrl, isMuted, isLooping) }
    val lastBounds = remember { LastBounds() }

    DisposableEffect(video) {
        val reportFirstFrame: (Event) -> Unit = { currentOnFirstFrameShown() }
        val reportFailure: (Event) -> Unit = {
            currentOnPlaybackFailed(IllegalStateException("The browser cannot play the video: ${video.describeError()}"))
        }

        video.addEventListener(FIRST_FRAME_EVENT, reportFirstFrame)
        video.addEventListener(FAILURE_EVENT, reportFailure)
        ensureWasmCameraBootstrap()
        lastBounds.value?.let(video::moveTo)
        document.documentElement?.appendChild(video)
        onDispose {
            video.removeEventListener(FIRST_FRAME_EVENT, reportFirstFrame)
            video.removeEventListener(FAILURE_EVENT, reportFailure)
            releaseElement(video)
        }
    }

    LaunchedEffect(video, isMuted) { video.muted = isMuted }
    LaunchedEffect(video, isLooping) { video.loop = isLooping }
    LaunchedEffect(video, isPlaying) { if (isPlaying) video.playLoggingRefusal() else video.pause() }

    Box(
        modifier = modifier
            .clearCanvas()
            .semantics { contentDescription = videoContentDescription }
            .onViewportBoundsChange(density) { bounds ->
                lastBounds.value = bounds
                video.moveTo(bounds)
            }
    )
}

/** Not a Compose state: a new place moves the element directly and needs no recomposition. */
private class LastBounds {
    var value: ViewportBounds? = null
}

private fun createInlineVideoElement(url: String, isMuted: Boolean, isLooping: Boolean): HTMLVideoElement =
    (document.createElement("video") as HTMLVideoElement).apply {
        src = url
        muted = isMuted
        loop = isLooping
        setAttribute("playsinline", "")
        setAttribute("preload", "auto")
        style.position = "fixed"
        style.margin = "0px"
        style.objectFit = "cover"
        style.zIndex = VIDEO_BEHIND_CANVAS_Z_INDEX
        style.setProperty("pointer-events", "none")
    }

private fun HTMLVideoElement.moveTo(bounds: ViewportBounds) {
    style.left = "${bounds.left}px"
    style.top = "${bounds.top}px"
    style.width = "${bounds.width}px"
    style.height = "${bounds.height}px"
}

private fun HTMLVideoElement.describeError(): String = describeMediaError(this)

private fun describeMediaError(video: HTMLVideoElement): String =
    js("video.error ? video.error.code + ' ' + video.error.message : 'no details'")

private fun HTMLVideoElement.playLoggingRefusal() {
    play().catch { error ->
        CustomLogger.log("[InlineVideoPlayer] play() refused: $error")
        null
    }
}
