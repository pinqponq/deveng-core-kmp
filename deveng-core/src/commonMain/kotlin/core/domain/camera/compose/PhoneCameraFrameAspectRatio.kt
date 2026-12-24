package core.domain.camera.compose

private const val PORTRAIT_FRAME_ASPECT_RATIO = 9f / 16f
private const val LANDSCAPE_FRAME_ASPECT_RATIO = 16f / 9f

/** A phone camera delivers 9:16 frames that turn together with the screen, also when the app has only a part of it. */
internal fun phoneCameraFrameAspectRatio(screenWidth: Int, screenHeight: Int): Float =
    if (screenWidth > screenHeight) LANDSCAPE_FRAME_ASPECT_RATIO else PORTRAIT_FRAME_ASPECT_RATIO
