package core.domain.camera.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals

class CameraModeLabelStyleTest {

    @Test
    fun cameraModeLabelColor_whenSelected_isOpaqueWhite() {
        assertEquals(Color.White, cameraModeLabelColor(isSelected = true))
    }

    @Test
    fun cameraModeLabelColor_whenNotSelected_isWhiteAt70Percent() {
        assertEquals(Color.White.copy(alpha = 0.7f), cameraModeLabelColor(isSelected = false))
    }

    @Test
    fun cameraOverlayTextShadow_onAnyDensity_isBlackBlurOfTwoDp() {
        listOf(1f, 2f, 3f).forEach { density ->
            val shadow = cameraOverlayTextShadow(density = Density(density = density))

            assertEquals(Color.Black, shadow.color)
            assertEquals(Offset.Zero, shadow.offset)
            assertEquals(2f * density, shadow.blurRadius)
        }
    }
}
