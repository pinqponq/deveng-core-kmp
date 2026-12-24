package core.domain.camera.compose

/** Counts the photos the camera was asked for and has not answered yet. */
internal class PendingPhotoCounter {
    private var pendingPhotoCount = 0

    fun isTapAccepted(isBurstCaptureEnabled: Boolean): Boolean = isBurstCaptureEnabled || pendingPhotoCount == 0

    suspend fun <T> countWhile(takePhoto: suspend () -> T): T {
        pendingPhotoCount++
        try {
            return takePhoto()
        } finally {
            pendingPhotoCount--
        }
    }
}
