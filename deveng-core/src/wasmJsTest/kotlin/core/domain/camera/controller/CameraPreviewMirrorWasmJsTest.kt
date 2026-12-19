package core.domain.camera.controller

import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.js.JsAny
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.w3c.dom.HTMLVideoElement

class CameraPreviewMirrorWasmJsTest {

    private val controllerList = mutableListOf<CameraController>()

    @BeforeTest
    fun replaceCameraWithEmptyStream() {
        replaceGetUserMediaWithEmptyStream()
    }

    @AfterTest
    fun cleanUpControllers() {
        controllerList.forEach { controller -> controller.cleanup() }
        restoreGetUserMedia()
    }

    @Test
    fun previewVideoStyle_frontLens_flipsThePreviewHorizontally() {
        assertTrue(wasmPreviewVideoStyle(CameraLens.FRONT).contains(MIRROR_TRANSFORM))
    }

    @Test
    fun previewVideoStyle_backLens_keepsThePreviewUnflipped() {
        assertFalse(wasmPreviewVideoStyle(CameraLens.BACK).contains(MIRROR_TRANSFORM))
    }

    @Test
    fun previewVideoStyle_bothLenses_keepTheFullViewportLayout() {
        listOf(CameraLens.FRONT, CameraLens.BACK).forEach { lens ->
            assertTrue(wasmPreviewVideoStyle(lens).contains(FULL_VIEWPORT_LAYOUT))
        }
    }

    @Test
    fun controller_builtWithFrontLens_mirrorsThePreviewVideo() {
        val controller = buildController(CameraLens.FRONT)

        assertTrue(controller.video.getAttribute(STYLE_ATTRIBUTE).orEmpty().contains(MIRROR_TRANSFORM))
    }

    @Test
    fun controller_builtWithBackLens_doesNotMirrorThePreviewVideo() {
        val controller = buildController(CameraLens.BACK)

        assertFalse(controller.video.getAttribute(STYLE_ATTRIBUTE).orEmpty().contains(MIRROR_TRANSFORM))
    }

    @Test
    fun controller_switchedFromBackToFront_mirrorsThePreviewOfTheNewStream() = runTest {
        val controller = buildController(CameraLens.BACK)

        controller.toggleCameraLens()

        awaitPreviewStyle(controller) { style -> style.contains(MIRROR_TRANSFORM) }
    }

    @Test
    fun controller_switchedFromFrontToBack_unflipsThePreviewOfTheNewStream() = runTest {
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
                withTimeout(STYLE_WAIT_TIMEOUT_MILLISECONDS) { expectedStyleSet.await() }
            }
        } finally {
            disconnectObserver(styleObserver)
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
        const val STYLE_WAIT_TIMEOUT_MILLISECONDS = 3_000L
    }
}

private fun replaceGetUserMediaWithEmptyStream(): Unit = js(
    "{ const media = navigator.mediaDevices; globalThis.devengOriginalGetUserMedia = media.getUserMedia; media.getUserMedia = () => Promise.resolve(new MediaStream()); }",
)

private fun restoreGetUserMedia(): Unit = js(
    "{ navigator.mediaDevices.getUserMedia = globalThis.devengOriginalGetUserMedia; }",
)

private fun observeStyleChanges(video: HTMLVideoElement, onStyleChanged: () -> Unit): JsAny = js(
    "{ const observer = new MutationObserver(() => onStyleChanged()); observer.observe(video, { attributes: true, attributeFilter: ['style'] }); return observer; }",
)

private fun disconnectObserver(observer: JsAny): Unit = js("{ observer.disconnect(); }")
