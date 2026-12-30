package core.platerecognition.manager

import core.platerecognition.PlateRecognitionConfig
import java.io.File

/**
 * The detector and OCR model files plus the settings used to prepare them.
 *
 * A registration without its own settings uses [config].
 *
 * File-backed model artifacts remain owned by the consumer application. The model manager only
 * owns the native sessions created from these files.
 */
data class PlateRecognitionModelSpec(
    val detectorModelFile: File,
    val ocrModelFile: File,
    val config: PlateRecognitionConfig = PlateRecognitionConfig()
)
