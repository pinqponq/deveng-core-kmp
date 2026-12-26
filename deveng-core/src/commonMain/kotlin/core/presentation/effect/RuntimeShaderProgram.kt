package core.presentation.effect

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect

/** A compiled AGSL (Android) or SkSL (other targets) program. Create it only when [isRuntimeShaderSupported]. */
internal expect class RuntimeShaderProgram(source: String) {
    fun setFloats(name: String, vararg values: Float)

    /** Runs the program over the layer it is applied to; the layer arrives as the shader named [contentName]. */
    fun toRenderEffect(contentName: String): RenderEffect
}

/**
 * Fills the element with the picture [program] draws. [uniforms] gets the size of the element and runs again when a
 * state it reads changes.
 */
internal expect fun Modifier.runtimeShaderFill(
    program: RuntimeShaderProgram,
    alpha: Float = 1f,
    uniforms: (Size) -> List<ShaderUniform>
): Modifier

/** False on Android below 13, where callers draw a simpler look instead. */
internal expect fun isRuntimeShaderSupported(): Boolean

internal class ShaderUniform(val name: String, val values: FloatArray)

internal fun RuntimeShaderProgram.apply(uniforms: List<ShaderUniform>) {
    uniforms.forEach { uniform -> setFloats(uniform.name, *uniform.values) }
}

/** Whether the effects use runtime shaders. Tests and previews can provide false to see the simpler look. */
val LocalRuntimeShaderEnabled = compositionLocalOf { isRuntimeShaderSupported() }
