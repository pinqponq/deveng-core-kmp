package core.presentation.component.mediaviewer

import androidx.compose.runtime.snapshots.Snapshot
import core.presentation.component.videoplayer.fake.FakeVideoPlayerState
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopVideoPlaybackControlsTest {
    private val playerState = FakeVideoPlayerState()
    private val controls = DesktopVideoPlaybackControls(playerState = playerState)
    private val events = mutableListOf<VideoPlaybackEvent>()

    @Test
    fun loadVideo_reportsDurationAndPosition() = runTest {
        collectEvents()

        playerState.showFirstFrame(durationSeconds = DURATION_SECONDS)
        playerState.currentTime = POSITION_SECONDS
        Snapshot.sendApplyNotifications()

        assertContains(events, VideoPlaybackEvent.TotalTimeChange(totalSeconds = DURATION_SECONDS.toFloat()))
        assertContains(events, VideoPlaybackEvent.CurrentTimeChange(currentSeconds = POSITION_SECONDS.toFloat()))
    }

    @Test
    fun reachEnd_reportsTheEndAndStopsAskingForPlayback() = runTest {
        collectEvents()
        playerState.showFirstFrame(durationSeconds = DURATION_SECONDS)
        controls.play()

        playerState.reachEnd()
        Snapshot.sendApplyNotifications()

        assertEquals(1, events.count { it == VideoPlaybackEvent.MediaEnd })
        assertFalse(controls.isPlayRequested)
    }

    @Test
    fun playVideo_afterItsEnd_startsFromTheBeginning() {
        playerState.showFirstFrame(durationSeconds = DURATION_SECONDS)
        playerState.reachEnd()

        controls.togglePlayback()

        assertEquals(listOf(0f), playerState.seekedPositions)
        assertTrue(controls.isPlayRequested)
    }

    @Test
    fun playVideo_afterAPause_continuesFromTheSamePlace() {
        playerState.showFirstFrame(durationSeconds = DURATION_SECONDS)
        controls.togglePlayback()
        assertFalse(controls.isPlayRequested)

        playerState.isPlaying = false
        controls.togglePlayback()

        assertTrue(playerState.seekedPositions.isEmpty())
        assertTrue(controls.isPlayRequested)
    }

    @Test
    fun seekToFraction_withKnownDuration_usesThePlayersRange() {
        playerState.showFirstFrame(durationSeconds = DURATION_SECONDS)

        controls.seekToFraction(fraction = 0.25f)

        assertEquals(listOf(250f), playerState.seekedPositions)
    }

    @Test
    fun seekToFraction_whilePaused_repeatsUntilThePictureIsThere() = runTest {
        collectEvents()
        playerState.showFirstFrame(durationSeconds = DURATION_SECONDS)
        playerState.isPlaying = false

        controls.seekToFraction(fraction = 0.25f)
        Snapshot.sendApplyNotifications()
        advanceTimeBy(delayTimeMillis = REPEAT_WAIT_MILLIS)
        assertTrue(playerState.seekedPositions.size > 1)
        assertEquals(setOf(250f), playerState.seekedPositions.toSet())

        controls.play()
        val seekCount = playerState.seekedPositions.size
        advanceTimeBy(delayTimeMillis = REPEAT_WAIT_MILLIS)
        assertEquals(seekCount, playerState.seekedPositions.size)
    }

    @Test
    fun seekToFraction_whilePlaying_seeksOnce() = runTest {
        collectEvents()
        playerState.showFirstFrame(durationSeconds = DURATION_SECONDS)

        controls.seekToFraction(fraction = 0.25f)
        Snapshot.sendApplyNotifications()
        advanceTimeBy(delayTimeMillis = REPEAT_WAIT_MILLIS)

        assertEquals(listOf(250f), playerState.seekedPositions)
    }

    @Test
    fun seekTo_beforeTheDurationIsKnown_doesNothing() {
        controls.seekTo(seconds = 1f)

        assertTrue(playerState.seekedPositions.isEmpty())
        assertNull(controls.playbackState.durationSeconds)
    }

    @Test
    fun toggleMute_showsInThePlaybackState() {
        controls.toggleMute()

        assertTrue(controls.playbackState.isMuted)
    }

    private fun TestScope.collectEvents() {
        controls.setOnEvent { event -> events += event }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { controls.followPlayer() }
    }

    private companion object {
        const val DURATION_SECONDS = 8.0
        const val POSITION_SECONDS = 2.0
        const val REPEAT_WAIT_MILLIS = 500L
    }
}
