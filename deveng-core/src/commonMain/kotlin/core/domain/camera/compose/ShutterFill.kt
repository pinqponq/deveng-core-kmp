package core.domain.camera.compose

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color

/**
 * Fills the inner circle of the shutter with [color], clockwise from the top, for example while a photo is being taken.
 * [progress] returns the filled part, from 0 (empty) to 1 (full).
 */
@Stable
class ShutterFill(
    val color: Color,
    val progress: () -> Float,
)
