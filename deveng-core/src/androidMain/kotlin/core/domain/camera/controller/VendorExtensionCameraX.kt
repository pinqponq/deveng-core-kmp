package core.domain.camera.controller

import androidx.camera.core.CameraSelector
import androidx.camera.extensions.ExtensionMode
import core.domain.camera.enums.CameraVendorExtension

internal class VendorExtensionSelector(
    val extension: CameraVendorExtension,
    val selector: CameraSelector,
)

internal fun CameraVendorExtension.toExtensionMode(): Int = when (this) {
    CameraVendorExtension.HDR -> ExtensionMode.HDR
    CameraVendorExtension.NIGHT -> ExtensionMode.NIGHT
    CameraVendorExtension.AUTO -> ExtensionMode.AUTO
}
