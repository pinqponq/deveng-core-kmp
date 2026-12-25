package core.presentation.component.videoplayer

import android.content.Context
import android.graphics.Matrix
import android.view.TextureView
import androidx.media3.common.VideoSize

/**
 * Covers its bounds with the picture of a video. Without its crop the picture is stretched to the bounds, so the view
 * is transparent until the crop is set and the first frame of the video is there.
 */
internal class CoverTextureView(
    context: Context,
    private val onFirstFrameShown: () -> Unit,
) : TextureView(context) {
    private var videoSize = VideoSize.UNKNOWN
    private var isCropSet = false
    private var isFirstFrameWaiting = false

    init {
        isOpaque = false
        alpha = 0f
    }

    fun prepareForNewVideo() {
        videoSize = VideoSize.UNKNOWN
        isCropSet = false
        isFirstFrameWaiting = false
        alpha = 0f
    }

    fun showVideoSize(videoSize: VideoSize) {
        this.videoSize = videoSize
        updateCrop()
    }

    fun showFirstFrame() {
        isFirstFrameWaiting = true
        showWaitingFirstFrame()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        updateCrop()
    }

    private fun updateCrop() {
        val scale = coverScale(
            viewWidth = width,
            viewHeight = height,
            videoWidth = videoSize.width * videoSize.pixelWidthHeightRatio,
            videoHeight = videoSize.height,
        ) ?: return
        setTransform(Matrix().apply { setScale(scale.x, scale.y, width / 2f, height / 2f) })
        // TextureView uses a new transform only when it draws again, and setTransform does not ask for that.
        invalidate()
        isCropSet = true
        showWaitingFirstFrame()
    }

    private fun showWaitingFirstFrame() {
        if (!isCropSet || !isFirstFrameWaiting) return
        isFirstFrameWaiting = false
        alpha = 1f
        onFirstFrameShown()
    }
}
