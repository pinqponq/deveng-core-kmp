package core.videotrim.fake

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import core.videotrim.VideoTrimmer
import core.videotrim.internal.VideoThumbnailLoader
import core.videotrim.internal.VideoTrimPlatform
import core.videotrim.internal.VideoTrimPlayer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation

internal class FakeVideoTrimPlatform(
    override val trimmer: FakeVideoTrimmer = FakeVideoTrimmer(),
) : VideoTrimPlatform {
    val player = FakeVideoTrimPlayer()
    val thumbnailLoader = FakeVideoThumbnailLoader()

    override fun createPlayer(sourcePath: String, metadata: VideoMetadata): VideoTrimPlayer = player

    override fun createThumbnailLoader(sourcePath: String, heightPixels: Int): VideoThumbnailLoader = thumbnailLoader
}

internal class FakeVideoTrimmer(
    var metadata: VideoMetadata? = testVideoMetadata(),
    override val isSupported: Boolean = true,
) : VideoTrimmer {
    val requests = mutableListOf<VideoTrimRequest>()
    var result: VideoTrimResult? = null
    var reportedProgress = 0f
    var reportedAttempt = 1
    var isCancelled = false
        private set

    var isMetadataLoading = false

    override suspend fun readMetadata(sourcePath: String): VideoMetadata {
        if (isMetadataLoading) awaitCancellation()

        return metadata ?: error("Not a video")
    }

    override suspend fun trim(request: VideoTrimRequest, onProgress: (progress: Float, attempt: Int) -> Unit): VideoTrimResult {
        requests += request
        onProgress(reportedProgress, reportedAttempt)

        return result ?: try {
            awaitCancellation()
        } finally {
            isCancelled = true
        }
    }
}

internal class FakeVideoTrimPlayer : VideoTrimPlayer {
    val seekTimesMillis = mutableListOf<Long>()
    var isPlaying = false
        private set
    var isReleased = false
        private set

    var seekGate: CompletableDeferred<Unit>? = null

    override var positionMillis = 0L
    override var isAtVideoEnd = false
    override val isPaused: Boolean get() = !isPlaying

    override fun play() {
        isPlaying = true
    }

    override fun pause() {
        isPlaying = false
    }

    override suspend fun seekTo(positionMillis: Long) {
        seekTimesMillis += positionMillis
        seekGate?.await()
        isAtVideoEnd = false
        this.positionMillis = positionMillis
    }

    override fun release() {
        isReleased = true
    }

    @Composable
    override fun Picture(backgroundColor: Color, modifier: Modifier) {
        Box(modifier = modifier.background(Brush.linearGradient(listOf(Color(0xFF26547C), Color(0xFFEF8354)))))
    }
}

internal class FakeVideoThumbnailLoader(
    private val createThumbnail: (number: Int) -> ImageBitmap = ::createTestThumbnail,
) : VideoThumbnailLoader {
    val loadedTimesMillis = mutableListOf<Long>()
    val unreadableTimesMillis = mutableSetOf<Long>()
    var isReleased = false
        private set

    override suspend fun load(timeMillis: Long): ImageBitmap? {
        loadedTimesMillis += timeMillis

        return if (timeMillis in unreadableTimesMillis) null else createThumbnail(loadedTimesMillis.size)
    }

    override fun release() {
        isReleased = true
    }
}

private const val THUMBNAIL_WIDTH = 32
private const val THUMBNAIL_HEIGHT = 18
private val THUMBNAIL_COLORS = listOf(Color(0xFF26547C), Color(0xFFEF8354), Color(0xFF4F9D69))

private fun createTestThumbnail(number: Int): ImageBitmap = ImageBitmap(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT).also { image ->
    Canvas(image).drawRect(
        left = 0f,
        top = 0f,
        right = THUMBNAIL_WIDTH.toFloat(),
        bottom = THUMBNAIL_HEIGHT.toFloat(),
        paint = Paint().apply { color = THUMBNAIL_COLORS[number % THUMBNAIL_COLORS.size] },
    )
}

internal fun testVideoMetadata(
    durationMillis: Long = 100_000,
    widthPixels: Int = 1920,
    heightPixels: Int = 1080,
    frameRate: Float = 30f,
    videoBitrate: Long? = 8_000_000,
    hasAudio: Boolean = true,
) = VideoMetadata(
    durationMillis = durationMillis,
    widthPixels = widthPixels,
    heightPixels = heightPixels,
    frameRate = frameRate,
    videoBitrate = videoBitrate,
    hasAudio = hasAudio,
    captureTime = null,
    location = null,
)
