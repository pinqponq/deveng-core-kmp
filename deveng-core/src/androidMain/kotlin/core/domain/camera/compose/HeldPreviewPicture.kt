package core.domain.camera.compose

import androidx.camera.view.PreviewView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val LIVE_PICTURE_TIMEOUT_MS = 3_000L

/** The last picture of the viewfinder, shown while the camera opens again and the viewfinder would be black. */
internal class HeldPreviewPicture(
    private val previewView: PreviewView,
) {
    var picture by mutableStateOf<ImageBitmap?>(null)
        private set

    var reopeningCount by mutableIntStateOf(0)
        private set

    // Right after a reopening the viewfinder is black while its stream state still says STREAMING, so the state cannot
    // tell whether a new picture can be taken.
    private var isViewfinderLive = true

    fun hold() {
        if (isViewfinderLive) picture = previewView.bitmap?.asImageBitmap()
        isViewfinderLive = false
        reopeningCount++
    }

    /** Returns when the viewfinder has a live picture again, or after a few seconds when the camera does not come back. */
    suspend fun awaitLivePicture() {
        withTimeoutOrNull(timeMillis = LIVE_PICTURE_TIMEOUT_MS) {
            val streamStates = previewView.previewStreamState.asFlow()
            streamStates.first { streamState -> streamState == PreviewView.StreamState.IDLE }
            streamStates.first { streamState -> streamState == PreviewView.StreamState.STREAMING }
        }
        isViewfinderLive = true
    }

    /** Removes the picture of [reopening], a value of [reopeningCount]. The picture of a later reopening stays. */
    fun drop(reopening: Int) {
        if (reopening == reopeningCount) picture = null
    }
}
