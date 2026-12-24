package core.domain.camera.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize

private const val PORTRAIT_FRAME_ASPECT_RATIO = 9f / 16f
private const val LANDSCAPE_FRAME_ASPECT_RATIO = 16f / 9f

@Composable
internal fun phoneCameraFrameAspectRatio(): Float =
    phoneCameraFrameAspectRatio(windowSize = LocalWindowInfo.current.containerSize)

/** A phone camera delivers 9:16 frames that turn together with the window. */
internal fun phoneCameraFrameAspectRatio(windowSize: IntSize): Float =
    if (windowSize.width > windowSize.height) LANDSCAPE_FRAME_ASPECT_RATIO else PORTRAIT_FRAME_ASPECT_RATIO
