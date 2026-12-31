package core.domain.camera.controller

import core.domain.camera.controller.fake.FakeCameraModeGrabber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import java.awt.image.BufferedImage
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CameraGrabberMacModeTest {
    private val originalOperatingSystemName = System.getProperty(OPERATING_SYSTEM_NAME_PROPERTY)
    private val errorList = mutableListOf<Throwable>()
    private val grabberList = mutableListOf<FakeCameraModeGrabber>()

    @BeforeTest
    fun setUp() {
        System.setProperty(OPERATING_SYSTEM_NAME_PROPERTY, "Mac OS X")
    }

    @AfterTest
    fun tearDown() {
        System.setProperty(OPERATING_SYSTEM_NAME_PROPERTY, originalOperatingSystemName)
    }

    @Test
    fun start_withATargetTheCameraDoesNotOffer_opensTheCameraInItsBestKnownMode() = runTest {
        val cameraGrabber = createCameraGrabber(supportedModeList = WEBCAM_MODES, targetResolution = 2160 to 3840)

        cameraGrabber.start(coroutineScope = backgroundScope)
        cameraGrabber.stop()

        assertEquals(expected = CameraMode(width = 1920, height = 1080, frameRate = 30.0), actual = grabberList.last().mode)
        assertTrue(actual = errorList.isEmpty())
    }

    @Test
    fun start_withATargetTheCameraOffers_opensTheTarget() = runTest {
        val cameraGrabber = createCameraGrabber(supportedModeList = WEBCAM_MODES, targetResolution = 1280 to 720)

        cameraGrabber.start(coroutineScope = backgroundScope)
        cameraGrabber.stop()

        assertEquals(expected = CameraMode(width = 1280, height = 720, frameRate = 30.0), actual = grabberList.last().mode)
    }

    @Test
    fun start_withAModeTheCameraRefuses_releasesTheRefusedAttempts() = runTest {
        val cameraGrabber = createCameraGrabber(supportedModeList = WEBCAM_MODES, targetResolution = null)

        cameraGrabber.start(coroutineScope = backgroundScope)

        assertTrue(actual = grabberList.dropLast(n = 1).all(FakeCameraModeGrabber::isReleased))
        assertEquals(expected = false, actual = grabberList.last().isReleased)
        cameraGrabber.stop()
    }

    @Test
    fun start_withNoKnownMode_reportsOneErrorAndReleasesEveryAttempt() = runTest {
        val cameraGrabber = createCameraGrabber(supportedModeList = emptyList(), targetResolution = null)

        cameraGrabber.start(coroutineScope = backgroundScope)

        assertEquals(
            expected = listOf("The camera opens in none of the known resolutions and frame rates"),
            actual = errorList.map { error -> error.message },
        )

        assertTrue(actual = grabberList.all(FakeCameraModeGrabber::isReleased))
    }

    @Test
    fun stop_whileFramesArrive_reportsNoError() = runTest {
        val cameraGrabber = createCameraGrabber(supportedModeList = WEBCAM_MODES, targetResolution = null)
        val frameLoopJob = Job()
        cameraGrabber.start(coroutineScope = CoroutineScope(context = frameLoopJob))

        cameraGrabber.stop()
        frameLoopJob.children.forEach { job -> job.join() }

        assertTrue(actual = errorList.isEmpty())
    }

    @Test
    fun stop_duringARefusedAttempt_triesNoOtherMode() = runTest {
        lateinit var cameraGrabber: CameraGrabber
        cameraGrabber = createCameraGrabber(
            supportedModeList = emptyList(),
            targetResolution = null,
            onStart = { cameraGrabber.stop() },
        )

        cameraGrabber.start(coroutineScope = backgroundScope)

        assertEquals(expected = 1, actual = grabberList.size)
        assertTrue(actual = grabberList.single().isReleased)
    }

    private fun createCameraGrabber(
        supportedModeList: List<CameraMode>,
        targetResolution: Pair<Int, Int>?,
        onStart: () -> Unit = {},
    ) = CameraGrabber(
        frameChannel = Channel<BufferedImage>(capacity = Channel.CONFLATED),
        errorHandler = errorList::add,
        targetResolution = targetResolution,
        frameFlow = null,
        macCameraFinder = MacCameraFinder(readCameraReport = { """{ "SPCameraDataType" : [ { "_name" : "Webcam" } ] }""" }),
        createMacGrabber = { FakeCameraModeGrabber(supportedModeList = supportedModeList, onStart = onStart).also(grabberList::add) },
    )

    private companion object {
        const val OPERATING_SYSTEM_NAME_PROPERTY = "os.name"
        val WEBCAM_MODES = listOf(
            CameraMode(width = 1920, height = 1080, frameRate = 30.0),
            CameraMode(width = 1280, height = 720, frameRate = 30.0),
        )
    }
}
