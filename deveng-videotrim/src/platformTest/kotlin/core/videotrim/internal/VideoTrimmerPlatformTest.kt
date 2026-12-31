package core.videotrim.internal

import androidx.compose.ui.graphics.toPixelMap
import core.videotrim.VideoLocation
import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import core.videotrim.VideoTrimSizeLimitException
import core.videotrim.VideoTrimmer
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

internal const val TEST_THUMBNAIL_HEIGHT_PIXELS = 60
private const val DURATION_TOLERANCE_MILLIS = 100L

abstract class VideoTrimmerPlatformTest {
    private val outputPaths = mutableListOf<String>()
    private lateinit var sourcePath: String
    private lateinit var trimmer: VideoTrimmer

    internal abstract fun createFileReader(): VideoFileReader

    internal abstract fun createPartEncoder(): VideoPartEncoder

    internal abstract fun createThumbnailLoader(path: String): VideoThumbnailLoader

    abstract fun writeFile(name: String, bytes: ByteArray): String

    abstract fun findFilesStartingWith(path: String): List<String>

    /** True for each picture of the file that is green, in the order they are shown. */
    abstract fun readGreenPictures(path: String): List<Boolean>

    @BeforeTest
    fun createTrimmer() {
        sourcePath = writeFile("source.mov", testVideoBytes())
        trimmer = SizeLimitedVideoTrimmer(createFileReader(), RecordingPartEncoder(createPartEncoder(), outputPaths))
    }

    @AfterTest
    fun deleteOutputs() = outputPaths.forEach(createPartEncoder()::delete)

    @Test
    fun readMetadata_readsWhatTheFileSays() = runBlocking {
        val metadata = trimmer.readMetadata(sourcePath)

        assertTrue(metadata.durationMillis - TEST_VIDEO_DURATION_MILLIS in 0..DURATION_TOLERANCE_MILLIS, "$metadata")
        assertEquals(160 to 120, metadata.widthPixels to metadata.heightPixels)
        assertTrue(metadata.hasAudio)
        assertEquals(Instant.parse(TEST_VIDEO_CAPTURE_TIME), metadata.captureTime)
        assertEquals(VideoLocation(latitude = 41.0082, longitude = 28.9784), metadata.location)
    }

    @Test
    fun trim_keepsExactlyTheChosenPicturesAndNothingAboutTheSource() = runBlocking {
        val result = assertIs<VideoTrimResult.Success>(trim(VideoTrimRequest(sourcePath, 1_000, 2_000)))

        assertEquals(listOf(result.filePath), findFilesStartingWith(result.filePath))
        val pictures = readGreenPictures(result.filePath)
        assertTrue(pictures.size in 29..30, "${pictures.size} pictures")
        assertTrue(pictures.all { it }, "A picture from outside the part is in the file: $pictures")
        val newMetadata = trimmer.readMetadata(result.filePath)
        assertTrue(newMetadata.durationMillis in 900..1_100, "$newMetadata")
        assertTrue(newMetadata.hasAudio)
        assertNull(newMetadata.location)
        assertTrue(newMetadata.captureTime != Instant.parse(TEST_VIDEO_CAPTURE_TIME))
        assertEquals(Instant.parse(TEST_VIDEO_CAPTURE_TIME), result.sourceMetadata.captureTime)
    }

    @Test
    fun trim_withATightSizeLimit_staysUnderIt() = runBlocking {
        val request = VideoTrimRequest(sourcePath, 0, 2_000, maxSizeBytes = 50_000)

        val result = assertIs<VideoTrimResult.Success>(trim(request))

        assertTrue(result.sizeBytes <= 50_000, "${result.sizeBytes} bytes")
        assertTrue(readGreenPictures(result.filePath).size in 59..60)
    }

    @Test
    fun trim_withASizeLimitThatCannotBeKept_failsWithoutLeavingAFile() = runBlocking {
        val result = assertIs<VideoTrimResult.Failed>(trim(VideoTrimRequest(sourcePath, 0, 2_000, maxSizeBytes = 1_000)))

        assertIs<VideoTrimSizeLimitException>(result.error)
        assertNoOutputLeft()
    }

    @Test
    fun trim_whenTheEncoderFails_leavesNoFile() = runBlocking {
        val encoder = RecordingPartEncoder(createPartEncoder(), outputPaths)
        val metadata = trimmer.readMetadata(sourcePath)
        val brokenPath = writeFile("broken.mov", testVideoBytes().copyOf(newSize = 200))
        val brokenFileReader = object : VideoFileReader by createFileReader() {
            override suspend fun readMetadata(sourcePath: String) = metadata
        }

        val result = SizeLimitedVideoTrimmer(brokenFileReader, encoder).trim(VideoTrimRequest(brokenPath, 0, 1_000))

        assertNotNull(assertIs<VideoTrimResult.Failed>(result).error.message)
        assertNoOutputLeft()
    }

    @Test
    fun trim_whenTheNewFileCannotBeCreated_fails() = runBlocking {
        val encoder = object : VideoPartEncoder by createPartEncoder() {
            override fun createOutputPath(): String = sourcePath.replaceAfterLast("/", "missing-folder/trimmed.mp4")
        }

        val result = SizeLimitedVideoTrimmer(createFileReader(), encoder).trim(VideoTrimRequest(sourcePath, 0, 1_000))

        assertIs<VideoTrimResult.Failed>(result)
        Unit
    }

    @Test
    fun trim_portraitVideo_keepsItUpright() = runBlocking {
        val portraitPath = writeFile("portrait.mov", portraitTestVideoBytes())
        assertEquals(120 to 160, trimmer.readMetadata(portraitPath).run { widthPixels to heightPixels })

        val result = assertIs<VideoTrimResult.Success>(trim(VideoTrimRequest(portraitPath, 0, 1_000)))

        assertEquals(120 to 160, trimmer.readMetadata(result.filePath).run { widthPixels to heightPixels })
    }

    @Test
    fun trim_whenCancelled_leavesNoFile() = runBlocking {
        val isStarted = CompletableDeferred<Unit>()
        val job = launch(Dispatchers.Default) {
            trimmer.trim(VideoTrimRequest(sourcePath, 0, TEST_VIDEO_DURATION_MILLIS)) { _, _ -> isStarted.complete(Unit) }
        }
        isStarted.await()

        job.cancelAndJoin()

        assertNoOutputLeft()
    }

    @Test
    fun loadThumbnail_readsASmallPictureInTheShapeOfTheVideo() = runBlocking {
        val loader = createThumbnailLoader(sourcePath)

        val thumbnail = assertNotNull(loader.load(0))

        assertEquals(160f / 120, thumbnail.width.toFloat() / thumbnail.height, absoluteTolerance = 0.05f)
        val color = thumbnail.toPixelMap()[thumbnail.width / 2, thumbnail.height / 2]
        assertTrue(color.red > color.green, "The first picture is red, not $color")
        loader.release()
    }

    @Test
    fun loadThumbnail_afterACancelledOne_stillReadsAPicture() = runBlocking {
        val loader = createThumbnailLoader(sourcePath)
        launch(start = CoroutineStart.UNDISPATCHED) { loader.load(0) }.cancelAndJoin()

        assertNotNull(loader.load(1_500))
        loader.release()
    }

    @Test
    fun loadThumbnail_ofABrokenFile_isNull() = runBlocking {
        val loader = createThumbnailLoader(writeFile("broken.mov", testVideoBytes().copyOf(newSize = 200)))

        assertNull(loader.load(0))
        loader.release()
    }

    private suspend fun trim(request: VideoTrimRequest): VideoTrimResult = trimmer.trim(request)

    private fun assertNoOutputLeft() = assertEquals(emptyList(), outputPaths.flatMap(::findFilesStartingWith))
}

private class RecordingPartEncoder(
    private val encoder: VideoPartEncoder,
    private val outputPaths: MutableList<String>,
) : VideoPartEncoder by encoder {
    override fun createOutputPath(): String = encoder.createOutputPath().also(outputPaths::add)
}
