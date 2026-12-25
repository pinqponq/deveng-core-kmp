package global.deveng.core

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.domain.camera.compose.CameraPreviewView
import core.domain.camera.compose.rememberCameraKState
import core.domain.camera.state.CameraKState
import core.presentation.component.CustomIconButton
import core.presentation.theme.CoreMediumTextStyle
import deveng_core_kmp.sample.composeapp.generated.resources.Res
import deveng_core_kmp.sample.composeapp.generated.resources.ic_arrow_left

/**
 * `CameraPreviewView` in a layout of its own, with a placeholder until the first camera picture. A double tap switches
 * the lens. Open "Open Camera" first to grant the camera permission.
 */
@Composable
internal fun CustomCameraPreviewDemoScreen(onBack: () -> Unit) {
    val cameraState by rememberCameraKState()
    Column(modifier = Modifier.fillMaxSize().background(Color.White).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CustomIconButton(icon = Res.drawable.ic_arrow_left, iconDescription = "Back", onClick = onBack)
            Text(text = "Custom camera preview", style = CoreMediumTextStyle().copy(fontSize = 16.sp))
        }

        val previewModifier = Modifier.fillMaxSize().padding(16.dp).clip(RoundedCornerShape(20.dp))
        when (val state = cameraState) {
            is CameraKState.Initializing -> CameraPreviewPlaceholder(modifier = previewModifier)
            is CameraKState.Ready -> CameraPreviewView(controller = state.controller, modifier = previewModifier) {
                CameraPreviewPlaceholder()
            }

            is CameraKState.Error -> Text(text = "The camera did not open", modifier = Modifier.padding(16.dp))
        }
    }
}
