package core.presentation.component.videoplayer

internal data class CoverScale(val x: Float, val y: Float)

/**
 * A video stretched to its view gets its own shape back with this scale, and still covers the whole view. Null while a
 * size is unknown.
 */
internal fun coverScale(viewWidth: Int, viewHeight: Int, videoWidth: Float, videoHeight: Int): CoverScale? {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0f || videoHeight <= 0) return null
    val viewAspectRatio = viewWidth.toFloat() / viewHeight
    val videoAspectRatio = videoWidth / videoHeight
    return if (videoAspectRatio > viewAspectRatio) {
        CoverScale(x = videoAspectRatio / viewAspectRatio, y = 1f)
    } else {
        CoverScale(x = 1f, y = viewAspectRatio / videoAspectRatio)
    }
}
