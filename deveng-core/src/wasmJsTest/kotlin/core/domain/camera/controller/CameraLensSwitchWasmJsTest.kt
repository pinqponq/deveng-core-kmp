@file:OptIn(ExperimentalWasmJsInterop::class)

package core.domain.camera.controller

import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import org.w3c.dom.HTMLVideoElement

class CameraLensSwitchWasmJsTest {

    private val controller: CameraController = WasmCameraControllerBuilder()
        .setCameraLens(CameraLens.BACK)
        .setImageFormat(ImageFormat.JPEG)
        .setDirectory(Directory.PICTURES)
        .build()

    @BeforeTest
    fun replaceCameraWithPendingRequest() {
        replaceGetUserMediaWithPendingRequest()
    }

    @AfterTest
    fun tearDown() {
        controller.cleanup()
        restoreGetUserMediaAfterPendingRequest()
    }

    @Test
    fun toggleCameraLens_whileTheNewCameraOpens_removesTheOldStreamFromTheVideo() = runTest {
        setEmptyStream(controller.video)
        assertTrue(hasStream(controller.video))

        controller.toggleCameraLens()

        withContext(Dispatchers.Default) {
            withTimeout(5.seconds) { while (hasStream(controller.video)) delay(10.milliseconds) }
        }
    }
}

private fun setEmptyStream(video: HTMLVideoElement): Unit = js("{ video.srcObject = new MediaStream(); }")

private fun hasStream(video: HTMLVideoElement): Boolean = js("video.srcObject !== null")

private fun replaceGetUserMediaWithPendingRequest(): Unit = js(
    "{ const media = navigator.mediaDevices; globalThis.devengPendingOriginalGetUserMedia = media.getUserMedia; media.getUserMedia = () => new Promise(() => {}); }",
)

private fun restoreGetUserMediaAfterPendingRequest(): Unit = js(
    "{ navigator.mediaDevices.getUserMedia = globalThis.devengPendingOriginalGetUserMedia; }",
)
