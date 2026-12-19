package core.domain.camera.controller

import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CameraPreviewMirrorWasmJsTest {

    private val controllerList = mutableListOf<CameraController>()

    @AfterTest
    fun cleanUpControllers() {
        controllerList.forEach { controller -> controller.cleanup() }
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
    }
}
