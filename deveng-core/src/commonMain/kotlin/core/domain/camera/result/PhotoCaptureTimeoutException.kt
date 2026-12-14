package core.domain.camera.result

import kotlin.time.Duration

/** The camera returned neither a photo nor an error within [timeout]. */
class PhotoCaptureTimeoutException(val timeout: Duration) :
    Exception("The camera did not answer the photo capture within $timeout")
