package core.domain.camera.controller

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.FrameGrabber
import org.bytedeco.javacv.VideoInputFrameGrabber
import java.awt.image.BufferedImage

private const val MAC_CAMERA_FORMAT = "avfoundation"

class CameraGrabber internal constructor(
    private val frameChannel: Channel<BufferedImage>,
    private val errorHandler: (Throwable) -> Unit,
    private val targetResolution: Pair<Int, Int>?,
    /**
     * Optional fan-out sink for grabbed frames. When provided, every successfully converted
     * frame is also offered to this flow via `tryEmit` in addition to being sent to
     * [frameChannel]. Used by plugins (e.g. [core.domain.camera.scanner.QrScannerPlugin])
     * that need the live frame stream without stealing frames from the preview.
     */
    private val frameFlow: MutableSharedFlow<BufferedImage>?,
    private val macCameraFinder: MacCameraFinder,
    private val createMacGrabber: () -> FrameGrabber,
) {
    private val sessionLock = Any()

    @Volatile
    private var isStopped = false
    private val converter = FrameConverter()
    private var grabber: FrameGrabber? = null
    private var job: Job? = null

    private var isHorizontallyFlipped = false

    constructor(
        frameChannel: Channel<BufferedImage>,
        errorHandler: (Throwable) -> Unit,
        targetResolution: Pair<Int, Int>? = null,
        frameFlow: MutableSharedFlow<BufferedImage>? = null,
        macCameraFinder: MacCameraFinder = MacCameraFinder(),
    ) : this(
        frameChannel = frameChannel,
        errorHandler = errorHandler,
        targetResolution = targetResolution,
        frameFlow = frameFlow,
        macCameraFinder = macCameraFinder,
        // On macOS, AVFoundation takes the device index as a string.
        createMacGrabber = { FFmpegFrameGrabber("0") },
    )

    fun setHorizontalFlip(flip: Boolean) {
        this.isHorizontallyFlipped = flip
        converter.setHorizontalFlip(flip)
    }

    // A frame points into the camera's own memory, so the camera must not be released before the conversion ends.
    // The converter writes every frame into the same image, so the caller gets a copy that later frames do not change.
    fun grabCurrentFrame(): BufferedImage? = synchronized(sessionLock) {
        val frame = grabber?.grab()
        if (frame?.image != null) converter.convert(frame)?.copy() else null
    }

    fun start(coroutineScope: CoroutineScope, customGrabber: FrameGrabber? = null) {
        if (job?.isActive == true) return

        val openedGrabber = openGrabber(customGrabber = customGrabber) ?: return

        // Opening a camera takes a moment, and the screen can close in the meantime.
        synchronized(sessionLock) {
            if (isStopped) {
                releaseGrabber(openedGrabber = openedGrabber)
                return
            }

            grabber = openedGrabber
            job = coroutineScope.launchFrameLoop()
        }
    }

    private fun openGrabber(customGrabber: FrameGrabber?): FrameGrabber? = try {
        when {
            customGrabber != null -> customGrabber.apply {
                if (this is FFmpegFrameGrabber && getOperatingSystem() == OperatingSystem.MAC) format = MAC_CAMERA_FORMAT
                start()
            }

            getOperatingSystem() == OperatingSystem.MAC -> openMacGrabber()
            else -> createGrabber().apply { start() }
        }
    } catch (e: Exception) {
        errorHandler(e)
        null
    }

    private fun openMacGrabber(): FrameGrabber {
        // AVFoundation lists the screens after the cameras, so without a camera the first device is the screen.
        if (!macCameraFinder.hasCamera()) throw FrameGrabber.Exception("No camera is connected to this Mac")

        var lastFailure: FrameGrabber.Exception? = null
        macCameraModes(targetResolution = targetResolution).forEach { mode ->
            if (isStopped) throw FrameGrabber.Exception("The camera was closed while it was opening")

            val macGrabber = createMacGrabber().apply {
                format = MAC_CAMERA_FORMAT
                applyMode(mode = mode)
            }

            try {
                macGrabber.start()
                return macGrabber
            } catch (e: FrameGrabber.Exception) {
                macGrabber.release()
                lastFailure = e
            }
        }

        throw FrameGrabber.Exception("The camera opens in none of the known resolutions and frame rates", lastFailure)
    }

    private fun FrameGrabber.applyMode(mode: CameraMode) {
        imageWidth = mode.width
        imageHeight = mode.height
        frameRate = mode.frameRate
    }

    private fun CoroutineScope.launchFrameLoop(): Job {
        converter.setHorizontalFlip(isHorizontallyFlipped)

        return launch(Dispatchers.IO) {
            try {
                while (isActive) {
                    grabCurrentFrame()?.let { image ->
                        frameChannel.trySend(image)
                        frameFlow?.tryEmit(image)
                    }

                    delay(1)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorHandler(e)
            }
        }
    }

    fun stop() {
        synchronized(sessionLock) {
            isStopped = true
            job?.cancel()
            grabber?.let(::releaseGrabber)
            grabber = null
        }
    }

    private fun releaseGrabber(openedGrabber: FrameGrabber) {
        try {
            openedGrabber.stop()
            openedGrabber.release()
            converter.release()
        } catch (e: Exception) {
            errorHandler(e)
        }
    }

    private fun createGrabber(): FrameGrabber {
        val videoGrabber = if (getOperatingSystem() == OperatingSystem.WINDOWS) {
            VideoInputFrameGrabber(0)
        } else {
            // Prefer /dev/video0 but fall back to the first available readable device (#52, #53)
            val videoDevice = findBestVideoDevice()
            println("CameraK: Using video device: $videoDevice")
            FFmpegFrameGrabber(videoDevice)
        }

        return videoGrabber.apply {
            // Prefer 60 fps capture when the driver allows.
            frameRate = 60.0
            val (width, height) = targetResolution ?: (1280 to 720)
            imageWidth = width
            imageHeight = height
        }
    }

    private fun findBestVideoDevice(): String {
        val defaultDevice = "/dev/video0"
        val defaultFile = java.io.File(defaultDevice)

        if (defaultFile.exists() && defaultFile.canRead()) return defaultDevice

        val devDir = java.io.File("/dev")
        val candidates =
            devDir
                .listFiles { file ->
                    file.name.startsWith("video") && file.canRead()
                }?.sortedBy { it.name } ?: emptyList()

        return candidates.firstOrNull()?.absolutePath ?: defaultDevice
    }

    private fun getOperatingSystem(): OperatingSystem {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("mac") -> OperatingSystem.MAC
            os.contains("windows") -> OperatingSystem.WINDOWS
            else -> OperatingSystem.LINUX
        }
    }
}

private fun BufferedImage.copy(): BufferedImage =
    BufferedImage(colorModel, copyData(null), colorModel.isAlphaPremultiplied, null)

enum class OperatingSystem {
    WINDOWS,
    MAC,
    LINUX,
}
