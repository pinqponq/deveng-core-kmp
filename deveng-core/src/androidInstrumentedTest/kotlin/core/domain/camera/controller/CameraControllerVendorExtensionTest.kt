package core.domain.camera.controller

import android.Manifest
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.view.PreviewView
import androidx.lifecycle.lifecycleScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import core.domain.camera.compose.HeldPreviewPicture
import core.domain.camera.enums.AspectRatio
import core.domain.camera.enums.CameraDeviceType
import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.CameraSessionConfiguration
import core.domain.camera.enums.Directory
import core.domain.camera.enums.FlashMode
import core.domain.camera.enums.ImageFormat
import core.domain.camera.enums.QualityPrioritization
import core.domain.camera.enums.StillCaptureMode
import core.domain.camera.enums.TorchMode
import core.domain.camera.result.CameraPreviewStartResult
import core.domain.camera.result.ImageCaptureResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.completeWith
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Needs a device or emulator with a back camera. */
@RunWith(AndroidJUnit4::class)
class CameraControllerVendorExtensionTest {

    @Before
    fun grantCameraPermission() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).forEach { permission ->
            instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, permission)
        }
    }

    @Test
    fun setStillCaptureModeOverride_withoutTheVendorExtension_takesAPhotoOfTheSameSize() = withBoundCamera { controller, _ ->
        val sizeBefore = controller.getCameraSessionDetails()["photoSize"]

        controller.setStillCaptureModeOverride(StillCaptureMode.MAXIMIZE_QUALITY, isVendorExtensionEnabled = false)

        assertNull(controller.getVendorExtension())
        assertIs<ImageCaptureResult.Success>(controller.takePictureToFile())
        assertEquals(sizeBefore, controller.getCameraSessionDetails()["photoSize"])
    }

    @Test
    fun setStillCaptureModeOverride_whileAnEarlierBindIsStillRunning_waitsForItsOwnBind() = withBoundCamera { controller, previewView ->
        controller.bindCamera(previewView)

        controller.setStillCaptureModeOverride(StillCaptureMode.MINIMIZE_LATENCY)

        assertIs<ImageCaptureResult.Success>(controller.takePictureToFile())
    }

    @Test
    fun setStillCaptureModeOverride_twiceInARow_holdsTheLastPictureUntilTheViewfinderIsLiveAgain() =
        withBoundCamera { controller, previewView ->
            controller.takePictureToFile()
            val heldPicture = HeldPreviewPicture(previewView = previewView)
            controller.onCameraReopening = heldPicture::hold

            controller.setStillCaptureModeOverride(StillCaptureMode.MINIMIZE_LATENCY)
            val pictureOfTheFirstReopening = heldPicture.picture
            controller.setStillCaptureModeOverride(StillCaptureMode.MAXIMIZE_QUALITY)

            assertNotNull(pictureOfTheFirstReopening)
            assertSame(pictureOfTheFirstReopening, heldPicture.picture)
            assertEquals(2, heldPicture.reopeningCount)
            heldPicture.awaitLivePicture()
            assertEquals(PreviewView.StreamState.STREAMING, previewView.previewStreamState.value)
        }

    @Test
    fun setStillCaptureModeOverride_beforeTheEarlierPictureIsDropped_holdsANewPicture() =
        withBoundCamera { controller, previewView ->
            controller.takePictureToFile()
            val heldPicture = HeldPreviewPicture(previewView = previewView)
            controller.onCameraReopening = heldPicture::hold
            controller.setStillCaptureModeOverride(StillCaptureMode.MINIMIZE_LATENCY)
            val pictureOfTheFirstReopening = heldPicture.picture
            heldPicture.awaitLivePicture()

            controller.setStillCaptureModeOverride(StillCaptureMode.MAXIMIZE_QUALITY)
            heldPicture.drop(reopening = 1)

            assertNotNull(heldPicture.picture)
            assertNotSame(pictureOfTheFirstReopening, heldPicture.picture)
            heldPicture.drop(reopening = 2)
            assertNull(heldPicture.picture)
        }

    @Test
    fun setStillCaptureModeOverride_fromACancelledCoroutine_stillOpensTheCameraAgain() =
        withBoundCamera { controller, previewView ->
            controller.takePictureToFile()
            val heldPicture = HeldPreviewPicture(previewView = previewView)
            controller.onCameraReopening = heldPicture::hold

            coroutineScope {
                launch {
                    cancel()
                    controller.setStillCaptureModeOverride(StillCaptureMode.MINIMIZE_LATENCY)
                }
            }

            assertEquals(1, heldPicture.reopeningCount)
            heldPicture.awaitLivePicture()
            assertIs<ImageCaptureResult.Success>(controller.takePictureToFile())
        }

    @Test
    fun getCameraSessionDetails_withABoundCamera_reportsTheCameraAndTheViewfinder() = withBoundCamera { controller, _ ->
        controller.takePictureToFile()

        val details = controller.getCameraSessionDetails()

        assertEquals("OPEN", details["cameraState"])
        assertEquals("STREAMING", details["viewfinderState"])
        assertTrue("cameraId" in details && "photoSize" in details && "hardwareLevel" in details)
    }

    @Test
    fun onPreviewStartResult_withAWorkingCamera_reportsOneStartWithTheFullConfiguration() = withBoundCamera { controller, previewView ->
        val result = CompletableDeferred<CameraPreviewStartResult>()
        controller.onPreviewStartResult = { result.complete(it) }

        val started = assertIs<CameraPreviewStartResult.Started>(result.await())

        assertEquals(CameraSessionConfiguration.FULL, started.configuration)
        assertEquals(PreviewView.StreamState.STREAMING, previewView.previewStreamState.value)
        assertEquals("STREAMING", started.sessionDetails["viewfinderState"])
    }

    private fun withBoundCamera(test: suspend (CameraController, PreviewView) -> Unit) {
        val testResult = CompletableDeferred<Unit>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val previewView = PreviewView(activity).apply {
                    scaleType = PreviewView.ScaleType.FIT_END
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
                val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
                activity.setContentView(previewView, FrameLayout.LayoutParams(matchParent, matchParent))
                val controller = cameraController(activity)
                val cameraReady = CompletableDeferred<Unit>()
                controller.bindCamera(previewView) { cameraReady.complete(Unit) }
                activity.lifecycleScope.launch {
                    testResult.completeWith(
                        runCatching {
                            cameraReady.await()
                            test(controller, previewView)
                        },
                    )
                }
            }
            runBlocking { withTimeout(CAMERA_TEST_TIMEOUT) { testResult.await() } }
        }
    }

    private fun cameraController(activity: ComponentActivity) = CameraController(
        context = activity,
        lifecycleOwner = activity,
        flashMode = FlashMode.OFF,
        torchMode = TorchMode.OFF,
        cameraLens = CameraLens.BACK,
        imageFormat = ImageFormat.JPEG,
        qualityPriority = QualityPrioritization.QUALITY,
        directory = Directory.PICTURES,
        cameraDeviceType = CameraDeviceType.WIDE_ANGLE,
        returnFilePath = false,
        aspectRatio = AspectRatio.RATIO_16_9,
        plugins = mutableListOf(),
    )

    private companion object {
        val CAMERA_TEST_TIMEOUT = 20.seconds
    }
}
