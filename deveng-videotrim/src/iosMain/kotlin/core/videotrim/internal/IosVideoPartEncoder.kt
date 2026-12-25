@file:OptIn(ExperimentalForeignApi::class)

package core.videotrim.internal

import core.videotrim.VideoTrimRequest
import kotlin.concurrent.Volatile
import kotlin.coroutines.resume
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVEncoderBitRateKey
import platform.AVFAudio.AVFormatIDKey
import platform.AVFAudio.AVLinearPCMBitDepthKey
import platform.AVFAudio.AVLinearPCMIsBigEndianKey
import platform.AVFAudio.AVLinearPCMIsFloatKey
import platform.AVFAudio.AVLinearPCMIsNonInterleaved
import platform.AVFAudio.AVNumberOfChannelsKey
import platform.AVFAudio.AVSampleRateKey
import platform.AVFoundation.*
import platform.CoreAudioTypes.kAudioFormatLinearPCM
import platform.CoreAudioTypes.kAudioFormatMPEG4AAC
import platform.CoreFoundation.CFRelease
import platform.CoreMedia.CMSampleBufferGetPresentationTimeStamp
import platform.CoreMedia.CMTimeRangeFromTimeToTime
import platform.CoreVideo.kCVPixelBufferPixelFormatTypeKey
import platform.CoreVideo.kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange
import platform.Foundation.CFBridgingRelease
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.darwin.dispatch_queue_create
import platform.darwin.dispatch_sync

private const val PROGRESS_INTERVAL_MILLIS = 200L
private const val AUDIO_SAMPLE_RATE = 44_100
private const val AUDIO_CHANNEL_COUNT = 2
private const val AUDIO_BIT_DEPTH = 16
private const val KEY_FRAME_INTERVAL_SECONDS = 1

internal class IosVideoPartEncoder : VideoPartEncoder {
    override fun createOutputPath(): String = NSTemporaryDirectory().removeSuffix("/") + "/${NSUUID().UUIDString}.mp4"

    override fun delete(filePath: String) {
        NSFileManager.defaultManager.removeItemAtPath(filePath, error = null)
    }

    override suspend fun encode(
        request: VideoTrimRequest,
        plan: VideoEncodingPlan,
        outputPath: String,
        onProgress: (Float) -> Unit,
    ) = coroutineScope {
        val export = withContext(Dispatchers.IO) { VideoPartExport(request, plan, outputPath) }
        val progressJob = launch {
            while (true) {
                onProgress(export.progress)
                delay(PROGRESS_INTERVAL_MILLIS)
            }
        }
        try {
            withContext(Dispatchers.IO) { export.run() }
        } finally {
            progressJob.cancel()
            deleteWorkingCopies(outputPath)
        }
    }

    /** The system leaves the file it used for `shouldOptimizeForNetworkUse` next to the new one, as large as the video. */
    private fun deleteWorkingCopies(outputPath: String) {
        val folder = outputPath.substringBeforeLast("/")
        val workingCopyPrefix = outputPath.substringAfterLast("/") + ".sb-"

        NSFileManager.defaultManager.contentsOfDirectoryAtPath(folder, error = null).orEmpty()
            .filter { it.toString().startsWith(workingCopyPrefix) }
            .forEach { delete("$folder/$it") }
    }
}

/**
 * Decodes the requested part and encodes it again. The reader hands out only pictures and sound inside the part, so nothing
 * else of the source can reach the new file.
 */
private class VideoPartExport(
    private val request: VideoTrimRequest,
    private val plan: VideoEncodingPlan,
    outputPath: String,
) {
    private val asset = createVideoAsset(request.sourcePath)
    private val reader = createWithError("The video cannot be read") { AVAssetReader.assetReaderWithAsset(asset, error = it) }.apply {
        timeRange = CMTimeRangeFromTimeToTime(request.startMillis.toMediaTime(), request.endMillis.toMediaTime())
    }
    private val writer = createWithError("The new file cannot be written") {
        AVAssetWriter.assetWriterWithURL(NSURL.fileURLWithPath(outputPath), fileType = AVFileTypeMPEG4!!, error = it)
    }.apply { shouldOptimizeForNetworkUse = true }
    private val tracks = listOfNotNull(createVideoTrack(), createAudioTrack())

    @Volatile
    var progress: Float = 0f
        private set

    suspend fun run() {
        check(reader.startReading()) { "The video cannot be read: ${reader.error}" }
        check(writer.startWriting()) { "The new file cannot be written: ${writer.error}" }
        writer.startSessionAtSourceTime(request.startMillis.toMediaTime())

        try {
            coroutineScope { tracks.forEach { track -> launch { copySamples(track) } } }
        } catch (error: Throwable) {
            // Neither the reader nor the writer may be cancelled while a sample is on its way between them.
            tracks.forEach { track -> dispatch_sync(track.queue) {} }
            reader.cancelReading()
            writer.cancelWriting()
            throw error
        }

        if (writer.status == AVAssetWriterStatusFailed) {
            reader.cancelReading()
            error("The new file cannot be written: ${writer.error}")
        }
        // Reading also ends without an error value from the output when it fails, for example in the background.
        if (reader.status != AVAssetReaderStatusCompleted) {
            writer.cancelWriting()
            error("The video cannot be read: ${reader.error}")
        }
        // The writer cannot be cancelled here, and the caller deletes the file only after this returns.
        withContext(NonCancellable) { finishWriting() }
        check(writer.status == AVAssetWriterStatusCompleted) { "The new file cannot be written: ${writer.error}" }
    }

    private suspend fun finishWriting() = suspendCancellableCoroutine { continuation ->
        writer.finishWritingWithCompletionHandler { continuation.resume(Unit) }
    }

    private suspend fun copySamples(track: ExportTrack) = suspendCancellableCoroutine { continuation ->
        var isFinished = false
        track.input.requestMediaDataWhenReadyOnQueue(track.queue) {
            while (!isFinished && track.input.readyForMoreMediaData) {
                if (continuation.isActive && autoreleasepool { copyNextSample(track) }) continue
                isFinished = true
                if (continuation.isActive) {
                    track.input.markAsFinished()
                    continuation.resume(Unit)
                }
            }
        }
    }

    private fun copyNextSample(track: ExportTrack): Boolean {
        val sample = track.output.copyNextSampleBuffer() ?: return false
        try {
            if (track.isVideo) {
                val writtenMillis = CMSampleBufferGetPresentationTimeStamp(sample).toMillis() - request.startMillis
                progress = (writtenMillis.toFloat() / (request.endMillis - request.startMillis)).coerceIn(0f, 1f)
            }

            return track.input.appendSampleBuffer(sample)
        } finally {
            CFRelease(sample)
        }
    }

    private fun createVideoTrack(): ExportTrack {
        val videoTracks = asset.tracksWithMediaType(AVMediaTypeVideo)
        check(videoTracks.isNotEmpty()) { "The file has no readable video track" }
        // The composition turns the picture upright and converts HDR colors to standard ones, which H.264 holds.
        val composition = AVMutableVideoComposition.videoCompositionWithPropertiesOfAsset(asset).apply {
            setColorPrimaries(AVVideoColorPrimaries_ITU_R_709_2)
            setColorTransferFunction(AVVideoTransferFunction_ITU_R_709_2)
            setColorYCbCrMatrix(AVVideoYCbCrMatrix_ITU_R_709_2)
        }
        val output = AVAssetReaderVideoCompositionOutput(
            videoTracks = videoTracks,
            videoSettings = mapOf<Any?, Any?>(
                CFBridgingRelease(kCVPixelBufferPixelFormatTypeKey) to kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange,
            ),
        ).apply {
            videoComposition = composition
            alwaysCopiesSampleData = false
        }
        val input = AVAssetWriterInput(mediaType = AVMediaTypeVideo!!, outputSettings = videoSettings())

        return addTrack(ExportTrack("video", output, input, isVideo = true))
    }

    private fun createAudioTrack(): ExportTrack? {
        val audioBitrate = plan.audioBitrate ?: return null
        val audioTrack = findAudioTrack() ?: return null
        val output = AVAssetReaderAudioMixOutput(
            audioTracks = listOf(audioTrack),
            audioSettings = mapOf<Any?, Any?>(
                AVFormatIDKey to kAudioFormatLinearPCM,
                AVSampleRateKey to AUDIO_SAMPLE_RATE,
                AVNumberOfChannelsKey to AUDIO_CHANNEL_COUNT,
                AVLinearPCMBitDepthKey to AUDIO_BIT_DEPTH,
                AVLinearPCMIsFloatKey to false,
                AVLinearPCMIsBigEndianKey to false,
                AVLinearPCMIsNonInterleaved to false,
            ),
        ).apply { alwaysCopiesSampleData = false }
        val input = AVAssetWriterInput(
            mediaType = AVMediaTypeAudio!!,
            outputSettings = mapOf<Any?, Any?>(
                AVFormatIDKey to kAudioFormatMPEG4AAC,
                AVSampleRateKey to AUDIO_SAMPLE_RATE,
                AVNumberOfChannelsKey to AUDIO_CHANNEL_COUNT,
                AVEncoderBitRateKey to audioBitrate,
            ),
        )

        return addTrack(ExportTrack("audio", output, input, isVideo = false))
    }

    /** One sound only: a video with spatial audio holds the same sound a second time in a format for headphones. */
    private fun findAudioTrack(): AVAssetTrack? {
        val audioTracks = asset.tracksWithMediaType(AVMediaTypeAudio).filterIsInstance<AVAssetTrack>().filter { it.decodable }

        return audioTracks.firstOrNull { it.enabled } ?: audioTracks.firstOrNull()
    }

    private fun addTrack(track: ExportTrack): ExportTrack {
        track.input.expectsMediaDataInRealTime = false
        check(reader.canAddOutput(track.output)) { "The ${track.name} track cannot be read" }
        check(writer.canAddInput(track.input)) { "The ${track.name} track cannot be written" }
        reader.addOutput(track.output)
        writer.addInput(track.input)

        return track
    }

    // Pictures in display order need no reordering information, which players read as a shift of the start.
    private fun videoSettings(): Map<Any?, Any?> = mapOf(
        AVVideoCodecKey to AVVideoCodecTypeH264,
        AVVideoWidthKey to plan.widthPixels,
        AVVideoHeightKey to plan.heightPixels,
        AVVideoColorPropertiesKey to mapOf<Any?, Any?>(
            AVVideoColorPrimariesKey to AVVideoColorPrimaries_ITU_R_709_2,
            AVVideoTransferFunctionKey to AVVideoTransferFunction_ITU_R_709_2,
            AVVideoYCbCrMatrixKey to AVVideoYCbCrMatrix_ITU_R_709_2,
        ),
        AVVideoCompressionPropertiesKey to mapOf<Any?, Any?>(
            AVVideoAverageBitRateKey to plan.videoBitrate,
            AVVideoProfileLevelKey to AVVideoProfileLevelH264HighAutoLevel,
            AVVideoMaxKeyFrameIntervalDurationKey to KEY_FRAME_INTERVAL_SECONDS,
            AVVideoAllowFrameReorderingKey to false,
        ),
    )

    private class ExportTrack(
        val name: String,
        val output: AVAssetReaderOutput,
        val input: AVAssetWriterInput,
        val isVideo: Boolean,
    ) {
        val queue = dispatch_queue_create("global.deveng.videotrim.$name", null)
    }
}

// Needs the factory functions of AVFoundation: a constructor throws an exception without a message instead of returning null.
private fun <T : Any> createWithError(message: String, create: (CPointer<ObjCObjectVar<NSError?>>) -> T?): T = memScoped {
    val error = alloc<ObjCObjectVar<NSError?>>()
    create(error.ptr) ?: error("$message: ${error.value}")
}
