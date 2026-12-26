package core.domain.camera.result

import core.domain.camera.enums.CameraSessionConfiguration
import kotlin.time.Duration

/** Tells whether the viewfinder showed a picture after the camera was asked to open. */
sealed interface CameraPreviewStartResult {
    val configuration: CameraSessionConfiguration

    /** The black time of this visit to the camera, over every configuration it tried. */
    val blackDuration: Duration

    /** Facts about the session for a log, as in [core.domain.camera.controller.CameraController.getCameraSessionDetails]. */
    val sessionDetails: Map<String, String>

    data class Started(
        override val configuration: CameraSessionConfiguration,
        override val blackDuration: Duration,
        override val sessionDetails: Map<String, String>,
    ) : CameraPreviewStartResult

    data class NotStarted(
        override val configuration: CameraSessionConfiguration,
        override val blackDuration: Duration,
        override val sessionDetails: Map<String, String>,
        val reason: CameraPreviewStartFailureReason,
        /** The configuration the camera opens with next, or null when it keeps the current one. */
        val nextConfiguration: CameraSessionConfiguration?,
        val cause: Throwable? = null,
    ) : CameraPreviewStartResult
}

enum class CameraPreviewStartFailureReason {
    BIND_FAILED,
    CAMERA_ERROR,
    NO_PICTURE,
    LEFT_BEFORE_PICTURE,
}
