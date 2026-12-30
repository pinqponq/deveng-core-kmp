package global.deveng.core

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import core.domain.camera.compose.CameraPreviewView
import core.domain.camera.compose.rememberCameraKState
import core.domain.camera.controller.CameraController
import core.domain.camera.permissions.providePermissions
import core.domain.camera.state.CameraKState
import core.platerecognition.PlateRecognitionResult
import core.platerecognition.manager.PlateRecognitionModelManager
import core.platerecognition.manager.PlateRecognitionPreparationState
import core.platerecognition.registerPlateRecognition
import core.presentation.component.CustomButton
import core.presentation.component.CustomIconButton
import core.presentation.theme.CoreRegularTextStyle
import deveng_core_kmp.sample.composeapp.generated.resources.Res
import deveng_core_kmp.sample.composeapp.generated.resources.ic_arrow_left

private const val ANY_MIME_TYPE = "*/*"

/** Picks the two model files, loads them, then reads plates from the live camera. */
@Composable
internal fun PlateRecognitionDemoScreen(
    viewModel: PlateRecognitionDemoViewModel,
    onBack: () -> Unit,
) {
    val missingModels by viewModel.missingModels.collectAsState()
    val modelError by viewModel.modelError.collectAsState()
    val preparationState by viewModel.modelManager.state.collectAsState()
    BackHandler(onBack = onBack)
    LaunchedEffect(viewModel) { viewModel.prepareModels() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CustomIconButton(
            icon = Res.drawable.ic_arrow_left,
            iconDescription = "Back",
            onClick = onBack,
        )

        // A file that is not a usable model must be replaceable.
        val selectableModels = if (preparationState is PlateRecognitionPreparationState.Failed) {
            PlateRecognitionModelType.entries
        } else {
            missingModels
        }

        selectableModels.forEach { modelType ->
            ModelPickerButton(
                modelType = modelType,
                onModelPicked = { source -> viewModel.importModel(modelType = modelType, source = source) },
            )
        }

        modelError?.let { message -> Text(text = message, style = CoreRegularTextStyle()) }

        when (val state = preparationState) {
            PlateRecognitionPreparationState.Idle ->
                Text(text = "Pick the detector and the OCR model.", style = CoreRegularTextStyle())

            PlateRecognitionPreparationState.Loading, PlateRecognitionPreparationState.Warming ->
                Text(text = "Loading the models...", style = CoreRegularTextStyle())

            PlateRecognitionPreparationState.Ready -> CameraPermissionGate {
                PlateRecognitionCamera(modelManager = viewModel.modelManager)
            }

            is PlateRecognitionPreparationState.Failed -> {
                Text(text = "The models could not be loaded: ${state.error}", style = CoreRegularTextStyle())
                CustomButton(text = "Try again", onClick = viewModel::prepareModels)
            }

            PlateRecognitionPreparationState.Closed -> Unit
        }
    }
}

@Composable
private fun ModelPickerButton(
    modelType: PlateRecognitionModelType,
    onModelPicked: (Uri) -> Unit,
) {
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        source?.let(onModelPicked)
    }

    CustomButton(
        text = "Pick ${modelType.fileName}",
        onClick = { modelPicker.launch(arrayOf(ANY_MIME_TYPE)) },
    )
}

@Composable
private fun CameraPermissionGate(content: @Composable () -> Unit) {
    val permissions = providePermissions()
    var hasCameraPermission by remember { mutableStateOf(permissions.hasCameraPermission()) }
    var isPermissionDenied by remember { mutableStateOf(false) }

    when {
        hasCameraPermission -> content()
        isPermissionDenied -> Text(text = "Camera permission was denied.", style = CoreRegularTextStyle())
        else -> permissions.RequestCameraPermission(
            onGranted = { hasCameraPermission = true },
            onDenied = { isPermissionDenied = true },
        )
    }
}

@Composable
private fun PlateRecognitionCamera(modelManager: PlateRecognitionModelManager) {
    val cameraState by rememberCameraKState()

    when (val state = cameraState) {
        CameraKState.Initializing -> Text(text = "Opening the camera...", style = CoreRegularTextStyle())
        is CameraKState.Error -> Text(text = state.message, style = CoreRegularTextStyle())
        is CameraKState.Ready -> LivePlateRecognition(modelManager = modelManager, controller = state.controller)
    }
}

/** Recognition stops after one plate, so "Scan again" registers it again. */
@Composable
private fun LivePlateRecognition(
    modelManager: PlateRecognitionModelManager,
    controller: CameraController,
) {
    var scanCount by remember { mutableIntStateOf(0) }
    var recognizedPlate by remember { mutableStateOf<PlateRecognitionResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(controller, modelManager, scanCount) {
        val handle = controller.registerPlateRecognition(
            modelManager = modelManager,
            onPlateRecognized = { result -> recognizedPlate = result },
            onError = { error -> errorMessage = error.toString() },
        )

        onDispose { handle.close() }
    }

    CameraPreviewView(
        controller = controller,
        modifier = Modifier.fillMaxWidth().height(360.dp),
    )

    errorMessage?.let { message -> Text(text = message, style = CoreRegularTextStyle()) }

    recognizedPlate?.let { result ->
        Text(
            text = "${result.plate} (${(result.confidence * 100).toInt()}%)",
            style = CoreRegularTextStyle(),
        )

        result.fullFrame?.let { frame ->
            Image(
                bitmap = remember(frame) { frame.bitmap.asImageBitmap() },
                contentDescription = "Camera frame of the recognized plate",
                modifier = Modifier.fillMaxWidth().height(160.dp),
                contentScale = ContentScale.Fit,
            )
        }

        CustomButton(
            text = "Scan again",
            onClick = {
                recognizedPlate = null
                errorMessage = null
                scanCount++
            },
        )
    }
}
