package core.domain.camera.controller

/**
 * Suspends until the camera has written the first data of the running recording, or the recording has ended. Phones
 * need from a few hundred milliseconds up to seconds for this after [CameraController.startRecording] returns, and that
 * time is not part of the recorded file.
 */
internal expect suspend fun CameraController.awaitRecordedData()
