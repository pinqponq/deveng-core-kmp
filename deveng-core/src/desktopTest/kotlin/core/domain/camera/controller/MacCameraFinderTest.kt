package core.domain.camera.controller

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MacCameraFinderTest {

    @Test
    fun hasCamera_withoutAConnectedCamera_returnsFalse() {
        val finder = MacCameraFinder(readCameraReport = { """{ "SPCameraDataType" : [ ] }""" })

        assertFalse(actual = finder.hasCamera())
    }

    @Test
    fun hasCamera_withAConnectedCamera_returnsTrue() {
        val finder = MacCameraFinder(
            readCameraReport = { """{ "SPCameraDataType" : [ { "_name" : "FaceTime HD Camera" } ] }""" }
        )

        assertTrue(actual = finder.hasCamera())
    }
}
