package core.domain.camera.enums

/**
 * How much the camera session asks of the phone, from most to least. Android moves to the next one when the viewfinder
 * shows no picture. The other platforms always use [FULL].
 */
enum class CameraSessionConfiguration {
    /** Everything the app and the camera library asked for. */
    FULL,

    WITHOUT_VENDOR_EXTENSION,

    /**
     * Only the preview and photo settings that every Android camera has to support: also no zero shutter lag, no
     * preview stabilization and no request to mute the shutter sound. Without video, the preview also has the size the
     * camera prefers. The requested photo size stays the same.
     */
    BASIC,
}
