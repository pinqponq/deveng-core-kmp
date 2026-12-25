package core.domain.camera.compose

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import core.domain.camera.controller.CameraController
import core.domain.camera.enums.Directory
import core.domain.camera.enums.ImageFormat
import core.domain.camera.state.CameraConfiguration
import core.domain.camera.state.CameraKStateHolder
import core.presentation.theme.AppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class RecordingTimerInCameraPreviewTest {

    @Test
    fun record_withVideoModeSelected_showsTheTimer() = assertTimerIsShown(isVideoModeSelected = true)

    @Test
    fun record_withPhotoModeSelected_showsTheTimer() = assertTimerIsShown(isVideoModeSelected = false)

    private fun assertTimerIsShown(isVideoModeSelected: Boolean) = runComposeUiTest {
        val controller = CameraController(
            plugins = mutableListOf(),
            imageFormat = ImageFormat.JPEG,
            directory = Directory.PICTURES,
        )
        val stateHolder = CameraKStateHolder(
            cameraConfiguration = CameraConfiguration(),
            controllerFactory = { controller },
            coroutineScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
        stateHolder.updateUIState { it.copy(isRecording = true, recordingDurationMs = ELAPSED_MS) }

        setContent {
            AppTheme {
                DefaultCameraPreview(
                    controller = controller,
                    onImageCaptured = {},
                    stateHolder = stateHolder,
                    maxVideoRecordingDurationMs = MAX_DURATION_MS,
                    captureModeSelection = CameraCaptureModeSelection(
                        isVideoModeSelected = isVideoModeSelected,
                        onCaptureModeSelect = {},
                    ),
                )
            }
        }

        onNodeWithText(TIMER_TEXT).assertIsDisplayed()
    }

    private companion object {
        const val ELAPSED_MS = 2_000L
        const val MAX_DURATION_MS = 35_000L
        const val TIMER_TEXT = "0:02 / 0:35"
    }
}
