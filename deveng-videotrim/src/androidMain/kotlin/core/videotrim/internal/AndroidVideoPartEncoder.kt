@file:OptIn(UnstableApi::class)

package core.videotrim.internal

import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR
import android.media.MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.muxer.Muxer
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.DefaultMuxer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.EncoderUtil
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.google.common.collect.ImmutableList
import core.util.CustomLogger
import core.videotrim.VideoTrimRequest
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private const val OUTPUT_FOLDER = "video_trim"
private const val PROGRESS_INTERVAL_MILLIS = 200L
private const val PERCENT = 100f
private const val MICROS_PER_MILLI = 1_000L
private const val READ_AHEAD_MILLIS = 1_000L

internal class AndroidVideoPartEncoder(private val context: Context) : VideoPartEncoder {
    override fun createOutputPath(): String {
        val folder = File(context.cacheDir, OUTPUT_FOLDER).apply { mkdirs() }

        return File(folder, "${UUID.randomUUID()}.mp4").absolutePath
    }

    override fun delete(filePath: String) {
        File(filePath).delete()
    }

    // A Transformer works only on the thread that created it, and that thread needs a looper.
    override suspend fun encode(
        request: VideoTrimRequest,
        plan: VideoEncodingPlan,
        outputPath: String,
        onProgress: (Float) -> Unit,
    ) = coroutineScope {
        val progress = MutableStateFlow(0f)
        val progressJob = launch { progress.collect { onProgress(it) } }
        withContext(Dispatchers.Main) {
            val transformer = createTransformer(plan)
            val measuringJob = launch { measureProgress(transformer, progress) }
            transformer.export(createComposition(request, plan), outputPath)
            measuringJob.cancel()
        }
        progressJob.cancel()
    }

    // Requesting a bit rate also makes the Transformer encode every picture again. Without it the file could keep the
    // pictures between the last key frame and the start, only hidden from the player.
    private fun createTransformer(plan: VideoEncodingPlan): Transformer {
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setVideoEncoder(plan)
            .apply {
                plan.audioBitrate?.let { bitrate ->
                    setRequestedAudioEncoderSettings(AudioEncoderSettings.Builder().setBitrate(bitrate).build())
                }
            }
            .build()

        return Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoderFactory)
            .setMuxerFactory(MuxerWithoutMetadata.Factory(DefaultMuxer.Factory()))
            .build()
    }

    /**
     * With a variable bit rate Android keeps a minimum quality and writes far more than a size limit allows. Some hardware
     * encoders know no other mode, and then a software encoder does the work.
     */
    private fun DefaultEncoderFactory.Builder.setVideoEncoder(plan: VideoEncodingPlan): DefaultEncoderFactory.Builder {
        val encoders = if (plan.isBitrateLimited) findConstantBitrateEncoders() else emptyList()
        if (encoders.isNotEmpty()) setVideoEncoderSelector { ImmutableList.copyOf(encoders) }

        return setRequestedVideoEncoderSettings(
            VideoEncoderSettings.Builder()
                .setBitrate(plan.videoBitrate)
                .setBitrateMode(if (encoders.isEmpty()) BITRATE_MODE_VBR else BITRATE_MODE_CBR)
                .build()
        )
    }

    private fun findConstantBitrateEncoders(): List<MediaCodecInfo> {
        val encoders = EncoderUtil.getSupportedEncoders(MimeTypes.VIDEO_H264)
            .filter { EncoderUtil.isBitrateModeSupported(it, MimeTypes.VIDEO_H264, BITRATE_MODE_CBR) }

        return encoders.filter { EncoderUtil.isHardwareAccelerated(it, MimeTypes.VIDEO_H264) }.ifEmpty { encoders }
    }

    // Media3 stops reading at the first stored picture behind the end. Files often store such a picture before others that are
    // shown earlier, and those would be lost. So the pictures are read further than needed and the extra ones are dropped.
    private fun createComposition(request: VideoTrimRequest, plan: VideoEncodingPlan): Composition {
        val pictureSize =
            Presentation.createForWidthAndHeight(plan.widthPixels, plan.heightPixels, Presentation.LAYOUT_SCALE_TO_FIT)
        val lastPictures = PictureEndEffect(endMicros = (request.endMillis - request.startMillis) * MICROS_PER_MILLI)
        val pictures = EditedMediaItem.Builder(request.toMediaItem(endMillis = request.endMillis + READ_AHEAD_MILLIS))
            .setRemoveAudio(true)
            .setEffects(Effects(emptyList(), listOf(lastPictures, pictureSize)))
            .build()
        val sound = plan.audioBitrate?.let {
            EditedMediaItem.Builder(request.toMediaItem(request.endMillis)).setRemoveVideo(true).build()
        }
        val sequences = listOfNotNull(pictures, sound).map { EditedMediaItemSequence.Builder(it).build() }

        return Composition.Builder(sequences)
            .setHdrMode(hdrMode())
            .build()
    }

    private fun VideoTrimRequest.toMediaItem(endMillis: Long): MediaItem {
        val clippingConfiguration = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMillis)
            .setEndPositionMs(endMillis)
            .build()

        return MediaItem.Builder()
            .setUri(sourcePath.toVideoUri())
            .setClippingConfiguration(clippingConfiguration)
            .build()
    }

    // H.264 holds standard colors only. OpenGL converts HDR on every device from Android 10 on, older ones need the decoder.
    private fun hdrMode(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
    } else {
        Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_MEDIACODEC
    }

    private suspend fun Transformer.export(composition: Composition, outputPath: String) = try {
        awaitExport(composition, outputPath)
    } catch (cancellation: CancellationException) {
        stopExport()
        throw cancellation
    }

    // It throws when a codec fails while it is released, but the user has already cancelled.
    private fun Transformer.stopExport() {
        try {
            cancel()
        } catch (error: RuntimeException) {
            CustomLogger.log("The cancelled video export did not stop cleanly: ${error.stackTraceToString()}")
        }
    }

    private suspend fun Transformer.awaitExport(composition: Composition, outputPath: String) =
        suspendCancellableCoroutine { continuation ->
            addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) = continuation.resume(Unit)

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) = continuation.resumeWithException(exportException)
                }
            )
            start(composition, outputPath)
        }

    private suspend fun measureProgress(transformer: Transformer, progress: MutableStateFlow<Float>) {
        val progressHolder = ProgressHolder()
        while (true) {
            if (transformer.getProgress(progressHolder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                progress.value = progressHolder.progress / PERCENT
            }
            delay(PROGRESS_INTERVAL_MILLIS)
        }
    }
}

/** Without this the location of the source would be copied into the new file. */
private class MuxerWithoutMetadata(private val muxer: Muxer) : Muxer by muxer {
    override fun addMetadataEntry(metadataEntry: Metadata.Entry) = Unit

    class Factory(private val muxerFactory: Muxer.Factory) : Muxer.Factory by muxerFactory {
        override fun create(path: String): Muxer = MuxerWithoutMetadata(muxerFactory.create(path))
    }
}
