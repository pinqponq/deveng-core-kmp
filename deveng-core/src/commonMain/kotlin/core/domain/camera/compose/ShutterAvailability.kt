package core.domain.camera.compose

internal fun isShutterUsable(
    isShutterEnabled: Boolean,
    singleCaptureModeEnabled: Boolean,
    hasClaimedSingleCapture: Boolean,
): Boolean = isShutterEnabled && !(singleCaptureModeEnabled && hasClaimedSingleCapture)

/** Without burst capture a tap is ignored until the camera answered the photo before it. */
internal fun isPhotoTapAccepted(
    isBurstCaptureEnabled: Boolean,
    isPhotoAwaitingAnswer: Boolean,
): Boolean = isBurstCaptureEnabled || !isPhotoAwaitingAnswer

/** An in-progress recording is stopped with the same button, so the button stays enabled while recording. */
internal fun isShutterButtonEnabled(
    isShutterEnabled: Boolean,
    singleCaptureModeEnabled: Boolean,
    hasClaimedSingleCapture: Boolean,
    isRecording: Boolean,
): Boolean = isRecording || isShutterUsable(isShutterEnabled, singleCaptureModeEnabled, hasClaimedSingleCapture)
