package core.platerecognition.fake

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.engine.PlateDetectorEngine
import core.platerecognition.nanodet.model.PlateDetectionResult

internal class FakePlateDetectorEngine(
    private val detection: PlateDetectionResult? = null,
    private val onDetect: () -> Unit = {},
    private val onWarmUp: () -> Unit = {},
) : PlateDetectorEngine {
    @Volatile
    var detectCount = 0
        private set

    @Volatile
    var closeCount = 0
        private set

    override fun detect(frame: AndroidCameraFrame): PlateDetectionResult? {
        detectCount++
        onDetect()
        return detection
    }

    override fun warmUp() {
        onWarmUp()
    }

    override fun close() {
        closeCount++
    }
}
