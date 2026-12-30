package core.domain.camera.controller

import android.util.Size
import androidx.camera.core.ImageAnalysis
import core.domain.camera.analysis.FrameAnalysisOutputFormat

/**
 * What a frame analyzer needs from the one [ImageAnalysis] use case that all analyzers share.
 *
 * @param isPreviewAspectRatioUsed False keeps the frame size that CameraX chooses, which is what the camera uses while
 * only an [ImageAnalysis.Analyzer], such as the QR scanner, is registered.
 */
internal data class FrameAnalysisSettings(
    val outputImageFormat: FrameAnalysisOutputFormat = FrameAnalysisOutputFormat.YUV_420_888,
    val targetResolution: Size? = null,
    val isPreviewAspectRatioUsed: Boolean = false,
)

internal fun resolveFrameAnalysisSettings(
    requestedSettings: List<FrameAnalysisSettings>,
    hasImageAnalyzer: Boolean,
): FrameAnalysisSettings {
    val outputImageFormats = requestedSettings.map { settings -> settings.outputImageFormat }.distinct()
    val targetResolutions = requestedSettings.mapNotNull { settings -> settings.targetResolution }.distinct()
    check(outputImageFormats.size <= 1) { "All frame analyzers must use the same output image format." }
    check(targetResolutions.size <= 1) { "All frame analyzers must use the same target resolution." }

    val outputImageFormat = outputImageFormats.singleOrNull() ?: FrameAnalysisOutputFormat.YUV_420_888
    check(!hasImageAnalyzer || outputImageFormat == FrameAnalysisOutputFormat.YUV_420_888) {
        "An ImageAnalysis.Analyzer, such as the QR scanner, cannot run together with a frame analyzer that uses $outputImageFormat."
    }

    return FrameAnalysisSettings(
        outputImageFormat = outputImageFormat,
        targetResolution = targetResolutions.singleOrNull(),
        isPreviewAspectRatioUsed = requestedSettings.isNotEmpty(),
    )
}

internal fun FrameAnalysisOutputFormat.toCameraXOutputImageFormat(): Int = when (this) {
    FrameAnalysisOutputFormat.YUV_420_888 -> ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888
    FrameAnalysisOutputFormat.RGBA_8888 -> ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
}
