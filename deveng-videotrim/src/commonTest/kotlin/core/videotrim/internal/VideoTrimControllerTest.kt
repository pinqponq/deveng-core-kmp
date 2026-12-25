package core.videotrim.internal

import core.videotrim.VideoTrimLimits
import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import core.videotrim.fake.FakeVideoTrimPlatform
import core.videotrim.fake.FakeVideoTrimmer
import core.videotrim.fake.testVideoMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class VideoTrimControllerTest {
    private val platform = FakeVideoTrimPlatform()
    private val player = platform.player
    private val results = mutableListOf<VideoTrimResult.Success>()

    @Test
    fun load_withoutLimits_selectsTheWholeVideo() = runTest {
        val controller = createController()
        assertEquals(VideoTrimPhase.LOADING, controller.uiState.phase)

        controller.load()
        runCurrent()

        val wholeVideo = VideoTimeRange(0, VIDEO_DURATION)
        assertEquals(VideoTrimPhase.EDITING, controller.uiState.phase)
        assertEquals(VIDEO_DURATION, controller.uiState.videoDurationMillis)
        assertEquals(wholeVideo, controller.uiState.selection)
        assertEquals(wholeVideo, controller.uiState.window)
        assertEquals(101_600_000, controller.uiState.estimatedSizeBytes)
        assertTrue(controller.uiState.isConfirmEnabled)
        assertEquals(listOf(0L), player.seekTimesMillis)
    }

    @Test
    fun load_withDurationLimit_selectsTheLongestAllowedPart() = runTest {
        val controller = createLoadedController(VideoTrimLimits(maxDurationMillis = 30_000))

        assertEquals(VideoTimeRange(0, 30_000), controller.uiState.selection)
        assertTrue(controller.uiState.isConfirmEnabled)
    }

    @Test
    fun load_withSizeLimit_selectsAPartThatFits() = runTest {
        val controller = createLoadedController(VideoTrimLimits(maxSizeBytes = 2_000_000, maxDurationMillis = 60_000))

        val selection = controller.uiState.selection
        assertTrue(selection.durationMillis in 30_000..40_000, "Selected $selection")
        assertTrue(controller.uiState.estimatedSizeBytes <= 2_000_000)
        assertTrue(controller.uiState.isConfirmEnabled)
    }

    @Test
    fun load_whenTheFileIsNoVideo_showsTheErrorAndLoadsAgain() = runTest {
        platform.trimmer.metadata = null
        val controller = createLoadedController()
        assertEquals(VideoTrimPhase.LOAD_FAILED, controller.uiState.phase)

        platform.trimmer.metadata = testVideoMetadata()
        controller.load()
        assertEquals(VideoTrimPhase.LOADING, controller.uiState.phase)
        runCurrent()

        assertEquals(VideoTrimPhase.EDITING, controller.uiState.phase)
    }

    @Test
    fun load_onPlatformWithoutTrimming_showsUnsupported() = runTest {
        val controller = createLoadedController(platform = FakeVideoTrimPlatform(FakeVideoTrimmer(isSupported = false)))

        assertEquals(VideoTrimPhase.UNSUPPORTED, controller.uiState.phase)
        assertNull(controller.player)
    }

    @Test
    fun moveHandle_showsThePictureUnderIt() = runTest {
        val controller = createLoadedController()

        controller.moveHandle(VideoTrimHandle.START, 20_000)
        runCurrent()
        assertEquals(20_000, controller.positionMillis)
        controller.moveHandle(VideoTrimHandle.END, 60_000)
        runCurrent()

        assertEquals(VideoTimeRange(20_000, 60_000), controller.uiState.selection)
        assertEquals(60_000, controller.positionMillis)
        assertEquals(listOf<Long>(0, 20_000, 60_000), player.seekTimesMillis)
    }

    @Test
    fun moveHandle_whileThePlayerIsBusy_skipsTheTimesInBetween() = runTest {
        val controller = createLoadedController()
        val seekGate = CompletableDeferred<Unit>()
        player.seekGate = seekGate

        listOf(10_000L, 20_000L, 30_000L).forEach {
            controller.moveHandle(VideoTrimHandle.START, it)
            runCurrent()
        }
        seekGate.complete(Unit)
        runCurrent()

        assertEquals(listOf<Long>(0, 10_000, 30_000), player.seekTimesMillis)
    }

    @Test
    fun moveHandle_overTheDurationLimit_blocksConfirming() = runTest {
        val controller = createLoadedController(VideoTrimLimits(maxDurationMillis = 30_000))

        controller.moveHandle(VideoTrimHandle.END, 30_001)
        assertTrue(controller.uiState.isDurationLimitErrorVisible)
        assertFalse(controller.uiState.isSizeLimitErrorVisible)
        assertFalse(controller.uiState.isConfirmEnabled)
        controller.trim()
        runCurrent()
        assertEquals(emptyList(), platform.trimmer.requests)

        controller.moveHandle(VideoTrimHandle.END, 30_000)
        assertTrue(controller.uiState.isConfirmEnabled)
    }

    @Test
    fun moveHandle_overTheSizeLimit_blocksConfirming() = runTest {
        val controller = createLoadedController(VideoTrimLimits(maxSizeBytes = 2_000_000))

        controller.moveHandle(VideoTrimHandle.END, 90_000)

        assertTrue(controller.uiState.isSizeLimitErrorVisible)
        assertFalse(controller.uiState.isDurationLimitErrorVisible)
        assertFalse(controller.uiState.isConfirmEnabled)
    }

    @Test
    fun moveHandle_outOfTheZoomedTimeline_movesTheTimelineAlong() = runTest {
        val controller = createLoadedController()
        controller.zoomTimeline(zoom = 4f, focusFraction = 0f)
        assertEquals(VideoTimeRange(0, 25_000), controller.uiState.window)

        controller.moveHandle(VideoTrimHandle.START, 35_000)

        assertEquals(VideoTimeRange(10_000, 35_000), controller.uiState.window)
    }

    @Test
    fun moveTimeline_movesByAShareOfTheVisiblePart() = runTest {
        val controller = createLoadedController()
        controller.zoomTimeline(zoom = 2f, focusFraction = 0f)

        controller.moveTimeline(fraction = 0.5f)

        assertEquals(VideoTimeRange(25_000, 75_000), controller.uiState.window)
    }

    @Test
    fun play_followsThePlayerAndStartsAgainAtTheSelectionEnd() = runTest {
        val controller = createLoadedController()
        selectPart(controller, 20_000, 60_000)

        controller.togglePlayback()
        runCurrent()
        assertTrue(controller.uiState.isPlaying)
        assertTrue(player.isPlaying)
        assertEquals(20_000, player.seekTimesMillis.last())

        player.positionMillis = 59_999
        advanceTimeBy(ONE_POSITION_UPDATE)
        assertEquals(59_999, controller.positionMillis)

        player.positionMillis = 60_000
        advanceTimeBy(ONE_POSITION_UPDATE)
        assertEquals(20_000, controller.positionMillis)
        assertEquals(20_000, player.positionMillis)
        assertTrue(player.isPlaying)
        controller.pause()
    }

    @Test
    fun play_whenTheVideoEndsBeforeTheSelection_startsAgain() = runTest {
        val controller = createLoadedController()
        controller.togglePlayback()
        runCurrent()

        player.positionMillis = VIDEO_DURATION - 40
        player.isAtVideoEnd = true
        player.pause()
        advanceTimeBy(ONE_POSITION_UPDATE)

        assertEquals(0, player.positionMillis)
        assertFalse(player.isAtVideoEnd)
        assertTrue(player.isPlaying)
        controller.pause()
    }

    @Test
    fun pause_keepsThePositionForTheNextPlay() = runTest {
        val controller = createLoadedController()
        controller.togglePlayback()
        runCurrent()
        player.positionMillis = 5_000
        advanceTimeBy(ONE_POSITION_UPDATE)

        controller.togglePlayback()
        assertFalse(controller.uiState.isPlaying)
        assertFalse(player.isPlaying)
        player.positionMillis = 6_000
        advanceTimeBy(ONE_POSITION_UPDATE)
        assertEquals(5_000, controller.positionMillis)

        controller.togglePlayback()
        runCurrent()
        assertEquals(5_000, player.seekTimesMillis.last())
        controller.pause()
    }

    @Test
    fun tapTimeline_insideTheSelection_playsFromThere() = runTest {
        val controller = createLoadedController()
        selectPart(controller, 20_000, 60_000)

        controller.playFromTimelineTap(70_000)
        assertFalse(controller.uiState.isPlaying)

        controller.playFromTimelineTap(45_000)
        runCurrent()
        assertTrue(player.isPlaying)
        assertEquals(45_000, controller.positionMillis)
        assertEquals(45_000, player.seekTimesMillis.last())
        controller.pause()
    }

    @Test
    fun tapTimeline_whileAnotherPlaybackRuns_leavesOnlyTheNewOne() = runTest {
        val controller = createLoadedController()
        controller.togglePlayback()
        runCurrent()
        controller.playFromTimelineTap(45_000)
        runCurrent()

        controller.pause()
        player.positionMillis = 50_000
        advanceTimeBy(ONE_POSITION_UPDATE)

        assertEquals(45_000, controller.positionMillis)
    }

    @Test
    fun dragHandle_duringPlayback_playsTheNewSelectionAfterwards() = runTest {
        val controller = createLoadedController()
        controller.togglePlayback()
        runCurrent()

        controller.startHandleDrag()
        assertFalse(player.isPlaying)
        controller.moveHandle(VideoTrimHandle.START, 20_000)
        controller.finishHandleDrag()
        runCurrent()

        assertTrue(player.isPlaying)
        assertEquals(20_000, player.seekTimesMillis.last())
        assertEquals(1, player.seekTimesMillis.count { it == 20_000L }, "The picture of the drag must not follow the playback")
        controller.pause()
    }

    @Test
    fun dragHandle_whilePaused_staysPaused() = runTest {
        val controller = createLoadedController()
        controller.togglePlayback()
        runCurrent()
        controller.startHandleDrag()
        controller.finishHandleDrag()
        controller.pause()

        controller.startHandleDrag()
        controller.finishHandleDrag()

        assertFalse(controller.uiState.isPlaying)
    }

    @Test
    fun playback_whenTheSystemPausesIt_showsThePlayButton() = runTest {
        val controller = createLoadedController()
        controller.togglePlayback()
        runCurrent()

        player.positionMillis = 5_000
        player.pause()
        advanceTimeBy(ONE_POSITION_UPDATE)

        assertFalse(controller.uiState.isPlaying)
        assertEquals(5_000, controller.positionMillis)
    }

    @Test
    fun moveTimeline_inVerySmallSteps_addsThemUp() = runTest {
        val controller = createLoadedController()
        controller.zoomTimeline(zoom = 100f, focusFraction = 0f)

        repeat(10) { controller.moveTimeline(0.0005f) }

        assertEquals(VideoTimeRange(5, 1_005), controller.uiState.window)
    }

    @Test
    fun trim_whenItSucceeds_returnsTheFile() = runTest {
        val controller = createLoadedController(VideoTrimLimits(maxSizeBytes = 50_000_000))
        selectPart(controller, 20_000, 60_000)
        controller.togglePlayback()
        runCurrent()
        platform.trimmer.result = successResult

        controller.trim()
        assertEquals(VideoTrimPhase.TRIMMING, controller.uiState.phase)
        assertFalse(player.isPlaying)
        runCurrent()

        assertEquals(listOf(VideoTrimRequest(SOURCE_PATH, 20_000, 60_000, 50_000_000)), platform.trimmer.requests)
        assertEquals(listOf(successResult), results)
        assertEquals(VideoTrimPhase.EDITING, controller.uiState.phase)
    }

    @Test
    fun trim_whenItFails_showsTheErrorUntilTheNextTry() = runTest {
        val controller = createLoadedController()
        platform.trimmer.result = VideoTrimResult.Failed(IllegalStateException("No encoder"))
        controller.trim()
        runCurrent()
        assertEquals(VideoTrimPhase.EDITING, controller.uiState.phase)
        assertTrue(controller.uiState.isTrimFailedErrorVisible)
        assertTrue(controller.uiState.isConfirmEnabled)

        platform.trimmer.result = null
        platform.trimmer.reportedProgress = 0.4f
        controller.trim()
        assertFalse(controller.uiState.isTrimFailedErrorVisible)
        assertEquals(0f, controller.uiState.trimProgress)
        runCurrent()

        assertEquals(0.4f, controller.uiState.trimProgress)
        assertFalse(controller.uiState.isTrimRetry)
        controller.cancelTrim()
    }

    @Test
    fun trim_whenTheResultWasTooLarge_tellsThatItIsARetry() = runTest {
        val controller = createLoadedController()
        platform.trimmer.reportedAttempt = 2
        controller.trim()
        runCurrent()
        assertTrue(controller.uiState.isTrimRetry)

        controller.cancelTrim()
        controller.trim()
        assertFalse(controller.uiState.isTrimRetry)
        controller.cancelTrim()
    }

    @Test
    fun load_showsNoPictureUntilThePlayerHasOne() = runTest {
        val seekGate = CompletableDeferred<Unit>()
        player.seekGate = seekGate
        val controller = createLoadedController()
        assertFalse(controller.uiState.isPictureVisible)

        seekGate.complete(Unit)
        runCurrent()

        assertTrue(controller.uiState.isPictureVisible)
    }

    @Test
    fun trim_whenTheErrorIsVisible_hidesItAfterANewSelection() = runTest {
        val controller = createLoadedController()
        platform.trimmer.result = VideoTrimResult.Failed(IllegalStateException("No encoder"))
        controller.trim()
        runCurrent()

        controller.moveHandle(VideoTrimHandle.START, 1_000)

        assertFalse(controller.uiState.isTrimFailedErrorVisible)
    }

    @Test
    fun trim_whenThePlatformCannot_showsUnsupported() = runTest {
        val controller = createLoadedController()
        platform.trimmer.result = VideoTrimResult.Unsupported

        controller.trim()
        runCurrent()

        assertEquals(VideoTrimPhase.UNSUPPORTED, controller.uiState.phase)
    }

    @Test
    fun cancelTrim_returnsToTheSameSelection() = runTest {
        val controller = createLoadedController()
        selectPart(controller, 20_000, 60_000)
        controller.trim()
        runCurrent()
        controller.moveHandle(VideoTrimHandle.START, 30_000)
        controller.playFromTimelineTap(40_000)
        assertFalse(controller.uiState.isPlaying)

        controller.cancelTrim()
        platform.trimmer.result = successResult
        runCurrent()

        assertTrue(platform.trimmer.isCancelled)
        assertEquals(VideoTrimPhase.EDITING, controller.uiState.phase)
        assertEquals(VideoTimeRange(20_000, 60_000), controller.uiState.selection)
        assertEquals(emptyList(), results)
    }

    @Test
    fun release_whileLoading_createsNoPlayer() = runTest {
        val controller = createController()
        controller.load()

        controller.release()
        runCurrent()

        assertNull(controller.player)
        assertEquals(VideoTrimPhase.LOADING, controller.uiState.phase)
    }

    @Test
    fun release_whileTrimming_deliversNoResult() = runTest {
        val controller = createLoadedController()
        platform.trimmer.result = successResult
        controller.trim()

        controller.release()
        runCurrent()

        assertEquals(emptyList(), results)
    }

    @Test
    fun release_releasesThePlayer() = runTest {
        val controller = createLoadedController()

        controller.release()

        assertTrue(player.isReleased)
        assertNull(controller.player)
    }

    private fun TestScope.createController(
        limits: VideoTrimLimits = VideoTrimLimits(),
        platform: FakeVideoTrimPlatform = this@VideoTrimControllerTest.platform,
    ) = VideoTrimController(SOURCE_PATH, limits, platform, parentScope = backgroundScope, onTrimmed = results::add)

    private fun TestScope.createLoadedController(
        limits: VideoTrimLimits = VideoTrimLimits(),
        platform: FakeVideoTrimPlatform = this@VideoTrimControllerTest.platform,
    ): VideoTrimController = createController(limits, platform).also {
        it.load()
        runCurrent()
    }

    private fun TestScope.selectPart(controller: VideoTrimController, startMillis: Long, endMillis: Long) {
        controller.moveHandle(VideoTrimHandle.START, startMillis)
        controller.moveHandle(VideoTrimHandle.END, endMillis)
        runCurrent()
    }

    private companion object {
        const val SOURCE_PATH = "/videos/source.mp4"
        const val VIDEO_DURATION = 100_000L
        const val ONE_POSITION_UPDATE = 34L
        val successResult = VideoTrimResult.Success("/videos/new.mp4", 1_000, 20_000, 60_000, testVideoMetadata())
    }
}
