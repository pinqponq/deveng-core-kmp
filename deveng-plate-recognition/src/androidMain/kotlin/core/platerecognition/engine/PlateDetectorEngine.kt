package core.platerecognition.engine

import core.domain.camera.analysis.AndroidCameraFrame
import core.platerecognition.nanodet.model.PlateDetectionResult

internal interface PlateDetectorEngine : AutoCloseable {
    fun detect(frame: AndroidCameraFrame): PlateDetectionResult?

    fun warmUp() {}
}
