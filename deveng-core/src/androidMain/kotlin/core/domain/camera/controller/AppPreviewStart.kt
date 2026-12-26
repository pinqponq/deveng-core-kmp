package core.domain.camera.controller

import kotlin.time.Duration.Companion.seconds

/** One progress for the whole app, because every camera screen has its own controller and the phone stays the same. */
internal object AppPreviewStart {
    /** Far longer than a camera that works needs, so it is not opened again for nothing. */
    private val BLACK_DURATION_LIMIT = 5.seconds

    val progress = PreviewStartProgress(blackDurationLimit = BLACK_DURATION_LIMIT)
}
