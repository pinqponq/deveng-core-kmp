package core.videotrim.internal.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import core.videotrim.VideoTrimTexts
import core.videotrim.VideoTrimTheme
import core.videotrim.internal.VideoThumbnailCache
import core.videotrim.internal.VideoThumbnailLoader
import core.videotrim.internal.VideoTrimController
import core.videotrim.internal.VideoTrimHandle
import core.videotrim.internal.excludeFromSystemGestures
import kotlin.math.abs

internal val HandleTouchWidth = 48.dp
private val TimeTextSpacing = 4.dp

@Composable
internal fun VideoTimeline(
    controller: VideoTrimController,
    createThumbnailLoader: (heightPixels: Int) -> VideoThumbnailLoader,
    texts: VideoTrimTexts,
    theme: VideoTrimTheme,
) {
    val uiState = controller.uiState
    val scope = rememberCoroutineScope()
    val heightPixels = with(LocalDensity.current) { theme.timelineHeight.roundToPx() }
    val thumbnailCache = remember(controller, heightPixels) { VideoThumbnailCache(createThumbnailLoader(heightPixels), scope) }

    LaunchedEffect(thumbnailCache, uiState.thumbnailTimesMillis) { thumbnailCache.showTimes(uiState.thumbnailTimesMillis) }

    DisposableEffect(thumbnailCache) {
        onDispose(thumbnailCache::release)
    }

    // Time runs from left to right in every language, like in the drawing and the touch handling.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(TimeTextSpacing)) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(theme.timelineHeight)) {
                val geometry = with(LocalDensity.current) {
                    VideoTimelineGeometry(widthPixels = maxWidth.toPx(), handleWidthPixels = theme.handleWidth.toPx())
                }
                val currentGeometry by rememberUpdatedState(geometry)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .excludeFromSystemGestures()
                        .pointerInput(controller) { detectTimelineGestures(controller) { currentGeometry } }
                        .drawBehind {
                            drawThumbnails(
                                thumbnailRanges = uiState.thumbnailRanges,
                                selection = uiState.selection,
                                window = uiState.window,
                                geometry = geometry,
                                theme = theme,
                                imageNear = thumbnailCache::imageNear,
                            )
                            drawSelection(uiState.selection, uiState.window, geometry, theme)
                            drawPlayhead(controller.positionMillis, uiState.window, geometry, theme)
                        },
                )

                TimelineHandle(
                    timeMillis = uiState.selection.startMillis,
                    timeText = texts.timelineTime(uiState.selection.startMillis),
                    description = texts.startHandleDescription,
                    positionPixels = geometry.startHandleCenter(uiState.selection, uiState.window),
                    videoDurationMillis = uiState.videoDurationMillis,
                    isVisible = uiState.isStartHandleVisible,
                    onTimeChange = { controller.moveHandle(VideoTrimHandle.START, it) },
                )

                TimelineHandle(
                    timeMillis = uiState.selection.endMillis,
                    timeText = texts.timelineTime(uiState.selection.endMillis),
                    description = texts.endHandleDescription,
                    positionPixels = geometry.endHandleCenter(uiState.selection, uiState.window),
                    videoDurationMillis = uiState.videoDurationMillis,
                    isVisible = uiState.isEndHandleVisible,
                    onTimeChange = { controller.moveHandle(VideoTrimHandle.END, it) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = theme.handleWidth),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                WindowTimeText(text = texts.timelineTime(uiState.window.startMillis), theme = theme)
                WindowTimeText(text = texts.timelineTime(uiState.window.endMillis), theme = theme)
            }
        }
    }
}

/**
 * One finger on a handle drags it, elsewhere it moves the zoomed timeline or taps it. Two fingers zoom and move. A second
 * finger ends a handle drag, because a zoom often starts with one finger on a handle.
 */
private suspend fun PointerInputScope.detectTimelineGestures(
    controller: VideoTrimController,
    geometry: () -> VideoTimelineGeometry,
) = awaitEachGesture {
    val down = awaitFirstDown()
    val touchedHandle = geometry().handleNear(
        x = down.position.x,
        selection = controller.uiState.selection,
        window = controller.uiState.window,
        reachPixels = HandleTouchWidth.toPx() / 2,
    )
    val handleOffset = touchedHandle?.let { down.position.x - geometry().handleEdge(it, controller.uiState.selection, controller.uiState.window) } ?: 0f
    var movedPixels = 0f
    var isDragging = false
    var isZooming = false

    while (true) {
        val event = awaitPointerEvent()
        val pressedChanges = event.changes.filter { it.pressed }
        if (pressedChanges.isEmpty()) break

        if (pressedChanges.size > 1) {
            if (isDragging && touchedHandle != null) controller.finishHandleDrag()
            isDragging = false
            isZooming = true
            controller.zoomTimeline(event.calculateZoom(), geometry().fractionAt(event.calculateCentroid().x))
            controller.moveTimeline(-event.calculatePan().x / geometry().contentWidthPixels)
        } else if (!isZooming) {
            val change = pressedChanges.first()
            movedPixels += change.positionChange().x
            if (!isDragging && abs(movedPixels) > viewConfiguration.touchSlop) {
                isDragging = true
                if (touchedHandle != null) controller.startHandleDrag()
            }
            if (isDragging && touchedHandle != null) {
                val fraction = geometry().fractionAt(change.position.x - handleOffset)
                controller.moveHandle(touchedHandle, controller.uiState.window.timeAt(fraction))
            } else if (isDragging) {
                controller.moveTimeline(-change.positionChange().x / geometry().contentWidthPixels)
            }
        }
        event.changes.forEach { it.consume() }
    }

    when {
        isDragging && touchedHandle != null -> controller.finishHandleDrag()
        !isDragging && !isZooming -> controller.playFromTimelineTap(controller.uiState.window.timeAt(geometry().fractionAt(down.position.x)))
    }
}
