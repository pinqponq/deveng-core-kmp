@file:OptIn(UnstableApi::class)

package core.videotrim.internal

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.Mp4OrientationData
import androidx.media3.muxer.Mp4Muxer
import androidx.media3.muxer.Muxer
import androidx.media3.muxer.MuxerException
import androidx.media3.muxer.SeekableMuxerOutput
import androidx.media3.transformer.DefaultMuxer
import java.io.FileNotFoundException
import java.io.FileOutputStream

private const val INDEX_SIZE_SHARE = 0.02
private const val SMALLEST_INDEX_SIZE_BYTES = 1_000L
private const val LARGEST_INDEX_SIZE_BYTES = 400_000L

/** Writes nothing about the source, for example its location, into the new file. */
internal class TrimmedVideoMuxer private constructor(private val muxer: Mp4Muxer) : Muxer by muxer {
    override fun addTrack(format: Format): Int {
        if (MimeTypes.isVideo(format.sampleMimeType)) muxer.addMetadataEntry(Mp4OrientationData(format.rotationDegrees))

        return muxer.addTrack(format)
    }

    override fun addMetadataEntry(metadataEntry: Metadata.Entry) = Unit

    /**
     * A file plays while it is still downloaded when its index is at the start, so space for it is kept free there. Media3 keeps
     * 400 KB free for every file, which can be more than a short video needs in total. An index that does not fit goes to the end.
     */
    class Factory(estimatedSizeBytes: Long) : Muxer.Factory by DefaultMuxer.Factory() {
        private val indexSizeBytes =
            (estimatedSizeBytes * INDEX_SIZE_SHARE).toLong().coerceIn(SMALLEST_INDEX_SIZE_BYTES, LARGEST_INDEX_SIZE_BYTES)

        override fun create(path: String): Muxer {
            val outputStream = try {
                FileOutputStream(path)
            } catch (error: FileNotFoundException) {
                throw MuxerException("The new file cannot be created", error)
            }
            val muxer = Mp4Muxer.Builder(SeekableMuxerOutput.of(outputStream))
                .experimentalSetFreeSpaceAfterFileTypeBox(indexSizeBytes.toInt())
                .build()

            return TrimmedVideoMuxer(muxer)
        }
    }
}
