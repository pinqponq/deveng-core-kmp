package core.presentation.effect

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.skiaImageFilter
import androidx.compose.ui.graphics.toPixelMap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import kotlin.test.Test
import kotlin.test.assertTrue

class RuntimeShaderProgramWasmJsTest {

    @Test
    fun toFillEffect_withTheSwirl_replacesTheLayerWithTheSwirlColors() {
        val palette = SwirlPalette(base = Color.Red, accent = Color.Yellow, shade = Color.Magenta)
        val program = RuntimeShaderProgram(SWIRL_SHADER)
        program.apply(
            uniforms = swirlUniforms(
                palette = palette,
                width = SIDE.toFloat(),
                height = SIDE.toFloat(),
                time = 0f,
                spinTime = 0f,
                spinAmount = 0f,
                contrast = 1f
            )
        )

        val bitmap = Bitmap().apply { allocN32Pixels(SIDE, SIDE) }
        val canvas = Canvas(bitmap)
        val area = Rect.makeWH(SIDE.toFloat(), SIDE.toFloat())

        canvas.saveLayer(area, Paint().apply { imageFilter = program.toFillEffect().skiaImageFilter })
        canvas.drawRect(area, Paint())
        canvas.restore()

        val pixels = bitmap.asComposeImageBitmap().toPixelMap()
        val colors = (0 until SIDE step 4).flatMap { y -> (0 until SIDE step 4).map { x -> pixels[x, y] } }
        assertTrue(colors.all { color -> color.alpha == 1f && color.red > 0.2f })
        assertTrue(colors.toSet().size > 10)
    }

    private companion object {
        const val SIDE = 100
    }
}
