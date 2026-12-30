package core.domain.camera.controller

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.IOException

private const val CAMERA_LIST_KEY = "SPCameraDataType"
private const val SUCCESS_EXIT_CODE = 0

class MacCameraFinder(
    private val readCameraReport: () -> String = ::readSystemProfilerCameraReport,
) {
    fun hasCamera(): Boolean =
        Json.parseToJsonElement(readCameraReport()).jsonObject[CAMERA_LIST_KEY]?.jsonArray.orEmpty().isNotEmpty()
}

private fun readSystemProfilerCameraReport(): String {
    val process = ProcessBuilder("/usr/sbin/system_profiler", CAMERA_LIST_KEY, "-json")
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
    val report = process.inputStream.bufferedReader().use { reader -> reader.readText() }

    val exitCode = process.waitFor()
    if (exitCode != SUCCESS_EXIT_CODE) throw IOException("system_profiler could not list the cameras, exit code $exitCode")

    return report
}
