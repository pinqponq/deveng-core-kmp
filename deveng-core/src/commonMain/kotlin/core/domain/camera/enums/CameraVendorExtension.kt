package core.domain.camera.enums

/**
 * Photo processing that a phone maker adds to the camera and CameraX makes available on Android. The camera uses the
 * first one the phone offers, in this order.
 */
enum class CameraVendorExtension {
    HDR,
    NIGHT,
    AUTO,
}
