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
    private var isOpenedAgain = false
    private var blackDuration = Duration.ZERO

    val isOtherConfigurationLeft: Boolean
        get() = !hasShownPicture && configuration != CameraSessionConfiguration.entries.last()

    val remainingBlackDuration: Duration
        get() = (blackDurationLimit - blackDuration).coerceAtLeast(SHORTEST_WAIT)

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

    /**
     * True the first time for each configuration: the camera opens again with the same configuration, because a camera service that hangs looks
     * the same as a configuration the phone cannot show. Only when that opening is black for [SHORTEST_WAIT] too, without
     * an error and without the user leaving, does the configuration change.
     */
    fun openAgainWithTheSameConfiguration(): Boolean {
        if (isOpenedAgain) return false
        isOpenedAgain = true
        blackDuration = blackDurationLimit
        return true
    }

    /** The camera starts from nothing again after an error, so everything measured before it says nothing. */
    fun onCameraError() {
        isOpenedAgain = false
        blackDuration = Duration.ZERO
    }

    /** The user did not wait for the second opening, so the next visit tries the same configuration again first. */
    fun onLeft() {
        isOpenedAgain = false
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
        isOpenedAgain = false
        return next
    }

    private companion object {
        /** An opening shorter than this is never enough to call it black, so a slow camera is not taken for a failed one. */
        val SHORTEST_WAIT = 3.seconds
    }
}
