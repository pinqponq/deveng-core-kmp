package core.domain.camera.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class ShutterButtonTest {

    @Test
    fun render_withAHalfFill_fillsTheRightHalfOnly() = runComposeUiTest {
        setShutter(fill = ShutterFill(color = Color.Yellow, progress = { 0.5f }))

        assertEquals(Color.White to Color.Yellow, leftAndRightColor())
    }

    @Test
    fun render_withAFullFill_fillsBothHalves() = runComposeUiTest {
        setShutter(fill = ShutterFill(color = Color.Yellow, progress = { 1f }))

        assertEquals(Color.Yellow to Color.Yellow, leftAndRightColor())
    }

    @Test
    fun render_disabledWithAFill_isNotDimmed() = runComposeUiTest {
        setShutter(enabled = false, fill = ShutterFill(color = Color.Yellow, progress = { 1f }))

        assertEquals(Color.Yellow to Color.Yellow, leftAndRightColor())
    }

    @Test
    fun render_disabledWithoutAFill_isDimmed() = runComposeUiTest {
        setShutter(enabled = false)

        assertNotEquals(Color.White, leftAndRightColor().first)
    }

    @Test
    fun render_recordingWithAFill_drawsNoFill() = runComposeUiTest {
        setShutter(isRecording = true, fill = ShutterFill(color = Color.Yellow, progress = { 1f }))

        assertEquals(Color.White, colorAt(xFraction = 0.5f))
    }

    @Test
    fun click_disabledWithAFill_takesNoPhoto() = runComposeUiTest {
        var photoCount = 0
        setShutter(enabled = false, fill = ShutterFill(color = Color.Yellow, progress = { 0.5f }), onPhotoCapture = { photoCount++ })

        onNodeWithTag(SHUTTER_TAG).performClick()

        assertEquals(0, photoCount)
    }

    private fun ComposeUiTest.setShutter(
        enabled: Boolean = true,
        isRecording: Boolean = false,
        fill: ShutterFill? = null,
        onPhotoCapture: () -> Unit = {},
    ) = setContent {
        Box(modifier = Modifier.size(SHUTTER_SIZE).background(Color.Black).testTag(tag = SHUTTER_TAG)) {
            ShutterButton(
                mode = CameraCaptureMode.Photo,
                isRecording = isRecording,
                recordingDurationMs = 0L,
                stateHolder = null,
                onPhotoCapture = onPhotoCapture,
                onVideoStart = {},
                onVideoStop = {},
                enabled = enabled,
                fill = fill,
            )
        }
    }

    private fun ComposeUiTest.leftAndRightColor(): Pair<Color, Color> = colorAt(xFraction = 0.3f) to colorAt(xFraction = 0.7f)

    private fun ComposeUiTest.colorAt(xFraction: Float): Color {
        val pixels = onNodeWithTag(SHUTTER_TAG).captureToImage().toPixelMap()
        return pixels[(pixels.width * xFraction).toInt(), pixels.height / 2]
    }

    private companion object {
        const val SHUTTER_TAG = "shutter"
        val SHUTTER_SIZE = 72.dp
    }
}
