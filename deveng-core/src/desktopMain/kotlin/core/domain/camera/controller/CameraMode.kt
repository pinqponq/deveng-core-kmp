package core.domain.camera.controller

private val FALLBACK_RESOLUTIONS = listOf(1920 to 1080, 1280 to 720, 640 to 480)
private val FRAME_RATES = listOf(60.0, 30.0, 25.0, 15.0)

internal data class CameraMode(val width: Int, val height: Int, val frameRate: Double)

/** AVFoundation opens a camera only with a resolution and frame rate the camera lists, so the modes are tried in this order. */
internal fun macCameraModes(targetResolution: Pair<Int, Int>?): List<CameraMode> =
    (listOfNotNull(targetResolution) + FALLBACK_RESOLUTIONS).distinct().flatMap { (width, height) ->
        FRAME_RATES.map { frameRate -> CameraMode(width = width, height = height, frameRate = frameRate) }
    }
