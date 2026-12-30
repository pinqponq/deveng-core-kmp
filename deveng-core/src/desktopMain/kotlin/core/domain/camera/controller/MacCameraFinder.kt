package core.domain.camera.controller

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

private const val CAMERA_LIST_KEY = "SPCameraDataType"

/** Asks macOS which cameras are connected. */
class MacCameraFinder(
    private val readCameraReport: () -> String = ::readSystemProfilerCameraReport,
) {
    fun hasCamera(): Boolean =
        Json.parseToJsonElement(readCameraReport()).jsonObject[CAMERA_LIST_KEY]?.jsonArray.orEmpty().isNotEmpty()
}

private fun readSystemProfilerCameraReport(): String =
    ProcessBuilder("/usr/sbin/system_profiler", CAMERA_LIST_KEY, "-json")
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
        .inputStream
        .bufferedReader()
        .use { reader -> reader.readText() }
