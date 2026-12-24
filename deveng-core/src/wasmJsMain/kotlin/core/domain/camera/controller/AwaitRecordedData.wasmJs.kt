package core.domain.camera.controller

internal actual suspend fun CameraController.awaitRecordedData() {
    activeRecording?.recordingStart?.await()
}
