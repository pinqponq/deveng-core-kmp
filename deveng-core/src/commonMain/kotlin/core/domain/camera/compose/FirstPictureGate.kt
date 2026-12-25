package core.domain.camera.compose

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** `isAdjustingExposure` turns true only a moment after the first picture, so a camera counts as settled after this time. */
private val EXPOSURE_START_DELAY = 150.milliseconds
private val EXPOSURE_TIMEOUT = 600.milliseconds

/**
 * Decides when a started camera shows a usable picture. The first pictures of a camera are black until its exposure
 * fits the light, so they do not count. In a scene whose light keeps changing the wait ends after [EXPOSURE_TIMEOUT].
 * A picture that was visible once stays visible until the preview stops.
 */
internal class FirstPictureGate(private val timeSource: TimeSource) {

    private var previewStart: TimeMark? = null
    private var isPictureVisible = false

    fun isPictureVisible(isPreviewing: Boolean, isAdjustingExposure: Boolean): Boolean {
        if (!isPreviewing) {
            previewStart = null
            isPictureVisible = false
            return false
        }

        val previewDuration = (previewStart ?: timeSource.markNow().also { previewStart = it }).elapsedNow()
        val isExposureSettled = previewDuration >= EXPOSURE_START_DELAY && !isAdjustingExposure
        if (isExposureSettled || previewDuration >= EXPOSURE_TIMEOUT) isPictureVisible = true

        return isPictureVisible
    }
}
