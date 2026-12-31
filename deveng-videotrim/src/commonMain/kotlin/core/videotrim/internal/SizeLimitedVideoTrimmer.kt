package core.videotrim.internal

import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import core.videotrim.VideoTrimSizeLimitException
import core.videotrim.VideoTrimmer
import kotlinx.coroutines.CancellationException

private const val ATTEMPT_COUNT = 3
private const val RETRY_SIZE_SHARE = 0.9

internal interface VideoFileReader {
    suspend fun readMetadata(sourcePath: String): VideoMetadata

    suspend fun readSizeBytes(filePath: String): Long
}

internal interface VideoPartEncoder {
    /** An address no file uses yet. */
    fun createOutputPath(): String

    /** Writes the part of the source between the two times to [outputPath], and nothing else of the source. */
    suspend fun encode(request: VideoTrimRequest, plan: VideoEncodingPlan, outputPath: String, onProgress: (Float) -> Unit)

    fun delete(filePath: String)
}

/** Encodes again with a lower bit rate while the result is over the size limit. Some encoders write twice the size they were asked for. */
internal class SizeLimitedVideoTrimmer(
    private val fileReader: VideoFileReader,
    private val partEncoder: VideoPartEncoder,
) : VideoTrimmer {
    override val isSupported: Boolean = true

    override suspend fun readMetadata(sourcePath: String): VideoMetadata = fileReader.readMetadata(sourcePath)

    override suspend fun trim(request: VideoTrimRequest, onProgress: (progress: Float, attempt: Int) -> Unit): VideoTrimResult = try {
        trimToSizeLimit(request, onProgress)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        VideoTrimResult.Failed(error)
    }

    private suspend fun trimToSizeLimit(
        request: VideoTrimRequest,
        onProgress: (progress: Float, attempt: Int) -> Unit,
    ): VideoTrimResult {
        val metadata = fileReader.readMetadata(request.sourcePath)
        val maxSizeBytes = request.maxSizeBytes ?: Long.MAX_VALUE

        var retryVideoBitrate: Int? = null
        for (attempt in 1..ATTEMPT_COUNT) {
            val plan = VideoEncodingPlanner.createPlan(
                metadata = metadata,
                durationMillis = request.endMillis - request.startMillis,
                maxSizeBytes = request.maxSizeBytes,
                retryVideoBitrate = retryVideoBitrate,
            ) ?: throw VideoTrimSizeLimitException(maxSizeBytes)
            val outputPath = partEncoder.createOutputPath()
            val sizeBytes = encode(request, plan, outputPath) { onProgress(it, attempt) }
            if (sizeBytes <= maxSizeBytes) {
                return VideoTrimResult.Success(outputPath, sizeBytes, request.startMillis, request.endMillis, metadata)
            }
            partEncoder.delete(outputPath)
            retryVideoBitrate = plan.videoBitrateForRetry(sizeBytes, maxSizeBytes)
        }

        throw VideoTrimSizeLimitException(maxSizeBytes)
    }

    /** Assumes that the encoder misses the next bit rate by the same factor. The sound always has the size it was asked for. */
    private fun VideoEncodingPlan.videoBitrateForRetry(sizeBytes: Long, maxSizeBytes: Long): Int {
        val allowedVideoSizeBytes = maxSizeBytes * RETRY_SIZE_SHARE - estimatedAudioSizeBytes

        return (videoBitrate * allowedVideoSizeBytes / (sizeBytes - estimatedAudioSizeBytes)).toInt()
    }

    private suspend fun encode(
        request: VideoTrimRequest,
        plan: VideoEncodingPlan,
        outputPath: String,
        onProgress: (Float) -> Unit,
    ): Long {
        var isComplete = false
        try {
            partEncoder.encode(request, plan, outputPath, onProgress)
            val sizeBytes = fileReader.readSizeBytes(outputPath)
            isComplete = true
            return sizeBytes
        } finally {
            if (!isComplete) partEncoder.delete(outputPath)
        }
    }
}
