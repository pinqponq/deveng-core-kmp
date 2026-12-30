package core.domain.camera.controller

import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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

    @Test
    fun readCommandOutput_whenTheCommandFails_throwsWithTheExitCode() {
        val javaCommand = File(System.getProperty("java.home"), "bin/java").path

        val exception = assertFailsWith<IOException> { readCommandOutput(command = listOf(javaCommand, "-unknownOption")) }

        assertEquals(expected = "$javaCommand failed with exit code 1", actual = exception.message)
    }
}
