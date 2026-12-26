package core.domain.camera.controller

import core.domain.camera.enums.CameraSessionConfiguration
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Decides which [CameraSessionConfiguration] the camera opens with. The time without a picture is added up over several
 * openings, because a user who sees a black viewfinder often leaves before [blackDurationLimit] passes once.
 */
internal class PreviewStartProgress(
    private val blackDurationLimit: Duration,
) {
    var configuration = CameraSessionConfiguration.FULL
        private set

    private var blackDuration = Duration.ZERO

    val remainingBlackDuration: Duration
        get() = (blackDurationLimit - blackDuration).coerceAtLeast(SHORTEST_WAIT)

    val isBlackDurationLimitReached: Boolean
        get() = blackDuration >= blackDurationLimit

    /** Starts from a configuration that worked before. It never goes back to one that already failed. */
    fun startFrom(configuration: CameraSessionConfiguration) {
        if (configuration <= this.configuration) return
        this.configuration = configuration
        blackDuration = Duration.ZERO
    }

    fun addBlackDuration(duration: Duration) {
        blackDuration += duration
    }

    fun onPictureShown() {
        blackDuration = Duration.ZERO
    }

    /** Moves to the next configuration that differs from the failed session, or returns null when there is none. */
    fun moveToNextConfiguration(hadVendorExtension: Boolean): CameraSessionConfiguration? {
        blackDuration = Duration.ZERO
        val next = when (configuration) {
            CameraSessionConfiguration.FULL ->
                if (hadVendorExtension) CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION else CameraSessionConfiguration.BASIC
            CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION -> CameraSessionConfiguration.BASIC
            CameraSessionConfiguration.BASIC -> return null
        }
        configuration = next
        return next
    }

    private companion object {
        /** Every opening gets at least this long, because the camera needs time to open. */
        val SHORTEST_WAIT = 1.seconds
    }
}
