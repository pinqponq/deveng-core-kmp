package core.domain.camera.controller

import androidx.compose.ui.graphics.toPixelMap
import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import core.domain.camera.result.ImageCaptureResult
import core.util.web.ViewportBounds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.js.JsAny
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import org.w3c.dom.HTMLVideoElement

class CameraPreviewMirrorWasmJsTest {

    private val controllerList = mutableListOf<CameraController>()

    @BeforeTest
    fun rememberGetUserMedia() {
        storeOriginalGetUserMedia()
    }

    @AfterTest
    fun cleanUpControllers() {
        controllerList.forEach { controller -> controller.cleanup() }
        restoreGetUserMedia()
    }

    @Test
    fun previewVideoStyle_mirrored_flipsThePreviewHorizontally() {
        assertTrue(wasmPreviewVideoStyle(isMirrored = true).contains(MIRROR_TRANSFORM))
    }

    @Test
    fun previewVideoStyle_notMirrored_keepsThePreviewUnflipped() {
        assertFalse(wasmPreviewVideoStyle(isMirrored = false).contains(MIRROR_TRANSFORM))
    }

    @Test
    fun previewVideoStyle_mirroredOrNot_keepsTheFullViewportLayout() {
        listOf(true, false).forEach { isMirrored ->
            assertTrue(wasmPreviewVideoStyle(isMirrored).contains(FULL_VIEWPORT_LAYOUT))
        }
    }

    @Test
    fun controller_builtWithFrontLens_mirrorsThePreviewVideo() {
        val controller = buildController(CameraLens.FRONT)

        assertTrue(controller.video.previewStyle().contains(MIRROR_TRANSFORM))
    }

    @Test
    fun controller_builtWithBackLens_doesNotMirrorThePreviewVideo() {
        val controller = buildController(CameraLens.BACK)

        assertFalse(controller.video.previewStyle().contains(MIRROR_TRANSFORM))
    }

    @Test
    fun startSession_backLensOnACameraWithoutAFacingMode_mirrorsThePreview() = runTest {
        replaceGetUserMediaWithCamera(facingMode = null)
        val controller = buildController(CameraLens.BACK)

        controller.startSession()

        awaitPreviewStyle(controller) { style -> style.contains(MIRROR_TRANSFORM) }
    }

    @Test
    fun startSession_backLensOnACameraWithoutAFacingMode_keepsTheRequestedLens() = runTest {
        replaceGetUserMediaWithCamera(facingMode = null)
        val controller = buildController(CameraLens.BACK)

        controller.startSession()

        awaitPreviewStyle(controller) { style -> style.contains(MIRROR_TRANSFORM) }
        assertEquals(CameraLens.BACK, controller.getCameraLens())
    }

    @Test
    fun startSession_backLensOnAUserFacingCamera_mirrorsThePreview() = runTest {
        replaceGetUserMediaWithCamera(facingMode = FACING_MODE_USER)
        val controller = buildController(CameraLens.BACK)

        controller.startSession()

        awaitPreviewStyle(controller) { style -> style.contains(MIRROR_TRANSFORM) }
    }

    @Test
    fun startSession_frontLensOnACameraThatFacesAway_unflipsThePreview() = runTest {
        replaceGetUserMediaWithCamera(facingMode = FACING_MODE_ENVIRONMENT)
        val controller = buildController(CameraLens.FRONT)

        controller.startSession()

        awaitPreviewStyle(controller) { style -> !style.contains(MIRROR_TRANSFORM) }
    }

    @Test
    fun startSession_streamWithoutAVideoTrack_mirrorsThePreview() = runTest {
        replaceGetUserMediaWithEmptyStream()
        val controller = buildController(CameraLens.BACK)

        controller.startSession()

        awaitPreviewStyle(controller) { style -> style.contains(MIRROR_TRANSFORM) }
    }

    @Test
    fun updatePreviewBounds_afterAUserFacingCameraOpened_keepsThePreviewMirrored() = runTest {
        replaceGetUserMediaWithCamera(facingMode = null)
        val controller = buildController(CameraLens.BACK)
        controller.startSession()
        awaitPreviewStyle(controller) { style -> style.contains(MIRROR_TRANSFORM) }

        controller.updatePreviewBounds(ViewportBounds(left = 10.0, top = 20.0, width = 300.0, height = 400.0))

        val style = controller.video.previewStyle()
        assertTrue(style.contains("width:300"))
        assertTrue(style.contains(MIRROR_TRANSFORM))
    }

    @Test
    fun takePicture_whileThePreviewIsMirrored_keepsTheCameraOrientation() = runTest {
        replaceGetUserMediaWithCamera(facingMode = null)
        val controller = buildController(CameraLens.BACK)
        controller.startSession()
        awaitPreviewStyle(controller) { style -> style.contains(MIRROR_TRANSFORM) }
        awaitFirstFrame(controller.video)

        val result = assertIs<ImageCaptureResult.Success>(controller.takePictureToFile())

        val pixels = checkNotNull(result.bitmap) { "The photo has no bitmap" }.toPixelMap()
        val leftColor = pixels[pixels.width / 4, pixels.height / 2]
        val rightColor = pixels[pixels.width * 3 / 4, pixels.height / 2]
        assertTrue(leftColor.red > leftColor.blue, "The red left half of the camera is on the left of the photo")
        assertTrue(rightColor.blue > rightColor.red, "The blue right half of the camera is on the right of the photo")
    }

    @Test
    fun toggleCameraLens_fromTheBackToTheFrontCamera_mirrorsThePreviewOfTheNewStream() = runTest {
        replaceGetUserMediaWithPhoneCameras()
        val controller = buildController(CameraLens.BACK)

        controller.toggleCameraLens()

        awaitPreviewStyle(controller) { style -> style.contains(MIRROR_TRANSFORM) }
    }

    @Test
    fun toggleCameraLens_fromTheFrontToTheBackCamera_unflipsThePreviewOfTheNewStream() = runTest {
        replaceGetUserMediaWithPhoneCameras()
        val controller = buildController(CameraLens.FRONT)

        controller.toggleCameraLens()

        awaitPreviewStyle(controller) { style -> !style.contains(MIRROR_TRANSFORM) }
    }

    private suspend fun awaitPreviewStyle(controller: CameraController, isExpected: (String) -> Boolean) {
        val video = controller.video
        val expectedStyleSet = CompletableDeferred<Unit>()
        val styleObserver = observeStyleChanges(video) {
            if (isExpected(video.previewStyle())) expectedStyleSet.complete(Unit)
        }
        try {
            if (isExpected(video.previewStyle())) expectedStyleSet.complete(Unit)
            withContext(Dispatchers.Default) {
                withTimeout(PREVIEW_WAIT_TIMEOUT_MILLISECONDS) { expectedStyleSet.await() }
            }
        } finally {
            disconnectObserver(styleObserver)
        }
    }

    private suspend fun awaitFirstFrame(video: HTMLVideoElement) {
        val firstFrameShown = CompletableDeferred<Unit>()
        requestFirstFrame(video) { firstFrameShown.complete(Unit) }
        withContext(Dispatchers.Default) {
            withTimeout(PREVIEW_WAIT_TIMEOUT_MILLISECONDS) { firstFrameShown.await() }
        }
    }

    private fun HTMLVideoElement.previewStyle(): String = getAttribute(STYLE_ATTRIBUTE).orEmpty()

    private fun buildController(lens: CameraLens): CameraController {
        val controller = WasmCameraControllerBuilder()
            .setCameraLens(lens)
            .setImageFormat(ImageFormat.JPEG)
            .setDirectory(Directory.PICTURES)
            .build()
        controllerList.add(controller)
        return controller
    }

    private companion object {
        const val MIRROR_TRANSFORM = "transform:scaleX(-1)"
        const val FULL_VIEWPORT_LAYOUT = "width:100vw;height:100vh;object-fit:cover"
        const val STYLE_ATTRIBUTE = "style"
        const val FACING_MODE_USER = "user"
        const val FACING_MODE_ENVIRONMENT = "environment"
        const val PREVIEW_WAIT_TIMEOUT_MILLISECONDS = 3_000L
    }
}

private fun storeOriginalGetUserMedia(): Unit = js(
    "{ globalThis.devengOriginalGetUserMedia = navigator.mediaDevices.getUserMedia; }",
)

/** A computer has one camera, so it answers a request for the front and for the back camera with the same one. */
private fun replaceGetUserMediaWithCamera(facingMode: String?): Unit = js(
    """{
        navigator.mediaDevices.getUserMedia = () => {
            const canvas = document.createElement('canvas');
            canvas.width = 64;
            canvas.height = 48;
            const context = canvas.getContext('2d');
            const draw = () => {
                context.fillStyle = 'red';
                context.fillRect(0, 0, 32, 48);
                context.fillStyle = 'blue';
                context.fillRect(32, 0, 32, 48);
            };
            draw();
            const stream = canvas.captureStream(30);
            const track = stream.getVideoTracks()[0];
            const drawing = setInterval(draw, 30);
            const stopTrack = track.stop.bind(track);
            track.stop = () => { clearInterval(drawing); stopTrack(); };
            track.getSettings = () => facingMode ? { facingMode: facingMode } : {};
            return Promise.resolve(stream);
        };
    }""",
)

private fun replaceGetUserMediaWithPhoneCameras(): Unit = js(
    """{
        navigator.mediaDevices.getUserMedia = (constraints) => {
            const stream = document.createElement('canvas').captureStream();
            stream.getVideoTracks()[0].getSettings = () => ({ facingMode: constraints.video.facingMode });
            return Promise.resolve(stream);
        };
    }""",
)

private fun replaceGetUserMediaWithEmptyStream(): Unit = js(
    "{ navigator.mediaDevices.getUserMedia = () => Promise.resolve(new MediaStream()); }",
)

private fun requestFirstFrame(video: HTMLVideoElement, onFrame: () -> Unit): Unit = js(
    "{ video.requestVideoFrameCallback(() => onFrame()); }",
)

private fun restoreGetUserMedia(): Unit = js(
    "{ navigator.mediaDevices.getUserMedia = globalThis.devengOriginalGetUserMedia; }",
)

private fun observeStyleChanges(video: HTMLVideoElement, onStyleChanged: () -> Unit): JsAny = js(
    "{ const observer = new MutationObserver(() => onStyleChanged()); observer.observe(video, { attributes: true, attributeFilter: ['style'] }); return observer; }",
)

private fun disconnectObserver(observer: JsAny): Unit = js("{ observer.disconnect(); }")
