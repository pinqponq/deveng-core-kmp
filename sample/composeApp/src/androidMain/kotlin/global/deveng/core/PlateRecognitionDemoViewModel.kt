package global.deveng.core

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import core.platerecognition.manager.PlateRecognitionModelManager
import core.platerecognition.manager.PlateRecognitionModelSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal enum class PlateRecognitionModelType(val fileName: String) {
    DETECTOR(fileName = "plate_detector.onnx"),
    OCR(fileName = "fast_plate_ocr.onnx"),
}

/** Keeps the plate recognition models of the demo loaded while its screens open and close. */
internal class PlateRecognitionDemoViewModel(application: Application) : AndroidViewModel(application) {
    private val modelDirectory = File(application.filesDir, "models")
    private val _missingModels = MutableStateFlow(findMissingModels())
    private val _modelError = MutableStateFlow<String?>(null)

    val modelManager = PlateRecognitionModelManager()
    val missingModels = _missingModels.asStateFlow()
    val modelError = _modelError.asStateFlow()

    fun importModel(modelType: PlateRecognitionModelType, source: Uri) {
        viewModelScope.launch {
            _modelError.value = null
            try {
                withContext(Dispatchers.IO) { copyModel(modelType = modelType, source = source) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _modelError.value = error.toString()
                return@launch
            }

            _missingModels.value = findMissingModels()
            prepareModels()
        }
    }

    /** Loads the models in the background once both files are there. */
    fun prepareModels() {
        if (findMissingModels().isNotEmpty()) return

        modelManager.prepareModels(
            PlateRecognitionModelSpec(
                detectorModelFile = modelFile(PlateRecognitionModelType.DETECTOR),
                ocrModelFile = modelFile(PlateRecognitionModelType.OCR),
            ),
        )
    }

    override fun onCleared() {
        modelManager.close()
    }

    private fun findMissingModels(): List<PlateRecognitionModelType> =
        PlateRecognitionModelType.entries.filterNot { modelType -> modelFile(modelType).isFile }

    private fun modelFile(modelType: PlateRecognitionModelType) = File(modelDirectory, modelType.fileName)

    /** Copies to a temporary file first, so that an interrupted copy never looks like a complete model. */
    private fun copyModel(modelType: PlateRecognitionModelType, source: Uri) {
        modelDirectory.mkdirs()
        val temporaryFile = File(modelDirectory, "${modelType.fileName}.part")
        try {
            val input = checkNotNull(getApplication<Application>().contentResolver.openInputStream(source)) {
                "The selected model could not be opened."
            }

            input.use { modelInput -> temporaryFile.outputStream().use(modelInput::copyTo) }
            check(temporaryFile.renameTo(modelFile(modelType))) { "The selected model could not be saved." }
        } finally {
            temporaryFile.delete()
        }
    }
}
