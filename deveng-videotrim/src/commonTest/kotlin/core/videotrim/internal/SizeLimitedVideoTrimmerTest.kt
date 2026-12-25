package core.videotrim.internal

import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import core.videotrim.VideoTrimSizeLimitException
import core.videotrim.fake.testVideoMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class SizeLimitedVideoTrimmerTest {
    private val files = FakeVideoFiles()
    private val trimmer = SizeLimitedVideoTrimmer(fileReader = files, partEncoder = files)

    @Test
    fun trim_whenTheFirstFileIsSmallEnough_returnsIt() = runTest {
        files.encodedSizesBytes += MAX_SIZE_BYTES
        val reportedProgress = mutableListOf<Pair<Float, Int>>()

        val result = trimmer.trim(request) { progress, attempt -> reportedProgress += progress to attempt }

        assertEquals(VideoTrimResult.Success("output1.mp4", MAX_SIZE_BYTES, 2_000, 12_000, files.metadata), result)
        assertEquals(listOf(0.5f to 1), reportedProgress)
        assertEquals(setOf("output1.mp4"), files.existingPaths)
        assertEquals(4_600_000, files.plans.single().estimatedSizeBytes)
        assertTrue(trimmer.isSupported)
        assertSame(files.metadata, trimmer.readMetadata("video.mp4"))
    }

    @Test
    fun trim_whenTheFileIsTooLarge_encodesAgainWithFewerBitsAndDeletesTheLargeFile() = runTest {
        files.encodedSizesBytes += listOf(MAX_SIZE_BYTES + 1, MAX_SIZE_BYTES - 1)

        val attempts = mutableListOf<Int>()

        val result = trimmer.trim(request) { _, attempt -> attempts += attempt }

        assertEquals(listOf(1, 2), attempts)
        assertEquals("output2.mp4", assertIs<VideoTrimResult.Success>(result).filePath)
        assertEquals(setOf("output2.mp4"), files.existingPaths)
        assertEquals(listOf(3_552_000, 3_185_057), files.plans.map { it.videoBitrate })
    }

    @Test
    fun trim_whenTheEncoderWritesTwiceTheSize_asksForLessThanHalf() = runTest {
        files.encodedSizesBytes += listOf(2 * MAX_SIZE_BYTES, MAX_SIZE_BYTES)

        assertIs<VideoTrimResult.Success>(trimmer.trim(request))

        assertEquals(listOf(3_552_000, 1_566_634), files.plans.map { it.videoBitrate })
    }

    @Test
    fun trim_whenEveryFileIsTooLarge_failsWithoutLeavingFiles() = runTest {
        files.encodedSizesBytes += List(3) { MAX_SIZE_BYTES + 1 }

        val result = trimmer.trim(request)

        assertIs<VideoTrimSizeLimitException>(assertIs<VideoTrimResult.Failed>(result).error)
        assertEquals(3, files.plans.size)
        assertEquals(emptySet(), files.existingPaths)
    }

    @Test
    fun trim_whenThePartCannotFit_failsWithoutEncoding() = runTest {
        val result = trimmer.trim(request.copy(maxSizeBytes = 1_000))

        val error = assertIs<VideoTrimResult.Failed>(result).error
        assertIs<VideoTrimSizeLimitException>(error)
        assertEquals("The selected part does not fit into 1000 bytes", error.message)
        assertEquals(emptyList(), files.plans)
    }

    @Test
    fun trim_withoutSizeLimit_acceptsAnySize() = runTest {
        files.encodedSizesBytes += Long.MAX_VALUE

        assertIs<VideoTrimResult.Success>(trimmer.trim(request.copy(maxSizeBytes = null)))
    }

    @Test
    fun trim_whenEncodingFails_returnsTheErrorAndDeletesTheUnfinishedFile() = runTest {
        val encodingError = IllegalStateException("No encoder")
        files.encodingError = encodingError

        val result = trimmer.trim(request)

        assertSame(encodingError, assertIs<VideoTrimResult.Failed>(result).error)
        assertEquals(emptySet(), files.existingPaths)
    }

    @Test
    fun trim_whenCancelled_deletesTheUnfinishedFile() = runTest {
        val trimJob = launch { trimmer.trim(request) }
        runCurrent()
        assertEquals(setOf("output1.mp4"), files.existingPaths)

        trimJob.cancel()
        runCurrent()

        assertTrue(trimJob.isCancelled)
        assertEquals(emptySet(), files.existingPaths)
    }

    private companion object {
        const val MAX_SIZE_BYTES = 5_000_000L
        val request = VideoTrimRequest("video.mp4", startMillis = 2_000, endMillis = 12_000, maxSizeBytes = MAX_SIZE_BYTES)
    }
}

/** Encoding runs until it is cancelled when [encodedSizesBytes] is empty. */
private class FakeVideoFiles : VideoFileReader, VideoPartEncoder {
    val metadata: VideoMetadata = testVideoMetadata()
    val encodedSizesBytes = mutableListOf<Long>()
    val plans = mutableListOf<VideoEncodingPlan>()
    var encodingError: Exception? = null
    private val sizesByPath = mutableMapOf<String, Long>()
    private var createdPathCount = 0

    val existingPaths: Set<String> get() = sizesByPath.keys

    override suspend fun readMetadata(sourcePath: String): VideoMetadata = metadata

    override suspend fun readSizeBytes(filePath: String): Long = sizesByPath.getValue(filePath)

    override fun createOutputPath(): String = "output${++createdPathCount}.mp4"

    override suspend fun encode(
        request: VideoTrimRequest,
        plan: VideoEncodingPlan,
        outputPath: String,
        onProgress: (Float) -> Unit,
    ) {
        plans += plan
        sizesByPath[outputPath] = 0
        encodingError?.let { throw it }
        onProgress(0.5f)
        sizesByPath[outputPath] = encodedSizesBytes.removeFirstOrNull() ?: awaitCancellation()
    }

    override fun delete(filePath: String) {
        sizesByPath -= filePath
    }
}
