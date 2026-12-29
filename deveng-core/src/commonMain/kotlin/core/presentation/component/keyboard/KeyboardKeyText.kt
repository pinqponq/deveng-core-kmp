package core.presentation.component.keyboard

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Text on a [KeyboardKey], in the content color of the key. A text wider than the key becomes smaller.
 *
 * @param widestTextWidth Width in pixels of the widest text on keys of this size. All these keys then use one text size.
 * @param description What screen readers read in place of [text]. With `null` they read [text].
 */
@Composable
internal fun KeyboardKeyText(
    text: String,
    style: TextStyle,
    widestTextWidth: Int = 0,
    description: String? = null
) {
    val semanticsModifier = if (description == null) {
        Modifier
    } else {
        Modifier.clearAndSetSemantics { contentDescription = description }
    }

    Text(
        modifier = semanticsModifier
            .padding(horizontal = 2.dp)
            .shrinkToWidth(widestContentWidth = widestTextWidth),
        text = text,
        color = LocalContentColor.current,
        maxLines = 1,
        style = style
    )
}

private fun Modifier.shrinkToWidth(widestContentWidth: Int) = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val neededWidth = maxOf(placeable.width, widestContentWidth)
    val scale = if (neededWidth > constraints.maxWidth) constraints.maxWidth.toFloat() / neededWidth else 1f
    val width = (placeable.width * scale).roundToInt()
    val height = (placeable.height * scale).roundToInt()

    layout(width = width, height = height) {
        placeable.placeWithLayer(x = (width - placeable.width) / 2, y = (height - placeable.height) / 2) {
            scaleX = scale
            scaleY = scale
        }
    }
}
