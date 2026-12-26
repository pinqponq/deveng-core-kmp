package core.domain.camera.controller

import core.domain.camera.enums.CameraSessionConfiguration
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Decides which [CameraSessionConfiguration] the camera opens with. The time without a picture is added up over several
 * openings, because a user who sees a black viewfinder often leaves before [blackDurationLimit] passes once.
 * A configuration that showed a picture once on this phone is never changed, so a phone with a working camera keeps it.
 */
internal class PreviewStartProgress(
    val blackDurationLimit: Duration,
) {
    var configuration = CameraSessionConfiguration.FULL
        private set

    private var hasShownPicture = false
    private var blackDuration = Duration.ZERO

    val isOtherConfigurationLeft: Boolean
        get() = !hasShownPicture && configuration != CameraSessionConfiguration.entries.last()

    val remainingBlackDuration: Duration
        get() = (blackDurationLimit - blackDuration).coerceAtLeast(SHORTEST_WAIT)

    val isBlackDurationLimitReached: Boolean
        get() = blackDuration >= blackDurationLimit

    /** Starts from a configuration that showed a picture before. It never goes back to one that already failed. */
    fun startFrom(configuration: CameraSessionConfiguration) {
        if (configuration < this.configuration) return
        this.configuration = configuration
        hasShownPicture = true
    }

    fun addBlackDuration(duration: Duration) {
        blackDuration += duration
    }

    fun onPictureShown() {
        hasShownPicture = true
        blackDuration = Duration.ZERO
    }

    /** Without a vendor extension in the failed session, leaving it out would open the same session again. */
    fun moveToNextConfiguration(hadVendorExtension: Boolean): CameraSessionConfiguration? {
        if (!isOtherConfigurationLeft) return null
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
        val SHORTEST_WAIT = 2.seconds
    }
}
