package core.videotrim.internal

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import core.videotrim.VideoMetadata
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DEFAULT_FRAME_RATE = 30f
private const val HALF_TURN_DEGREES = 180

internal class AndroidVideoFileReader(private val context: Context) : VideoFileReader {
    override suspend fun readSizeBytes(filePath: String): Long = withContext(Dispatchers.IO) { File(filePath).length() }

    override suspend fun readMetadata(sourcePath: String): VideoMetadata = withContext(Dispatchers.IO) {
        val uri = sourcePath.toVideoUri()
        val videoTrack = readVideoTrack(uri)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val width = retriever.requireNumber(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val height = retriever.requireNumber(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            val rotation = retriever.number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toInt() ?: 0
            val isOnItsSide = rotation % HALF_TURN_DEGREES != 0

            VideoMetadata(
                durationMillis = retriever.requireNumber(MediaMetadataRetriever.METADATA_KEY_DURATION),
                widthPixels = if (isOnItsSide) height else width,
                heightPixels = if (isOnItsSide) width else height,
                frameRate = videoTrack.frameRate ?: DEFAULT_FRAME_RATE,
                videoBitrate = videoTrack.bitrate ?: retriever.number(MediaMetadataRetriever.METADATA_KEY_BITRATE),
                hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null,
                captureTime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)?.let(::parseCompactCaptureTime),
                location = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)?.let(::parseVideoLocation),
            )
        } finally {
            retriever.release()
        }
    }

    private fun readVideoTrack(uri: Uri): VideoTrack {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val format = (0..<extractor.trackCount)
                .map(extractor::getTrackFormat)
                .firstOrNull { it.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("video/") }
                ?: throw IOException("The file has no video track")

            return VideoTrack(
                frameRate = format.number(MediaFormat.KEY_FRAME_RATE)?.toFloat()?.takeIf { it > 0 },
                bitrate = format.number(MediaFormat.KEY_BIT_RATE)?.toLong()?.takeIf { it > 0 },
            )
        } finally {
            extractor.release()
        }
    }

    private fun MediaFormat.number(key: String): Int? = if (containsKey(key)) getInteger(key) else null

    private fun MediaMetadataRetriever.number(key: Int): Long? = extractMetadata(key)?.toLongOrNull()

    private fun MediaMetadataRetriever.requireNumber(key: Int): Long =
        number(key)?.takeIf { it > 0 } ?: throw IOException("The video does not have the metadata value $key")

    private class VideoTrack(val frameRate: Float?, val bitrate: Long?)
}
