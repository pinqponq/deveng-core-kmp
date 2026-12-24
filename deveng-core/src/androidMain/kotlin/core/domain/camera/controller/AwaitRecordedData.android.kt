package core.domain.camera.controller

internal actual suspend fun CameraController.awaitRecordedData() = recordedData.await()
