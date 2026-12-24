package core.util.web

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow

/** Place and size of a composable in CSS pixels of the browser window. */
internal data class ViewportBounds(
    val left: Double,
    val top: Double,
    val width: Double,
    val height: Double,
)

/** Makes these bounds of the Compose canvas transparent, so a DOM element behind the canvas shows through. */
internal fun Modifier.clearCanvas(): Modifier =
    drawBehind { drawRect(color = Color.Transparent, blendMode = BlendMode.Clear) }

/** The size is measured in the window too, so a scaled ancestor scales the DOM element with it. */
internal fun Modifier.onViewportBoundsChange(density: Float, onBoundsChange: (ViewportBounds) -> Unit): Modifier =
    onGloballyPositioned { coordinates ->
        val position = coordinates.positionInWindow()
        val size = coordinates.localToWindow(
            Offset(x = coordinates.size.width.toFloat(), y = coordinates.size.height.toFloat()),
        ) - position
        onBoundsChange(
            ViewportBounds(
                left = (position.x / density).toDouble(),
                top = (position.y / density).toDouble(),
                width = (size.x / density).toDouble(),
                height = (size.y / density).toDouble(),
            )
        )
    }
