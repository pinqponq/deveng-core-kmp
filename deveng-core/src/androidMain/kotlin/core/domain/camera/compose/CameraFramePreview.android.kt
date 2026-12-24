package core.domain.camera.compose

import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import core.domain.camera.controller.CameraController

@Composable
internal actual fun rememberCameraFrameAspectRatio(controller: CameraController): Float? {
    val context = LocalContext.current
    val displayManager = remember(context) { context.getSystemService(DisplayManager::class.java) }
    // Read again after every configuration change, which a rotation is.
    return remember(displayManager, LocalConfiguration.current) {
        val screen = DisplayMetrics()
        @Suppress("DEPRECATION")
        displayManager.getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(screen)
        phoneCameraFrameAspectRatio(screenWidth = screen.widthPixels, screenHeight = screen.heightPixels)
    }
}

@Composable
internal actual fun rememberCameraOpenFailure(controller: CameraController): Throwable? = null

@Composable
internal actual fun CameraFrameSurface(controller: CameraController, modifier: Modifier) {
    CameraPreviewView(controller = controller, modifier = modifier)
}
