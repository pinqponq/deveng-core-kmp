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
import core.domain.camera.result.ImageCaptureResult
import core.domain.camera.result.CameraPreviewStartResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.completeWith
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/** Needs a device or emulator with a back camera. */
@RunWith(AndroidJUnit4::class)
class CameraControllerPreviewStartTest {

    @Before
    fun grantCameraPermission() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).forEach { permission ->
            instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, permission)
        }
    }

    @Test
    fun onPreviewStartResult_whenTheCameraOpensTwice_reportsOneStart() = withBoundCamera { controller, previewView ->
        val started = controller.awaitPreviewStart()
        var laterResultCount = 0
        controller.onPreviewStartResult = { laterResultCount++ }

        controller.setStillCaptureModeOverride(StillCaptureMode.MINIMIZE_LATENCY)
        controller.takePictureToFile()

        assertEquals("STREAMING", started.sessionDetails["viewfinderState"])
        assertEquals(PreviewView.StreamState.STREAMING, previewView.previewStreamState.value)
        assertEquals(0, laterResultCount)
    }

    @Test
    fun onViewfinderRemoved_withAReplacedView_stillReportsTheStart() = withBoundCamera { controller, previewView ->
        controller.onViewfinderRemoved(removedView = PreviewView(previewView.context))

        controller.awaitPreviewStart()
    }

    @Test
    fun onViewfinderRemoved_withTheCurrentView_reportsNoStart() = withBoundCamera { controller, previewView ->
        var resultCount = 0
        controller.onPreviewStartResult = { resultCount++ }

        controller.onViewfinderRemoved(removedView = previewView)
        controller.takePictureToFile()

        assertEquals(0, resultCount)
    }

    @Test
    fun startFromSessionConfiguration_withBasic_takesAPhotoOfTheSameSize() {
        lateinit var fullPhotoSize: String
        withBoundCamera { controller, _ ->
            assertEquals(CameraSessionConfiguration.FULL, controller.awaitPreviewStart().configuration)
            fullPhotoSize = controller.getCameraSessionDetails().getValue("photoSize")
        }

        withBoundCamera(startConfiguration = CameraSessionConfiguration.BASIC) { controller, _ ->
            assertEquals(CameraSessionConfiguration.BASIC, controller.awaitPreviewStart().configuration)
            assertNull(controller.getVendorExtension())
            assertIs<ImageCaptureResult.Success>(controller.takePictureToFile())
            assertEquals(fullPhotoSize, controller.getCameraSessionDetails()["photoSize"])
        }
    }

    private suspend fun CameraController.awaitPreviewStart(): CameraPreviewStartResult.Started {
        val result = CompletableDeferred<CameraPreviewStartResult>()
        onPreviewStartResult = { result.complete(it) }
        return assertIs<CameraPreviewStartResult.Started>(result.await())
    }

    private fun withBoundCamera(
        startConfiguration: CameraSessionConfiguration = CameraSessionConfiguration.FULL,
        test: suspend (CameraController, PreviewView) -> Unit,
    ) {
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
                controller.startFromSessionConfiguration(startConfiguration)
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
        targetResolution = null,
        targetResolutionFront = null,
        // A cold emulator can need longer than the limit of the app.
        previewStartProgress = PreviewStartProgress(blackDurationLimit = CAMERA_TEST_TIMEOUT),
    )

    private companion object {
        val CAMERA_TEST_TIMEOUT = 20.seconds
    }
}
