package core.domain.camera.enums

/**
 * How the camera takes a still photo. Android maps the first three values to the CameraX capture mode of the
 * same name; the other platforms have no such modes.
 *
 * [VIEWFINDER_FRAME] saves the picture the viewfinder shows and sends no capture request to the camera. It is the last
 * resort for phones whose camera shows a live viewfinder but never answers a capture request. The photo has the
 * size of the viewfinder on the screen and the flash does not fire. The library never
 * picks this mode itself; set it with `setStillCaptureModeOverride`. Only `takePictureToFile` follows it, the
 * deprecated `takePicture` still sends a capture request.
 */
enum class StillCaptureMode {
    ZERO_SHUTTER_LAG,
    MINIMIZE_LATENCY,
    MAXIMIZE_QUALITY,
    VIEWFINDER_FRAME,
}
