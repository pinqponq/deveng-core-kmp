package core.videotrim.internal.component

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import core.videotrim.VideoTrimTheme
import core.videotrim.internal.VideoTimeRange
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

private const val GRIP_HEIGHT_SHARE = 0.35f
private const val GRIP_WIDTH_SHARE = 0.18f

internal fun DrawScope.drawThumbnails(
    thumbnailRanges: List<VideoTimeRange>,
    selection: VideoTimeRange,
    window: VideoTimeRange,
    geometry: VideoTimelineGeometry,
    theme: VideoTrimTheme,
    imageNear: (timeMillis: Long) -> ImageBitmap?,
) = clipToTimeline(
    geometry = geometry,
    theme = theme,
    // A handle at the edge covers it with a straight side.
    isStartRounded = selection.startMillis != window.startMillis,
    isEndRounded = selection.endMillis != window.endMillis,
) {
    drawRect(theme.timelineBackgroundColor)
    thumbnailRanges.forEach { range ->
        val image = imageNear(range.startMillis) ?: return@forEach
        val left = geometry.xOf(range.startMillis, window)
        drawCropped(image, left = left, width = geometry.xOf(range.endMillis, window) - left)
    }
}

internal fun DrawScope.drawSelection(
    selection: VideoTimeRange,
    window: VideoTimeRange,
    geometry: VideoTimelineGeometry,
    theme: VideoTrimTheme,
) {
    val left = geometry.xOf(selection.startMillis, window)
    val right = geometry.xOf(selection.endMillis, window)
    val borderWidth = theme.selectionBorderWidth.toPx()
    val isStartVisible = selection.startMillis in window
    val isEndVisible = selection.endMillis in window

    clipToTimeline(geometry, theme) {
        drawRect(theme.unselectedPartColor, size = Size(left.coerceAtLeast(0f), size.height))
        drawRect(theme.unselectedPartColor, topLeft = Offset(right, 0f), size = Size((size.width - right).coerceAtLeast(0f), size.height))
    }

    // The border ends with the pictures where the timeline is zoomed past a handle, and touches the handle elsewhere.
    clipToTimeline(geometry, theme, isStartRounded = !isStartVisible, isEndRounded = !isEndVisible) {
        drawRect(theme.selectionColor, topLeft = Offset(left, 0f), size = Size(right - left, borderWidth))
        drawRect(theme.selectionColor, topLeft = Offset(left, size.height - borderWidth), size = Size(right - left, borderWidth))
    }
    if (isStartVisible) drawHandle(left = left - geometry.handleWidthPixels, isStart = true, geometry = geometry, theme = theme)
    if (isEndVisible) drawHandle(left = right, isStart = false, geometry = geometry, theme = theme)
}

internal fun DrawScope.drawPlayhead(
    positionMillis: Long,
    window: VideoTimeRange,
    geometry: VideoTimelineGeometry,
    theme: VideoTrimTheme,
) {
    if (positionMillis !in window) return

    val width = theme.playheadWidth.toPx()
    drawRoundRect(
        color = theme.playheadColor,
        topLeft = Offset(geometry.xOf(positionMillis, window) - width / 2, 0f),
        size = Size(width, size.height),
        cornerRadius = CornerRadius(width / 2),
    )
}

private fun DrawScope.drawHandle(left: Float, isStart: Boolean, geometry: VideoTimelineGeometry, theme: VideoTrimTheme) {
    val width = geometry.handleWidthPixels
    val corner = CornerRadius(theme.timelineCornerRadius.toPx())
    val shape = Path().apply {
        addRoundRect(
            RoundRect(
                left = left,
                top = 0f,
                right = left + width,
                bottom = size.height,
                topLeftCornerRadius = if (isStart) corner else CornerRadius.Zero,
                bottomLeftCornerRadius = if (isStart) corner else CornerRadius.Zero,
                topRightCornerRadius = if (isStart) CornerRadius.Zero else corner,
                bottomRightCornerRadius = if (isStart) CornerRadius.Zero else corner,
            )
        )
    }
    drawPath(shape, theme.selectionColor)

    val gripSize = Size(width * GRIP_WIDTH_SHARE, size.height * GRIP_HEIGHT_SHARE)
    drawRoundRect(
        color = theme.selectionGripColor,
        topLeft = Offset(left + (width - gripSize.width) / 2, (size.height - gripSize.height) / 2),
        size = gripSize,
        cornerRadius = CornerRadius(gripSize.width / 2),
    )
}

private fun DrawScope.clipToTimeline(
    geometry: VideoTimelineGeometry,
    theme: VideoTrimTheme,
    isStartRounded: Boolean = true,
    isEndRounded: Boolean = true,
    draw: DrawScope.() -> Unit,
) {
    val corner = CornerRadius(theme.timelineCornerRadius.toPx())
    val startCorner = if (isStartRounded) corner else CornerRadius.Zero
    val endCorner = if (isEndRounded) corner else CornerRadius.Zero
    val shape = Path().apply {
        addRoundRect(
            RoundRect(
                left = geometry.handleWidthPixels,
                top = 0f,
                right = size.width - geometry.handleWidthPixels,
                bottom = size.height,
                topLeftCornerRadius = startCorner,
                topRightCornerRadius = endCorner,
                bottomRightCornerRadius = endCorner,
                bottomLeftCornerRadius = startCorner,
            )
        )
    }
    clipPath(shape) { draw() }
}

private fun DrawScope.drawCropped(image: ImageBitmap, left: Float, width: Float) {
    val scale = max(width / image.width, size.height / image.height)
    val sourceWidth = (width / scale).roundToInt().coerceIn(1, image.width)
    val sourceHeight = (size.height / scale).roundToInt().coerceIn(1, image.height)

    drawImage(
        image = image,
        srcOffset = IntOffset((image.width - sourceWidth) / 2, (image.height - sourceHeight) / 2),
        srcSize = IntSize(sourceWidth, sourceHeight),
        dstOffset = IntOffset(left.toInt(), 0),
        dstSize = IntSize(ceil(width).toInt() + 1, ceil(size.height).toInt()),
    )
}
