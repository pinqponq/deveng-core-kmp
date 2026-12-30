package global.deveng.core

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import core.util.image.PhotoSaveUtils
import core.util.video.VideoSaveUtils

class AppActivity : ComponentActivity() {
    private val plateRecognitionDemoViewModel: PlateRecognitionDemoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PhotoSaveUtils.setApplicationContext(applicationContext)
        VideoSaveUtils.setApplicationContext(applicationContext)
        setContent {
            App(
                plateRecognitionDemoScreen = { onBack ->
                    PlateRecognitionDemoScreen(viewModel = plateRecognitionDemoViewModel, onBack = onBack)
                },
            )
        }
    }
}
