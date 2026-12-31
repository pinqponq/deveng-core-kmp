package core.videotrim.internal

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import core.util.CustomLogger
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MICROS_PER_MILLI = 1_000L

/** One retriever reads one picture at a time, so all calls run one after the other away from the main thread. */
internal class AndroidVideoThumbnailLoader(
    private val context: Context,
    private val uri: Uri,
    private val heightPixels: Int,
) : VideoThumbnailLoader {
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private var retriever: MediaMetadataRetriever? = null
    private var isReleased = false

    override suspend fun load(timeMillis: Long): ImageBitmap? = withContext(dispatcher) {
        try {
            openRetriever()?.readPicture(timeMillis * MICROS_PER_MILLI)?.asImageBitmap()
        } catch (error: RuntimeException) {
            CustomLogger.log("No thumbnail at $timeMillis ms: ${error.stackTraceToString()}")
            null
        }
    }

    override fun release() {
        CoroutineScope(dispatcher).launch {
            isReleased = true
            retriever?.release()
            retriever = null
        }
    }

    private fun openRetriever(): MediaMetadataRetriever? {
        if (isReleased) return null

        return retriever ?: MediaMetadataRetriever().also {
            retriever = it
            it.setDataSource(context, uri)
        }
    }

    // The nearest key frame is enough for a thumbnail and much faster than the exact picture.
    private fun MediaMetadataRetriever.readPicture(timeMicros: Long): Bitmap? {
        val width = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
        val height = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
        val option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        val scale = heightPixels.toFloat() / minOf(width, height)
        val scaledWidth = (width * scale).roundToInt()
        val scaledHeight = (height * scale).roundToInt()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            getScaledFrameAtTime(timeMicros, option, scaledWidth, scaledHeight)
        } else {
            getFrameAtTime(timeMicros, option)?.let { it.scale(width = (it.width * scale).roundToInt(), height = (it.height * scale).roundToInt()) }
        }
    }
}
