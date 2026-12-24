package core.domain.camera.state

import android.Manifest
import android.app.Instrumentation
import android.content.Intent
import android.media.MediaMetadataRetriever
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import core.domain.camera.compose.CameraFramePreview
import core.domain.camera.compose.rememberCameraKState
import core.domain.camera.enums.CameraLens
import core.domain.camera.video.VideoCaptureResult
import core.domain.camera.video.VideoConfiguration
import java.io.File
import kotlin.math.min
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoRecordingDurationTest {

    private val instrumentation: Instrumentation = InstrumentationRegistry.getInstrumentation()
    private val recordingFolder = File(instrumentation.targetContext.cacheDir, "recording_duration_test")

    @Before
    fun setUp() {
        listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).forEach { permission ->
            instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, permission)
        }
    }

    @After
    fun tearDown() {
        recordingFolder.deleteRecursively()
    }

    @Test
    fun startRecording_withAMaximumDuration_recordsThatLongAfterTheCameraStarted() {
        val recording = recordUntilTheMaximumDuration()

        val metadata = MediaMetadataRetriever().apply { setDataSource(recording.filePath) }
        val durationMillis = metadata.readNumber(MediaMetadataRetriever.METADATA_KEY_DURATION)
        val width = metadata.readNumber(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val height = metadata.readNumber(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        metadata.release()

        assertTrue(durationMillis >= MAX_DURATION_MILLIS - TIMER_STEP_MILLIS, "recorded only $durationMillis ms")
        // CameraFramePreview shows a 9:16 frame on phones, so the file has to have that shape too.
        assertEquals(9f / 16f, min(width, height).toFloat() / maxOf(width, height), absoluteTolerance = 0.01f)
    }

    private fun recordUntilTheMaximumDuration(): VideoCaptureResult.Success {
        val finishedRecording = CompletableDeferred<VideoCaptureResult>()
        val activity = instrumentation.startActivitySync(
            Intent(instrumentation.targetContext, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as ComponentActivity
        instrumentation.runOnMainSync {
            activity.setContent {
                var stateHolder: CameraKStateHolder? = null
                val cameraState by rememberCameraKState(
                    config = CameraConfiguration(cameraLens = CameraLens.BACK),
                    onHolder = { holder -> stateHolder = holder },
                )
                (cameraState as? CameraKState.Ready)?.let { ready ->
                    CameraFramePreview(controller = ready.controller, modifier = Modifier.fillMaxSize())
                    LaunchedEffect(ready.controller) {
                        val holder = checkNotNull(stateHolder)
                        ready.controller.applyCaptureModeSessionPreset(isVideoMode = true)
                        delay(CAMERA_OPEN_MILLIS)
                        holder.startRecording(
                            VideoConfiguration(
                                maxDurationMs = MAX_DURATION_MILLIS,
                                outputDirectory = recordingFolder.path,
                            )
                        )
                        finishedRecording.complete(
                            holder.events.filterIsInstance<CameraKEvent.RecordingStopped>().first().result
                        )
                    }
                }
            }
        }
        return try {
            assertIs<VideoCaptureResult.Success>(
                runBlocking { withTimeout(RECORDING_TIMEOUT_MILLIS) { finishedRecording.await() } }
            )
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }

    private fun MediaMetadataRetriever.readNumber(key: Int): Int = checkNotNull(extractMetadata(key)).toInt()

    private companion object {
        const val MAX_DURATION_MILLIS = 2_000L
        const val TIMER_STEP_MILLIS = 250L
        const val CAMERA_OPEN_MILLIS = 3_000L
        const val RECORDING_TIMEOUT_MILLIS = 60_000L
    }
}
