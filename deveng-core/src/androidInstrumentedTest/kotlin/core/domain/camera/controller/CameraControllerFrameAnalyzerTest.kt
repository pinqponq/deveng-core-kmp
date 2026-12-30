package core.domain.camera.controller

import android.Manifest
import android.graphics.PixelFormat
import android.os.Looper
import android.util.Size
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.PreviewView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import core.domain.camera.analysis.AndroidCameraFrame
import core.domain.camera.analysis.CameraFrameAnalyzer
import core.domain.camera.analysis.FrameAnalysisOutputFormat
import core.domain.camera.enums.AspectRatio
import core.domain.camera.enums.CameraDeviceType
import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.FlashMode
import core.domain.camera.enums.ImageFormat
import core.domain.camera.enums.QualityPrioritization
import core.domain.camera.enums.TorchMode
import core.domain.camera.scanner.QrScannerConfig
import core.domain.camera.scanner.QrScannerPlugin
import core.domain.camera.state.CameraConfiguration
import core.domain.camera.state.CameraKStateHolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private val TIMEOUT = 30.seconds

/** Needs a device or emulator with a back camera. */
@RunWith(AndroidJUnit4::class)
class CameraControllerFrameAnalyzerTest {
    @Before
    fun grantCameraPermission() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, Manifest.permission.CAMERA)
    }

    @Test
    fun registerFrameAnalyzer_onAnOpenCamera_deliversFrames() = withOpenCamera { controller ->
        val frameFormat = CompletableDeferred<Int>()

        controller.register(analyzer = FormatAnalyzer(), onResult = frameFormat::complete)

        assertEquals(PixelFormat.RGBA_8888, frameFormat.await())
    }

    @Test
    fun unregisterFrameAnalyzer_fromTheAnalysisThread_removesTheUseCaseAndClosesTheAnalyzer() = withOpenCamera { controller ->
        val analyzer = FormatAnalyzer()
        val closed = CompletableDeferred<Unit>()

        controller.register(
            analyzer = analyzer,
            onResult = { controller.unregisterFrameAnalyzer(analyzer) },
            onClosed = { closed.complete(Unit) },
        )

        closed.await()
        assertNull(controller.imageAnalyzer)
    }

    @Test
    fun registerFrameAnalyzer_withTheSettingsInUse_keepsTheUseCase() = withOpenCamera { controller ->
        controller.register(analyzer = FormatAnalyzer())
        val imageAnalyzer = assertNotNull(controller.imageAnalyzer)
        val frameFormat = CompletableDeferred<Int>()

        controller.register(analyzer = FormatAnalyzer(), onResult = frameFormat::complete)

        frameFormat.await()
        assertSame(imageAnalyzer, controller.imageAnalyzer)
    }

    @Test
    fun registerFrameAnalyzer_afterUnregisteringTheLastOne_deliversFramesAgain() = withOpenCamera { controller ->
        repeat(times = 2) {
            val analyzer = FormatAnalyzer()
            val frameFormat = CompletableDeferred<Int>()
            controller.register(analyzer = analyzer, onResult = frameFormat::complete)
            frameFormat.await()
            controller.unregisterFrameAnalyzer(analyzer)
        }
    }

    @Test
    fun registerFrameAnalyzer_withAnotherFormat_failsAndKeepsTheFirstAnalyzer() = withOpenCamera { controller ->
        val frameFormat = CompletableDeferred<Int>()
        controller.register(analyzer = FormatAnalyzer(), onResult = frameFormat::complete)

        assertFailsWith<IllegalStateException> {
            controller.register(analyzer = FormatAnalyzer(), outputImageFormat = FrameAnalysisOutputFormat.YUV_420_888)
        }

        frameFormat.await()
    }

    @Test
    fun registerFrameAnalyzer_withAnotherResolution_failsAndKeepsTheFirstAnalyzer() = withOpenCamera { controller ->
        val frameFormat = CompletableDeferred<Int>()
        controller.register(analyzer = FormatAnalyzer(), onResult = frameFormat::complete, targetResolution = Size(640, 360))

        assertFailsWith<IllegalStateException> {
            controller.register(analyzer = FormatAnalyzer(), targetResolution = Size(1280, 720))
        }

        frameFormat.await()
    }

    @Test
    fun registerImageAnalyzer_nextToAnRgbaAnalyzer_failsAndKeepsTheFirstAnalyzer() = withOpenCamera { controller ->
        val frameFormat = CompletableDeferred<Int>()
        controller.register(analyzer = FormatAnalyzer(), onResult = frameFormat::complete)

        assertFailsWith<IllegalStateException> { controller.registerImageAnalyzer { imageProxy -> imageProxy.close() } }
        withContext(Dispatchers.Default) { controller.registerImageAnalyzer { imageProxy -> imageProxy.close() } }

        frameFormat.await()
    }

    @Test
    fun openCamera_withoutAnAnalyzer_doesNotAnalyzeFrames() = withOpenCamera { controller ->
        assertNull(controller.imageAnalyzer)
    }

    @Test
    fun registerImageAnalyzer_alone_getsDefaultSizedFramesOnTheMainThread() = withOpenCamera { controller ->
        val isOnMainThread = CompletableDeferred<Boolean>()

        controller.registerImageAnalyzer { imageProxy ->
            imageProxy.close()
            isOnMainThread.complete(Looper.myLooper() == Looper.getMainLooper())
        }

        assertTrue(isOnMainThread.await())
        assertEquals(
            ImageAnalysis.Builder().build().resolutionSelector?.aspectRatioStrategy,
            controller.imageAnalyzer?.resolutionSelector?.aspectRatioStrategy,
        )
    }

    @Test
    fun registerImageAnalyzer_fromABackgroundThread_deliversFrames() = withOpenCamera { controller ->
        val frameReceived = CompletableDeferred<Unit>()

        withContext(Dispatchers.Default) {
            controller.registerImageAnalyzer { imageProxy ->
                imageProxy.close()
                frameReceived.complete(Unit)
            }
        }

        frameReceived.await()
    }

    @Test
    fun attachQrScannerPlugin_nextToAnRgbaAnalyzer_keepsTheAppAndTheFirstAnalyzerRunning() = withOpenCamera { controller ->
        val pluginErrors = mutableListOf<Throwable>()
        val pluginJob = Job()
        val stateHolder = CameraKStateHolder(
            cameraConfiguration = CameraConfiguration(),
            controllerFactory = { controller },
            coroutineScope = CoroutineScope(
                Dispatchers.Main + pluginJob + CoroutineExceptionHandler { _, error -> pluginErrors += error },
            ),
        )

        stateHolder.initialize()
        val frameFormats = Channel<Int>(Channel.CONFLATED)
        controller.register(analyzer = FormatAnalyzer(), onResult = { frameFormat -> frameFormats.trySend(frameFormat) })

        stateHolder.attachPlugin(QrScannerPlugin(QrScannerConfig()))
        pluginJob.children.forEach { pluginLaunch -> pluginLaunch.join() }

        assertEquals(emptyList(), pluginErrors)
        frameFormats.tryReceive()
        frameFormats.receive()
    }

    @Test
    fun registerFrameAnalyzer_fromABackgroundThread_fails() = withOpenCamera { controller ->
        withContext(Dispatchers.Default) {
            assertFailsWith<IllegalStateException> { controller.register(analyzer = FormatAnalyzer()) }
        }
    }

    private fun CameraController.register(
        analyzer: CameraFrameAnalyzer<Int>,
        onResult: (Int) -> Unit = {},
        outputImageFormat: FrameAnalysisOutputFormat = FrameAnalysisOutputFormat.RGBA_8888,
        targetResolution: Size? = null,
        onClosed: () -> Unit = {},
    ) = registerFrameAnalyzer(
        analyzer = analyzer,
        onResult = onResult,
        onError = { error -> throw error },
        outputImageFormat = outputImageFormat,
        targetResolution = targetResolution,
        onClosed = onClosed,
    )

    /** Runs [test] on the main thread with an open camera. */
    private fun withOpenCamera(test: suspend (CameraController) -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            lateinit var activity: ComponentActivity
            scenario.onActivity { activity = it }
            runBlocking {
                withTimeout(TIMEOUT) {
                    withContext(Dispatchers.Main) {
                        val previewView = PreviewView(activity)
                        activity.setContentView(
                            FrameLayout(activity).apply {
                                addView(previewView, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            },
                        )

                        val controller = createController(activity)
                        val cameraReady = CompletableDeferred<Unit>()
                        controller.bindCamera(previewView) { cameraReady.complete(Unit) }
                        cameraReady.await()
                        try {
                            test(controller)
                        } finally {
                            controller.stopSession()
                            controller.cleanup()
                        }
                    }
                }
            }
        }
    }

    private fun createController(activity: ComponentActivity) = CameraController(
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

    private class FormatAnalyzer : CameraFrameAnalyzer<Int> {
        override suspend fun analyze(frame: AndroidCameraFrame): Int = frame.format
    }
}
