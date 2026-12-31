package core.domain.camera.controller

import core.domain.camera.controller.fake.FakeWebcam
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import core.domain.camera.video.VideoCaptureResult
import core.domain.camera.video.VideoConfiguration
import core.domain.camera.video.VideoQuality
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.bytedeco.javacv.FFmpegFrameGrabber
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class CameraControllerCaptureTest {
    private val outputDirectory: File = Files.createTempDirectory("camera-capture-test").toFile()
    private val controller = CameraController(
        plugins = mutableListOf(),
        imageFormat = ImageFormat.JPEG,
        directory = Directory.PICTURES,
        customGrabber = FakeWebcam(frameIntervalMillis = FRAME_INTERVAL_MILLIS),
    )

    @BeforeTest
    fun setUp() = controller.startSession()

    @AfterTest
    fun tearDown() {
        controller.cleanup()
        outputDirectory.deleteRecursively()
    }

    @Test
    fun recording_fromA30FpsCamera_playsAsLongAsItWasRecorded() = runCaptureTest {
        val result = record(configuration = videoConfiguration())

        val videoDurationMs = readVideo(filePath = result.filePath) { video -> video.lengthInTime / MICROS_PER_MILLI }
        assertEquals(
            expected = result.durationMs.toDouble(),
            actual = videoDurationMs.toDouble(),
            absoluteTolerance = DURATION_TOLERANCE_MILLIS,
        )
    }

    @Test
    fun recording_fromA30FpsCamera_keepsEveryFrame() = runCaptureTest {
        val result = record(configuration = videoConfiguration())

        val frameCount = readVideo(filePath = result.filePath) { video -> generateSequence { video.grabImage() }.count() }
        assertTrue(actual = frameCount >= RECORDED_FRAME_COUNT - 1, message = "Only $frameCount frames were recorded")
    }

    @Test
    fun recording_withAPause_leavesThePauseOutOfTheVideo() = runCaptureTest {
        controller.getFrameFlow().first()
        controller.startRecording(configuration = videoConfiguration())
        awaitFrames(count = RECORDED_FRAME_COUNT)
        controller.pauseRecording()
        awaitFrames(count = RECORDED_FRAME_COUNT)
        controller.resumeRecording()
        awaitFrames(count = RECORDED_FRAME_COUNT)
        val result = assertIs<VideoCaptureResult.Success>(value = controller.stopRecording())

        val frameCount = readVideo(filePath = result.filePath) { video -> generateSequence { video.grabImage() }.count() }
        assertTrue(
            actual = frameCount in 2 * RECORDED_FRAME_COUNT - FRAME_COUNT_TOLERANCE..2 * RECORDED_FRAME_COUNT + FRAME_COUNT_TOLERANCE,
            message = "$frameCount frames were recorded",
        )

        assertEquals(
            expected = result.durationMs.toDouble(),
            actual = readVideo(filePath = result.filePath) { video -> video.lengthInTime / MICROS_PER_MILLI }.toDouble(),
            absoluteTolerance = DURATION_TOLERANCE_MILLIS,
        )
    }

    @Test
    fun recording_withoutAnOutputDirectory_goesToTheTemporaryFolder() = runCaptureTest {
        val result = record(configuration = videoConfiguration().copy(outputDirectory = null))

        val video = File(result.filePath)
        val isInTemporaryFolder = video.startsWith(File(System.getProperty("java.io.tmpdir")))
        video.delete()
        assertTrue(actual = isInTemporaryFolder)
    }

    @Test
    fun frames_afterLaterFramesArrive_keepTheirOwnPicture() = runCaptureTest {
        val frameList = controller.getFrameFlow().take(count = 3).toList()

        assertEquals(expected = frameList.size, actual = frameList.map { frame -> frame.getRGB(0, 0) }.distinct().size)
    }

    private suspend fun record(configuration: VideoConfiguration): VideoCaptureResult.Success {
        controller.getFrameFlow().first()
        controller.startRecording(configuration = configuration)
        awaitFrames(count = RECORDED_FRAME_COUNT)
        return assertIs<VideoCaptureResult.Success>(value = controller.stopRecording())
    }

    private suspend fun awaitFrames(count: Int) {
        controller.getFrameFlow().take(count = count).toList()
    }

    private fun videoConfiguration() = VideoConfiguration(
        quality = VideoQuality.SD,
        outputDirectory = outputDirectory.absolutePath,
    )

    private fun <T> readVideo(filePath: String, read: (FFmpegFrameGrabber) -> T): T =
        FFmpegFrameGrabber(filePath).use { video ->
            video.start()
            read(video)
        }

    private fun runCaptureTest(test: suspend () -> Unit) = runBlocking { withTimeout(timeout = CAPTURE_TIMEOUT) { test() } }

    private companion object {
        const val FRAME_INTERVAL_MILLIS = 33L
        const val RECORDED_FRAME_COUNT = 45
        const val FRAME_COUNT_TOLERANCE = 3
        const val MICROS_PER_MILLI = 1000L
        const val DURATION_TOLERANCE_MILLIS = 250.0
        val CAPTURE_TIMEOUT = 30.seconds
    }
}
