package core.domain.camera.controller

import androidx.camera.extensions.ExtensionMode
import androidx.test.ext.junit.runners.AndroidJUnit4
import core.domain.camera.enums.CameraVendorExtension
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class VendorExtensionCameraXTest {

    @Test
    fun toExtensionMode_returnsTheCameraXModesInTheOrderTheCameraTriesThem() {
        assertEquals(
            listOf(ExtensionMode.HDR, ExtensionMode.NIGHT, ExtensionMode.AUTO),
            CameraVendorExtension.entries.map { extension -> extension.toExtensionMode() },
        )
    }
}
