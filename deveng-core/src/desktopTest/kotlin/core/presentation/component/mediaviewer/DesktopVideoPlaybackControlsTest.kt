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
    fun playVideo_reportsDurationAndPosition() = runTest {
        collectEvents()
        showFirstFrame()
        controls.play()

        playerState.moveTo(seconds = POSITION_SECONDS)
        Snapshot.sendApplyNotifications()

        assertContains(events, VideoPlaybackEvent.TotalTimeChange(totalSeconds = DURATION_SECONDS.toFloat()))
        assertContains(events, VideoPlaybackEvent.CurrentTimeChange(currentSeconds = POSITION_SECONDS.toFloat()))
    }

    @Test
    fun loadVideo_beforeItIsPlayed_reportsNoPosition() = runTest {
        collectEvents()
        showFirstFrame()

        playerState.moveTo(seconds = POSITION_SECONDS)
        Snapshot.sendApplyNotifications()

        assertTrue(events.none { it is VideoPlaybackEvent.CurrentTimeChange })
    }

    @Test
    fun reachEnd_reportsTheEndOnceAndStaysAtTheStart() = runTest {
        collectEvents()
        showFirstFrame()
        controls.play()
        Snapshot.sendApplyNotifications()

        playerState.reachEnd()
        Snapshot.sendApplyNotifications()

        assertEquals(VideoPlaybackEvent.MediaEnd, events.last())
        assertEquals(1, events.count { it == VideoPlaybackEvent.MediaEnd })
        assertFalse(controls.isPlayRequested)
        assertEquals(0f, controls.playbackState.positionSeconds)
        assertEquals(0f, playerState.volume)
    }

    @Test
    fun reachEnd_afterAReplay_reportsTheEndAgain() = runTest {
        collectEvents()
        showFirstFrame()

        repeat(times = 2) {
            controls.togglePlayback()
            Snapshot.sendApplyNotifications()
            playerState.reachEnd()
            Snapshot.sendApplyNotifications()
        }

        assertEquals(2, events.count { it == VideoPlaybackEvent.MediaEnd })
    }

    @Test
    fun togglePlayback_switchesBetweenPlayingAndPaused() {
        showFirstFrame()

        controls.togglePlayback()
        assertTrue(controls.playbackState.isPlaying)

        controls.togglePlayback()
        assertFalse(controls.playbackState.isPlaying)
    }

    @Test
    fun seekToFraction_whilePaused_repeatsUntilThePictureIsThere() = runTest {
        collectEvents()
        showFirstFrame()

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
        showFirstFrame()
        controls.play()

        controls.seekToFraction(fraction = 0.25f)
        Snapshot.sendApplyNotifications()
        advanceTimeBy(delayTimeMillis = REPEAT_WAIT_MILLIS)

        assertEquals(listOf(250f), playerState.seekedPositions)
    }

    @Test
    fun reachEnd_rightAfterASeek_staysAtTheStart() = runTest {
        collectEvents()
        showFirstFrame()
        controls.play()
        controls.seekToFraction(fraction = 0.99f)
        Snapshot.sendApplyNotifications()

        playerState.reachEnd()
        Snapshot.sendApplyNotifications()
        advanceTimeBy(delayTimeMillis = REPEAT_WAIT_MILLIS)

        assertEquals(1, playerState.seekedPositions.size)
    }

    @Test
    fun seekToFraction_beforeTheFirstPicture_doesNothing() {
        playerState.duration = DURATION_SECONDS

        controls.seekToFraction(fraction = 0.25f)

        assertTrue(playerState.seekedPositions.isEmpty())
        assertNull(controls.playbackState.durationSeconds)
    }

    @Test
    fun toggleMute_showsInThePlaybackState() {
        controls.toggleMute()

        assertTrue(controls.playbackState.isMuted)
    }

    private fun showFirstFrame() {
        playerState.loop = true
        playerState.showFirstFrame(durationSeconds = DURATION_SECONDS)
        controls.startReporting()
        Snapshot.sendApplyNotifications()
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
