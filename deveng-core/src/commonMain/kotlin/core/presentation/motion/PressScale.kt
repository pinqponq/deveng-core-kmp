package core.presentation.motion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer

private const val REST_SCALE = 1f

/**
 * Scales the element down slightly while it is pressed. Pass the same [interactionSource] to the
 * element's `clickable`. Stays at full size while [LocalReduceMotion] is on.
 *
 * @param interactionSource Interaction source of the clickable this modifier gives feedback for.
 * @param pressedScale Scale while pressed. Defaults to [MotionTokens.PRESSED_SCALE].
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = MotionTokens.PRESSED_SCALE
): Modifier = composed {
    val scale by animatePressScale(interactionSource = interactionSource, pressedScale = pressedScale)

    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Like [pressScale], but only the drawing shrinks and the touch area keeps its full size. For a component whose
 * clickable comes after this modifier: a press near the edge must not end up outside the shrunken clickable.
 */
internal fun Modifier.pressDrawScale(
    interactionSource: InteractionSource,
    pressedScale: Float
): Modifier = composed {
    val scale by animatePressScale(interactionSource = interactionSource, pressedScale = pressedScale)

    drawWithContent {
        scale(scale = scale) { this@drawWithContent.drawContent() }
    }
}

@Composable
private fun animatePressScale(interactionSource: InteractionSource, pressedScale: Float): State<Float> {
    val isPressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = pressScaleTarget(
            isPressed = isPressed,
            isReduceMotionEnabled = LocalReduceMotion.current,
            pressedScale = pressedScale
        ),
        animationSpec = MotionTokens.pressSpring(),
        label = "pressScale"
    )
}

private fun pressScaleTarget(
    isPressed: Boolean,
    isReduceMotionEnabled: Boolean,
    pressedScale: Float
): Float {
    if (isReduceMotionEnabled || !isPressed) return REST_SCALE
    return pressedScale
}
