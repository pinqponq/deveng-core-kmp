@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalCoroutinesApi::class)

package core.domain.camera.controller

import core.domain.camera.enums.CameraLens
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import core.domain.camera.video.VideoCaptureResult
import core.domain.camera.video.VideoConfiguration
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

class WebVideoRecordingWasmJsTest {

    private val controller = WasmCameraControllerBuilder()
        .setCameraLens(CameraLens.FRONT)
        .setImageFormat(ImageFormat.JPEG)
        .setDirectory(Directory.PICTURES)
        .build()

    @BeforeTest
    fun setUp() {
        installFakeCamera()
    }

    @AfterTest
    fun tearDown() {
        controller.cleanup()
        removeFakeCamera()
    }

    @Test
    fun stopRecording_afterRecording_returnsAReadableBlobAddress() = runTest {
        openCamera()
        controller.startRecording(VideoConfiguration(enableAudio = false))
        recordUntilDataCanExist()

        val result = assertIs<VideoCaptureResult.Success>(controller.stopRecording())

        assertTrue(result.filePath.startsWith("blob:"))
        assertTrue(result.durationMs >= RECORDING_MILLIS)
    }

    @Test
    fun startRecording_withSound_opensTheMicrophoneAndStopClosesIt() = runTest {
        openCamera()
        controller.startRecording(VideoConfiguration(enableAudio = true))
        realDelay(RECORDING_MILLIS)
        assertEquals("live", microphoneTrackState())

        assertIs<VideoCaptureResult.Success>(controller.stopRecording())

        assertEquals("ended", microphoneTrackState())
    }

    @Test
    fun startRecording_withoutSound_doesNotAskForTheMicrophone() = runTest {
        openCamera()

        controller.startRecording(VideoConfiguration(enableAudio = false))

        assertEquals("none", microphoneTrackState())
    }

    @Test
    fun startRecording_whenTheMicrophoneIsRefused_recordsWithoutSound() = runTest {
        refuseMicrophone()
        openCamera()
        controller.startRecording(VideoConfiguration(enableAudio = true))
        recordUntilDataCanExist()

        assertIs<VideoCaptureResult.Success>(controller.stopRecording())
    }

    @Test
    fun startRecording_withoutAnOpenCamera_failsAndClosesTheMicrophone() = runTest {
        assertFailsWith<IllegalStateException> { controller.startRecording(VideoConfiguration(enableAudio = true)) }

        assertEquals("ended", microphoneTrackState())
    }

    @Test
    fun startRecording_whileRecording_fails() = runTest {
        openCamera()
        controller.startRecording(VideoConfiguration(enableAudio = false))

        assertFailsWith<IllegalStateException> { controller.startRecording(VideoConfiguration(enableAudio = false)) }
    }

    @Test
    fun startRecording_twiceWhileTheBrowserAsksForTheMicrophone_startsOnlyOneRecording() = runTest {
        openCamera()
        val firstStart = async { controller.startRecording(VideoConfiguration(enableAudio = true)) }
        runCurrent()

        assertFailsWith<IllegalStateException> { controller.startRecording(VideoConfiguration(enableAudio = true)) }

        firstStart.await()
        assertEquals("live", microphoneTrackState())
    }

    @Test
    fun toggleCameraLens_whileRecording_keepsTheCamera() = runTest {
        openCamera()
        controller.startRecording(VideoConfiguration(enableAudio = false))

        controller.toggleCameraLens()

        assertEquals(CameraLens.FRONT, controller.getCameraLens())
    }

    @Test
    fun resumeRecording_afterAPause_countsTheTimeAgain() = runTest {
        openCamera()
        controller.startRecording(VideoConfiguration(enableAudio = false))
        controller.awaitRecordedData()
        controller.pauseRecording()
        controller.resumeRecording()
        recordUntilDataCanExist()

        val result = assertIs<VideoCaptureResult.Success>(controller.stopRecording())

        assertTrue(result.durationMs >= RECORDING_MILLIS)
    }

    @Test
    fun startSession_whenTheBrowserRefusesTheCamera_reportsTheFailure() = runTest {
        refuseCamera()

        controller.startSession()

        val failure = withContext(Dispatchers.Default) {
            withTimeout(CAMERA_TIMEOUT_MILLIS) { controller.openFailure.filterNotNull().first() }
        }
        assertEquals("refused", failure.message)
    }

    @Test
    fun stopRecording_withoutARecording_returnsAnError() = runTest {
        assertIs<VideoCaptureResult.Error>(controller.stopRecording())
    }

    @Test
    fun stopSession_whileRecording_closesTheMicrophoneAndEndsTheRecording() = runTest {
        openCamera()
        controller.startRecording(VideoConfiguration(enableAudio = true))

        controller.stopSession()

        assertEquals("ended", microphoneTrackState())
        assertIs<VideoCaptureResult.Error>(controller.stopRecording())
    }

    @Test
    fun stopRecording_afterAPause_leavesThePauseOutOfTheDuration() = runTest {
        openCamera()
        controller.startRecording(VideoConfiguration(enableAudio = false))
        recordUntilDataCanExist()
        controller.pauseRecording()
        realDelay(PAUSE_MILLIS)

        val result = assertIs<VideoCaptureResult.Success>(controller.stopRecording())

        assertTrue(result.durationMs < PAUSE_MILLIS)
    }

    private suspend fun openCamera() {
        controller.startSession()
        withContext(Dispatchers.Default) {
            withTimeout(CAMERA_TIMEOUT_MILLIS) { while (controller.video.videoWidth == 0) delay(POLL_MILLIS) }
        }
    }

    private suspend fun recordUntilDataCanExist() {
        controller.awaitRecordedData()
        realDelay(RECORDING_MILLIS)
    }

    // The fake microphone gives no sound, and the browser reports the start only once every track has data. Recordings
    // with sound therefore wait without awaitRecordedData().
    // The browser's recorder runs in real time, so the virtual time of runTest cannot move it.
    private suspend fun realDelay(millis: Long) = withContext(Dispatchers.Default) { delay(millis) }

    private companion object {
        const val RECORDING_MILLIS = 400L
        const val PAUSE_MILLIS = 1_500L
        const val CAMERA_TIMEOUT_MILLIS = 5_000L
        const val POLL_MILLIS = 20L
    }
}

private fun installFakeCamera(): Unit = js(
    """
{
    const media = navigator.mediaDevices;
    const canvas = document.createElement('canvas');
    canvas.width = 64;
    canvas.height = 48;
    const context = canvas.getContext('2d');
    const audio = new AudioContext();
    const fake = { getUserMedia: media.getUserMedia, audio: audio, microphone: null, isMicrophoneRefused: false, isCameraRefused: false };
    fake.timer = setInterval(() => {
        context.fillStyle = 'rgb(' + (Date.now() % 255) + ',80,80)';
        context.fillRect(0, 0, 64, 48);
    }, 30);
    media.getUserMedia = (constraints) => {
        if (constraints.video && fake.isCameraRefused) return Promise.reject(new Error('refused'));
        if (constraints.video) return Promise.resolve(canvas.captureStream(30));
        if (fake.isMicrophoneRefused) return Promise.reject(new Error('refused'));
        fake.microphone = audio.createMediaStreamDestination().stream;
        return Promise.resolve(fake.microphone);
    };
    globalThis.devengFakeCamera = fake;
}
"""
)

private fun removeFakeCamera(): Unit = js(
    """
{
    const fake = globalThis.devengFakeCamera;
    clearInterval(fake.timer);
    fake.audio.close();
    navigator.mediaDevices.getUserMedia = fake.getUserMedia;
}
"""
)

private fun refuseMicrophone(): Unit = js("{ globalThis.devengFakeCamera.isMicrophoneRefused = true; }")

private fun refuseCamera(): Unit = js("{ globalThis.devengFakeCamera.isCameraRefused = true; }")

private fun microphoneTrackState(): String = js(
    "globalThis.devengFakeCamera.microphone ? globalThis.devengFakeCamera.microphone.getAudioTracks()[0].readyState : 'none'"
)
