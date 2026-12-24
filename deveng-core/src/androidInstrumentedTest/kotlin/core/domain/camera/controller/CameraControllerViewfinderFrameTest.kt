package core.domain.camera.controller

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.view.PreviewView
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.graphics.green
import androidx.lifecycle.lifecycleScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import core.domain.camera.enums.AspectRatio
import core.domain.camera.enums.CameraDeviceType
import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.FlashMode
import core.domain.camera.enums.ImageFormat
import core.domain.camera.enums.QualityPrioritization
import core.domain.camera.enums.StillCaptureMode
import core.domain.camera.enums.TorchMode
import core.domain.camera.result.ImageCaptureResult
import core.domain.camera.result.PhotoCaptureTimeoutException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.completeWith
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Needs a device or emulator with a back and a front camera. */
@RunWith(AndroidJUnit4::class)
class CameraControllerViewfinderFrameTest {

    @Before
    fun grantCameraPermission() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).forEach { permission ->
            instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, permission)
        }
    }

    @Test
    fun takePictureToFile_withViewfinderFrame_returnsTheCameraPictureWithoutTheEmptyBars() = withBoundCamera { controller ->
        controller.setStillCaptureModeOverride(StillCaptureMode.VIEWFINDER_FRAME)

        val photo = assertIs<ImageCaptureResult.Success>(controller.takePictureToFile())

        val savedPhoto = BitmapFactory.decodeByteArray(photo.byteArray, 0, photo.byteArray.size)
        val thumbnail = assertNotNull(photo.bitmap).asAndroidBitmap()
        assertEquals(thumbnail.width to thumbnail.height, savedPhoto.width to savedPhoto.height)
        val longSide = maxOf(savedPhoto.width, savedPhoto.height).toFloat()
        val shortSide = minOf(savedPhoto.width, savedPhoto.height).toFloat()
        assertTrue(abs(longSide / shortSide - WIDE_PICTURE_RATIO) < RATIO_TOLERANCE, "${savedPhoto.width}x${savedPhoto.height}")
        assertTrue(controller.isAcceptingPhotoCapture)
    }

    @Test
    fun takePictureToFile_withTheFrontCamera_mirrorsTheSavedPhotoButNotTheThumbnail() = withBoundCamera(CameraLens.FRONT) { controller ->
        controller.setStillCaptureModeOverride(StillCaptureMode.VIEWFINDER_FRAME)

        val photo = assertIs<ImageCaptureResult.Success>(controller.takePictureToFile())

        val savedPhoto = BitmapFactory.decodeByteArray(photo.byteArray, 0, photo.byteArray.size)
        val thumbnail = assertNotNull(photo.bitmap).asAndroidBitmap()
        assertTrue(savedPhoto.averageDifference(thumbnail.mirroredHorizontally()) < MAX_JPEG_DIFFERENCE)
    }

    @Test
    fun takePictureToFile_whenTheViewfinderNeverStarts_returnsATimeoutAndTakesTheNextPhoto() =
        withBoundCamera(isViewfinderOnScreen = false) { controller ->
            controller.setStillCaptureModeOverride(StillCaptureMode.VIEWFINDER_FRAME)

            val result = assertIs<ImageCaptureResult.Error>(controller.takePictureToFile())

            assertIs<PhotoCaptureTimeoutException>(result.exception)
            assertTrue(controller.isAcceptingPhotoCapture)
        }

    @Test
    fun getCameraSessionDetails_withABoundCamera_reportsTheCameraAndTheViewfinder() = withBoundCamera { controller ->
        controller.setStillCaptureModeOverride(StillCaptureMode.VIEWFINDER_FRAME)
        controller.takePictureToFile()

        val details = controller.getCameraSessionDetails()

        assertEquals("OPEN", details["cameraState"])
        assertEquals("STREAMING", details["viewfinderState"])
        assertTrue("cameraId" in details && "photoSize" in details && "hardwareLevel" in details)
    }

    private fun Bitmap.averageDifference(other: Bitmap): Double {
        val differences = (0 until height step PIXEL_STEP).flatMap { y ->
            (0 until width step PIXEL_STEP).map { x -> abs(getPixel(x, y).green - other.getPixel(x, y).green) }
        }
        return differences.average()
    }

    private fun withBoundCamera(
        lens: CameraLens = CameraLens.BACK,
        isViewfinderOnScreen: Boolean = true,
        test: suspend (CameraController) -> Unit,
    ) {
        val testResult = CompletableDeferred<Unit>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val previewView = PreviewView(activity).apply {
                    scaleType = PreviewView.ScaleType.FIT_END
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
                val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
                if (isViewfinderOnScreen) activity.setContentView(previewView, FrameLayout.LayoutParams(matchParent, matchParent))
                val controller = cameraController(activity, lens)
                val cameraReady = CompletableDeferred<Unit>()
                controller.bindCamera(previewView) { cameraReady.complete(Unit) }
                activity.lifecycleScope.launch {
                    testResult.completeWith(
                        runCatching {
                            cameraReady.await()
                            test(controller)
                        },
                    )
                }
            }
            runBlocking { withTimeout(CAMERA_TEST_TIMEOUT) { testResult.await() } }
        }
    }

    private fun cameraController(activity: ComponentActivity, lens: CameraLens) = CameraController(
        context = activity,
        lifecycleOwner = activity,
        flashMode = FlashMode.OFF,
        torchMode = TorchMode.OFF,
        cameraLens = lens,
        imageFormat = ImageFormat.JPEG,
        qualityPriority = QualityPrioritization.QUALITY,
        directory = Directory.PICTURES,
        cameraDeviceType = CameraDeviceType.WIDE_ANGLE,
        returnFilePath = false,
        aspectRatio = AspectRatio.RATIO_16_9,
        plugins = mutableListOf(),
    )

    private companion object {
        const val WIDE_PICTURE_RATIO = 16f / 9f
        const val PIXEL_STEP = 16
        const val MAX_JPEG_DIFFERENCE = 8.0
        const val RATIO_TOLERANCE = 0.02f
        val CAMERA_TEST_TIMEOUT = 20.seconds
    }
}
