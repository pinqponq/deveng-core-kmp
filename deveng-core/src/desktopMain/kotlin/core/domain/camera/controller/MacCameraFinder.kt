package core.domain.camera.controller

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.IOException

private const val CAMERA_LIST_KEY = "SPCameraDataType"
private const val SUCCESS_EXIT_CODE = 0
private val CAMERA_REPORT_COMMAND = listOf("/usr/sbin/system_profiler", CAMERA_LIST_KEY, "-json")

class MacCameraFinder(
    private val readCameraReport: () -> String = { readCommandOutput(command = CAMERA_REPORT_COMMAND) },
) {
    fun hasCamera(): Boolean =
        Json.parseToJsonElement(readCameraReport()).jsonObject[CAMERA_LIST_KEY]?.jsonArray.orEmpty().isNotEmpty()
}

internal fun readCommandOutput(command: List<String>): String {
    val process = ProcessBuilder(command)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
    val output = process.inputStream.bufferedReader().use { reader -> reader.readText() }

    val exitCode = process.waitFor()
    if (exitCode != SUCCESS_EXIT_CODE) throw IOException("${command.first()} failed with exit code $exitCode")

    return output
}
