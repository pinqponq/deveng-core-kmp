package core.domain.camera.controller

internal actual suspend fun CameraController.awaitRecordedData() {
    videoRecordingDelegate?.recordingStart?.await()
}
