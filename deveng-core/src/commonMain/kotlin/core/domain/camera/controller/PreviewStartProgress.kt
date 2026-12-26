package core.domain.camera.controller

import core.domain.camera.enums.CameraSessionConfiguration
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Decides which [CameraSessionConfiguration] the camera opens with. The time without a picture is added up over several
 * openings, because a user who sees a black viewfinder often leaves before [blackDurationLimit] passes once. It is added
 * up for each view, for example the front camera, because a picture from the back camera does not show that the front works.
 */
internal class PreviewStartProgress(
    val blackDurationLimit: Duration,
) {
    var configuration = CameraSessionConfiguration.FULL
        private set

    private val blackDurations = mutableMapOf<String, Duration>()

    fun remainingBlackDuration(view: String): Duration =
        (blackDurationLimit - blackDurationOf(view)).coerceAtLeast(SHORTEST_WAIT)

    fun isBlackDurationLimitReached(view: String): Boolean = blackDurationOf(view) >= blackDurationLimit

    /** Starts from a configuration that worked before. It never goes back to one that already failed. */
    fun startFrom(configuration: CameraSessionConfiguration) {
        if (configuration <= this.configuration) return
        this.configuration = configuration
        blackDurations.clear()
    }

    fun addBlackDuration(view: String, duration: Duration) {
        blackDurations[view] = blackDurationOf(view) + duration
    }

    fun onPictureShown(view: String) {
        blackDurations.remove(view)
    }

    /** Moves to the next configuration that differs from the failed session, or returns null when there is none. */
    fun moveToNextConfiguration(hadVendorExtension: Boolean): CameraSessionConfiguration? {
        blackDurations.clear()
        val next = when (configuration) {
            CameraSessionConfiguration.FULL ->
                if (hadVendorExtension) CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION else CameraSessionConfiguration.BASIC
            CameraSessionConfiguration.WITHOUT_VENDOR_EXTENSION -> CameraSessionConfiguration.BASIC
            CameraSessionConfiguration.BASIC -> return null
        }
        configuration = next
        return next
    }

    private fun blackDurationOf(view: String): Duration = blackDurations[view] ?: Duration.ZERO

    private companion object {
        /** Every opening gets at least this long, because the camera needs time to open. */
        val SHORTEST_WAIT = 2.seconds
    }
}
