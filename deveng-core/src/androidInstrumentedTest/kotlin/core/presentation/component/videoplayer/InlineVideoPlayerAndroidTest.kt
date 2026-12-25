package core.presentation.component.videoplayer

import android.content.Intent
import android.graphics.Matrix
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InlineVideoPlayerAndroidTest {
    private data class Picture(val alpha: Float, val verticalScale: Float)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val shownPictures = Channel<Picture>(Channel.UNLIMITED)
    private var launchedActivity: ComponentActivity? = null

    @AfterTest
    fun finishActivity() {
        instrumentation.runOnMainSync { launchedActivity?.finish() }
    }

    @Test
    fun onFirstFrameShown_forEachVideoAddress_isCalledWithThePictureAlreadyCropped() {
        var videoUrl by mutableStateOf(copyAssetToFile(PORTRAIT_VIDEO))
        val activity = launchActivity()
        instrumentation.runOnMainSync {
            activity.setContent {
                InlineVideoPlayer(
                    videoUrl = videoUrl,
                    videoContentDescription = "Video",
                    modifier = Modifier.size(180.dp),
                    onFirstFrameShown = { shownPictures.trySend(readPicture(activity.window.decorView)) },
                )
            }
        }

        assertEquals(Picture(alpha = 1f, verticalScale = PORTRAIT_VERTICAL_SCALE), awaitShownPicture())

        videoUrl = copyAssetToFile(SQUARE_VIDEO)
        assertEquals(Picture(alpha = 1f, verticalScale = 1f), awaitShownPicture())
    }

    private fun launchActivity() = (
        instrumentation.startActivitySync(
            Intent(instrumentation.targetContext, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as ComponentActivity
    ).also { launchedActivity = it }

    private fun awaitShownPicture() = runBlocking { withTimeout(FIRST_FRAME_TIMEOUT_MILLIS) { shownPictures.receive() } }

    private fun copyAssetToFile(name: String): String {
        val file = File(instrumentation.targetContext.cacheDir, name)
        instrumentation.context.assets.open(name).use { asset -> file.outputStream().use { asset.copyTo(it) } }
        return file.path
    }

    private fun readPicture(root: View): Picture {
        val textureView = root.descendants().filterIsInstance<TextureView>().single()
        val matrixValues = FloatArray(MATRIX_VALUE_COUNT)
        textureView.getTransform(null).getValues(matrixValues)
        return Picture(alpha = textureView.alpha, verticalScale = matrixValues[Matrix.MSCALE_Y])
    }

    private fun View.descendants(): Sequence<View> = sequence {
        yield(this@descendants)
        val group = this@descendants as? ViewGroup ?: return@sequence
        for (index in 0 until group.childCount) yieldAll(group.getChildAt(index).descendants())
    }

    private companion object {
        const val PORTRAIT_VIDEO = "portrait_video.mp4"
        const val SQUARE_VIDEO = "square_video.mp4"
        const val PORTRAIT_VERTICAL_SCALE = 320f / 180f
        const val FIRST_FRAME_TIMEOUT_MILLIS = 10_000L
        const val MATRIX_VALUE_COUNT = 9
    }
}
