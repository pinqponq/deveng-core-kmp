package core.platerecognition

import android.util.Size
import core.domain.camera.analysis.FrameAnalysisOutputFormat
import core.domain.camera.controller.CameraController
import core.platerecognition.engine.PlateRecognitionEngines
import core.platerecognition.manager.ModelSessionReleasePolicy
import core.platerecognition.manager.PlateRecognitionModelManager
import java.io.File

/**
 * Starts plate recognition with the models that [modelManager] has loaded. Call it on the main thread.
 *
 * @param modelManager Manager whose state is ready.
 * @param config Settings of the recognition, or null for the settings that the models were prepared with. The execution
 * provider and the thread counts are fixed when the models load, so they must equal the prepared ones. The release policy
 * must be [ModelSessionReleasePolicy.MANUAL].
 * @param onPlateRecognized Called on a background thread with every plate that enough reads agree on.
 * @param onError Called on a background thread when a frame could not be analyzed. The next frames are still analyzed.
 * @param debugLogTag Logcat tag for the timing of every analyzed frame, or null for no log.
 * @param analyzeEveryNthFrame Analyzes one of every this many camera frames.
 * @param minAnalysisIntervalMs Shortest time between the start of two analyses.
 * @param targetResolution Preferred size of the analyzed frames, or null for the CameraX default of 640x480.
 * @throws IllegalStateException when the models are not ready.
 */
fun CameraController.registerPlateRecognition(
    modelManager: PlateRecognitionModelManager,
    config: PlateRecognitionConfig? = null,
    onPlateRecognized: (PlateRecognitionResult) -> Unit,
    onError: (Throwable) -> Unit,
    debugLogTag: String? = null,
    analyzeEveryNthFrame: Int = 1,
    minAnalysisIntervalMs: Long = 0,
    targetResolution: Size? = null,
): PlateRecognitionHandle = registerPlateRecognitionAnalyzer(
    analyzer = createManagedPlateRecognitionAnalyzer(modelManager = modelManager, config = config),
    onPlateRecognized = onPlateRecognized,
    onError = onError,
    debugLogTag = debugLogTag,
    analyzeEveryNthFrame = analyzeEveryNthFrame,
    minAnalysisIntervalMs = minAnalysisIntervalMs,
    targetResolution = targetResolution,
    shouldCloseAfterDelivery = false,
)

/**
 * Starts plate recognition with its own models, which are released together with the handle.
 *
 * Call it on the main thread. The models are loaded during the call, which blocks the screen for
 * that time. Use the overload with a [PlateRecognitionModelManager] to load them in the background.
 *
 * @param detectorModelFile NanoDet model that finds the plate.
 * @param ocrModelFile fast-plate-ocr model that reads the plate.
 * @param config Settings of the recognition.
 * @param onPlateRecognized Called on a background thread with every plate that enough reads agree on.
 * @param onError Called on a background thread when a frame could not be analyzed. The next frames are still analyzed.
 * @param debugLogTag Logcat tag for the timing of every analyzed frame, or null for no log.
 * @param analyzeEveryNthFrame Analyzes one of every this many camera frames.
 * @param minAnalysisIntervalMs Shortest time between the start of two analyses.
 * @param targetResolution Preferred size of the analyzed frames, or null for the CameraX default of 640x480.
 */
fun CameraController.registerPlateRecognition(
    detectorModelFile: File,
    ocrModelFile: File,
    config: PlateRecognitionConfig = PlateRecognitionConfig(),
    onPlateRecognized: (PlateRecognitionResult) -> Unit,
    onError: (Throwable) -> Unit,
    debugLogTag: String? = null,
    analyzeEveryNthFrame: Int = 1,
    minAnalysisIntervalMs: Long = 0,
    targetResolution: Size? = null,
): PlateRecognitionHandle = registerPlateRecognitionAnalyzer(
    analyzer = PlateRecognitionAnalyzer(
        engines = PlateRecognitionEngines.open(
            detectorModelFile = detectorModelFile,
            ocrModelFile = ocrModelFile,
            config = config,
        ),
        config = config,
    ),
    onPlateRecognized = onPlateRecognized,
    onError = onError,
    debugLogTag = debugLogTag,
    analyzeEveryNthFrame = analyzeEveryNthFrame,
    minAnalysisIntervalMs = minAnalysisIntervalMs,
    targetResolution = targetResolution,
    shouldCloseAfterDelivery = config.modelSessionReleasePolicy == ModelSessionReleasePolicy.AFTER_SUCCESS,
)

private fun CameraController.registerPlateRecognitionAnalyzer(
    analyzer: PlateRecognitionAnalyzer,
    onPlateRecognized: (PlateRecognitionResult) -> Unit,
    onError: (Throwable) -> Unit,
    debugLogTag: String?,
    analyzeEveryNthFrame: Int,
    minAnalysisIntervalMs: Long,
    targetResolution: Size?,
    shouldCloseAfterDelivery: Boolean,
): PlateRecognitionHandle {
    val handle = ManagedPlateRecognitionHandle(unregister = { unregisterFrameAnalyzer(analyzer) })
    try {
        registerFrameAnalyzer(
            analyzer = analyzer,
            onResult = { result ->
                handle.deliver(
                    result = result,
                    onPlateRecognized = onPlateRecognized,
                    shouldCloseAfterDelivery = shouldCloseAfterDelivery,
                )
            },
            onError = { error -> handle.reportError(error = error, onError = onError) },
            debugLogTag = debugLogTag,
            analyzeEveryNthFrame = analyzeEveryNthFrame,
            minAnalysisIntervalMs = minAnalysisIntervalMs,
            outputImageFormat = FrameAnalysisOutputFormat.RGBA_8888,
            targetResolution = targetResolution,
            onClosed = handle::markClosed,
        )
    } catch (error: Throwable) {
        analyzer.close()
        throw error
    }

    return handle
}

internal fun createManagedPlateRecognitionAnalyzer(
    modelManager: PlateRecognitionModelManager,
    config: PlateRecognitionConfig? = null,
): PlateRecognitionAnalyzer {
    val modelSession = modelManager.openSession()
    return try {
        PlateRecognitionAnalyzer(
            engines = modelSession.engines,
            config = resolveManagedConfig(requestedConfig = config, preparedConfig = modelSession.preparedConfig),
            modelResource = modelSession,
        )
    } catch (error: Throwable) {
        modelSession.close()
        throw error
    }
}

private fun resolveManagedConfig(
    requestedConfig: PlateRecognitionConfig?,
    preparedConfig: PlateRecognitionConfig,
): PlateRecognitionConfig {
    val config = requestedConfig ?: preparedConfig
    require(config.modelSessionReleasePolicy == ModelSessionReleasePolicy.MANUAL) {
        "Manager-backed plate recognition requires ModelSessionReleasePolicy.MANUAL."
    }

    require(config.hasSameSessionOptionsAs(preparedConfig)) {
        "The execution provider and thread counts must equal those the models were prepared with."
    }

    return config
}

private fun PlateRecognitionConfig.hasSameSessionOptionsAs(other: PlateRecognitionConfig): Boolean =
    detectorConfig.toSessionOptions() == other.detectorConfig.toSessionOptions() &&
        ocrConfig.toSessionOptions() == other.ocrConfig.toSessionOptions()
