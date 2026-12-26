package core.videotrim.internal.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp

/** Makes a handle reachable for screen readers. The timeline draws it and handles the touches. */
@Composable
internal fun TimelineHandle(
    timeMillis: Long,
    timeText: String,
    description: String,
    positionPixels: Float,
    videoDurationMillis: Long,
    isVisible: Boolean,
    onTimeChange: (timeMillis: Long) -> Unit,
) {
    if (!isVisible) return

    val center: Dp = with(LocalDensity.current) { positionPixels.toDp() }
    Box(
        modifier = Modifier
            .offset(x = center - HandleTouchWidth / 2)
            .width(HandleTouchWidth)
            .fillMaxHeight()
            .progressSemantics(value = timeMillis.toFloat(), valueRange = 0f..videoDurationMillis.toFloat())
            .semantics {
                contentDescription = description
                stateDescription = timeText
                setProgress { newTimeMillis ->
                    onTimeChange(newTimeMillis.toLong())
                    true
                }
            },
    )
}
