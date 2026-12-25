package core.videotrim.internal

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val MAX_KEPT_THUMBNAILS = 80

/** Loads the thumbnails of the visible times only, and forgets the ones farthest from them. */
@Stable
internal class VideoThumbnailCache(
    private val loader: VideoThumbnailLoader,
    private val scope: CoroutineScope,
) {
    private val images = mutableStateMapOf<Long, ImageBitmap>()
    private var loadJob: Job? = null

    /** The picture nearest to [timeMillis] stands in until its own is loaded. */
    fun imageNear(timeMillis: Long): ImageBitmap? =
        images[timeMillis] ?: images.entries.minByOrNull { abs(it.key - timeMillis) }?.value

    fun showTimes(timesMillis: List<Long>) {
        loadJob?.cancel()
        loadJob = scope.launch {
            timesMillis.filterNot(images::containsKey).forEach { timeMillis ->
                loader.load(timeMillis)?.let { image ->
                    images[timeMillis] = image
                    forgetFarThumbnails(timesMillis)
                }
            }
        }
    }

    fun release() {
        loadJob?.cancel()
        images.clear()
        loader.release()
    }

    private fun forgetFarThumbnails(visibleTimesMillis: List<Long>) {
        val visibleMiddleMillis = visibleTimesMillis[visibleTimesMillis.size / 2]
        images.keys
            .filterNot(visibleTimesMillis::contains)
            .sortedByDescending { abs(it - visibleMiddleMillis) }
            .take((images.size - MAX_KEPT_THUMBNAILS).coerceAtLeast(0))
            .forEach(images::remove)
    }
}
