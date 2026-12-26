package core.presentation.effect

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

internal actual class RuntimeShaderProgram actual constructor(source: String) {
    private val builder = RuntimeShaderBuilder(RuntimeEffect.makeForShader(source))

    actual fun setFloats(name: String, vararg values: Float) {
        builder.uniform(name, values)
    }

    /** Draws the program's picture in place of the layer it is applied to. */
    fun toFillEffect(): RenderEffect =
        ImageFilter.makeRuntimeShader(builder, emptyArray(), emptyArray()).asComposeRenderEffect()

    actual fun toRenderEffect(contentName: String): RenderEffect =
        ImageFilter.makeRuntimeShader(builder, contentName, null).asComposeRenderEffect()
}

// Do not use ShaderBrush with a Skia shader here: its parameter type and makeShader changed between Compose versions, so
// the call fails at run time in an app with a newer Compose. The render effect works with both.
internal actual fun Modifier.runtimeShaderFill(
    program: RuntimeShaderProgram,
    alpha: Float,
    uniforms: (Size) -> List<ShaderUniform>
): Modifier = graphicsLayer {
    program.apply(uniforms = uniforms(size))
    renderEffect = program.toFillEffect()
    this.alpha = alpha
    clip = true
}.drawBehind { drawRect(color = Color.Black) }

internal actual fun isRuntimeShaderSupported(): Boolean = true
