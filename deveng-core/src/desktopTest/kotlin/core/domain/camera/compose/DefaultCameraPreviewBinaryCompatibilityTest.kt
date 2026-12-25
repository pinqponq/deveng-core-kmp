package core.domain.camera.compose

import androidx.compose.ui.Modifier
import kotlin.test.Test
import kotlin.test.assertTrue

class DefaultCameraPreviewBinaryCompatibilityTest {

    @Test
    fun loadDefaultCameraPreviewClass_withPlaceholderOverload_keepsTheOldSignature() {
        val parameterCountsBeforeModifier = Class.forName(DEFAULT_CAMERA_PREVIEW_FILE_CLASS).declaredMethods
            .filter { method -> method.name.startsWith(DEFAULT_CAMERA_PREVIEW_NAME) }
            .map { method -> method.parameterTypes.indexOf(Modifier::class.java) }

        val hasOldNextToNew = parameterCountsBeforeModifier.any { count -> count + 1 in parameterCountsBeforeModifier }

        assertTrue(hasOldNextToNew, "Parameters before the modifier: $parameterCountsBeforeModifier")
    }

    private companion object {
        const val DEFAULT_CAMERA_PREVIEW_FILE_CLASS = "core.domain.camera.compose.DefaultCameraPreviewKt"
        const val DEFAULT_CAMERA_PREVIEW_NAME = "DefaultCameraPreview-"
    }
}
