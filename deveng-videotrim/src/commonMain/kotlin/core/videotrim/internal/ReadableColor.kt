package core.videotrim.internal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** The smallest contrast that WCAG 2 allows for small text. */
private const val READABLE_TEXT_CONTRAST = 4.5f

/** WCAG 2 adds this to both luminances for the light that a screen reflects. */
private const val REFLECTED_LIGHT = 0.05f
private const val STEP_COUNT = 10

/** The nearest color between this one and [contentColor] in which small text is readable on [background]. */
internal fun Color.readableOn(background: Color, contentColor: Color): Color = (0..<STEP_COUNT)
    .map { step -> lerp(this, contentColor, step.toFloat() / STEP_COUNT) }
    .firstOrNull { it.contrastWith(background) >= READABLE_TEXT_CONTRAST }
    ?: contentColor

internal fun Color.contrastWith(other: Color): Float {
    val lighter = maxOf(luminance(), other.luminance())
    val darker = minOf(luminance(), other.luminance())

    return (lighter + REFLECTED_LIGHT) / (darker + REFLECTED_LIGHT)
}
