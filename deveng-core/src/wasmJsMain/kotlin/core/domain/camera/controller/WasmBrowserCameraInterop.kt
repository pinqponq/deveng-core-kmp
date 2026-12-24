package core.domain.camera.controller

import core.domain.camera.enums.CameraLens
import core.util.web.ViewportBounds
import kotlin.js.JsAny
import kotlin.js.unsafeCast
import kotlinx.browser.window
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.CanvasRenderingContext2D

/** Constraints object for front camera (must be single top-level [js] expression). */
internal fun wasmConstraintsUserFacing(): JsAny = js("""({ video: { facingMode: 'user', width: { ideal: 1280 }, height: { ideal: 720 } }, audio: false })""")

/** Constraints object for back camera. */
internal fun wasmConstraintsEnvironmentFacing(): JsAny = js("""({ video: { facingMode: 'environment', width: { ideal: 1920 }, height: { ideal: 1080 } }, audio: false })""")

private const val PREVIEW_VIDEO_FULL_VIEWPORT_LAYOUT = "position:fixed;top:0;left:0;width:100vw;height:100vh;"
private const val PREVIEW_VIDEO_APPEARANCE_STYLE = "object-fit:cover;z-index:-1;pointer-events:none;background:#000;"

private const val PREVIEW_VIDEO_MIRROR_STYLE = "transform:scaleX(-1);"

/**
 * The front camera preview is flipped horizontally so it looks like a mirror, the same way the
 * Android and iOS front camera previews look. Only the preview is flipped: captured photos read
 * the unflipped video frame. Without [bounds] the preview covers the whole browser window.
 */
internal fun wasmPreviewVideoStyle(lens: CameraLens, bounds: ViewportBounds? = null): String {
    val layout = bounds?.let {
        "position:fixed;top:${it.top}px;left:${it.left}px;width:${it.width}px;height:${it.height}px;"
    } ?: PREVIEW_VIDEO_FULL_VIEWPORT_LAYOUT
    val mirror = if (lens == CameraLens.FRONT) PREVIEW_VIDEO_MIRROR_STYLE else ""
    return layout + PREVIEW_VIDEO_APPEARANCE_STYLE + mirror
}

internal external interface WasmJsPromiseLike : JsAny {
    fun then(
        onFulfilled: (JsAny?) -> JsAny?,
        onRejected: (JsAny?) -> JsAny?,
    ): WasmJsPromiseLike?
}

internal external interface WasmJsMediaDevices : JsAny {
    fun getUserMedia(constraints: JsAny): WasmJsPromiseLike
}

internal external interface WasmNavigatorWithMedia : JsAny {
    val mediaDevices: WasmJsMediaDevices?
}

internal external interface WasmHtmlVideoSrc : JsAny {
    var srcObject: JsAny?
    fun play(): WasmJsPromiseLike?
}

internal external interface WasmJsErrorLike : JsAny {
    val message: String?
}

internal fun wasmConstraintsMicrophone(): JsAny = js("({ audio: true, video: false })")

internal fun wasmNavigatorMediaDevices(): WasmJsMediaDevices? =
    window.navigator.unsafeCast<WasmNavigatorWithMedia>().mediaDevices

internal fun wasmSetVideoSrcObject(video: HTMLVideoElement, stream: JsAny) {
    video.unsafeCast<WasmHtmlVideoSrc>().srcObject = stream
}

internal fun wasmVideoPlayPromise(video: HTMLVideoElement): WasmJsPromiseLike? =
    video.unsafeCast<WasmHtmlVideoSrc>().play()

internal fun wasmDrawVideoOnCanvas(canvas: HTMLCanvasElement, video: HTMLVideoElement): Boolean {
    val w = video.videoWidth
    val h = video.videoHeight
    if (w <= 0 || h <= 0) return false
    canvas.width = w
    canvas.height = h
    val ctxRaw = canvas.getContext("2d") ?: return false
    @Suppress("USELESS_IS_CHECK")
    val ctx = ctxRaw as? CanvasRenderingContext2D ?: return false
    ctx.drawImage(video, 0.0, 0.0)
    return true
}

internal fun wasmErrorMessage(err: JsAny?): String {
    if (err == null) return "Unknown error"
    return err.unsafeCast<WasmJsErrorLike>().message?.takeIf { it.isNotBlank() }
        ?: "Error"
}
