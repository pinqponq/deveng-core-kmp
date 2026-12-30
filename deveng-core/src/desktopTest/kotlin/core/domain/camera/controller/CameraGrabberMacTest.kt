package core.domain.camera.controller

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import java.awt.image.BufferedImage
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CameraGrabberMacTest {
    private val originalOperatingSystemName = System.getProperty(OPERATING_SYSTEM_NAME_PROPERTY)
    private val errorList = mutableListOf<Throwable>()
    private val cameraGrabber = CameraGrabber(
        frameChannel = Channel<BufferedImage>(capacity = Channel.CONFLATED),
        errorHandler = errorList::add,
        macCameraFinder = MacCameraFinder(readCameraReport = { """{ "SPCameraDataType" : [ ] }""" }),
    )

    @BeforeTest
    fun setUp() {
        System.setProperty(OPERATING_SYSTEM_NAME_PROPERTY, "Mac OS X")
    }

    @AfterTest
    fun tearDown() {
        cameraGrabber.stop()
        System.setProperty(OPERATING_SYSTEM_NAME_PROPERTY, originalOperatingSystemName)
    }

    @Test
    fun start_onAMacWithoutACamera_reportsAnErrorAndOpensNothing() = runTest {
        cameraGrabber.start(coroutineScope = backgroundScope)

        assertEquals(expected = listOf("No camera is connected to this Mac"), actual = errorList.map { error -> error.message })
        assertNull(actual = cameraGrabber.grabCurrentFrame())
    }

    private companion object {
        const val OPERATING_SYSTEM_NAME_PROPERTY = "os.name"
    }
}
