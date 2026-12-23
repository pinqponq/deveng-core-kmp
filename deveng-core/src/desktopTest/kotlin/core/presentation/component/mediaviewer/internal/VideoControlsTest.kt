package core.presentation.component.mediaviewer.internal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import core.presentation.theme.AppTheme
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_content_description_mute_video
import global.deveng.deveng_core.generated.resources.shared_content_description_pause_video
import global.deveng.deveng_core.generated.resources.shared_content_description_play_video
import global.deveng.deveng_core.generated.resources.shared_content_description_show_video_controls
import global.deveng.deveng_core.generated.resources.shared_content_description_unmute_video
import global.deveng.deveng_core.generated.resources.shared_content_description_video_position
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalTestApi::class)
class VideoControlsTest {
    private var playbackState by mutableStateOf(PLAYING_STATE)
    private var labels = emptyMap<StringResource, String>()
    private var playPauseClickCount = 0
    private var muteClickCount = 0
    private val seekFractions = mutableListOf<Float>()

    @Test
    fun clickPauseButton_whilePlaying_sendsOnePlayPauseClick() = runComposeUiTest {
        showControls()

        onNodeWithContentDescription(textOf(Res.string.shared_content_description_pause_video)).performClick()

        assertEquals(1, playPauseClickCount)
        assertEquals(0, muteClickCount)
    }

    @Test
    fun showControls_whilePaused_offersPlayAndShowsTimes() = runComposeUiTest {
        playbackState = PLAYING_STATE.copy(isPlaying = false)
        showControls()

        onNodeWithContentDescription(textOf(Res.string.shared_content_description_play_video)).assertIsDisplayed()
        onNodeWithText("0:05").assertIsDisplayed()
        onNodeWithText("0:20").assertIsDisplayed()
    }

    @Test
    fun clickMuteButton_whileSoundIsOn_sendsOneMuteClick() = runComposeUiTest {
        showControls()

        onNodeWithContentDescription(textOf(Res.string.shared_content_description_mute_video)).performClick()

        assertEquals(1, muteClickCount)
        assertEquals(0, playPauseClickCount)
    }

    @Test
    fun showControls_whileMuted_offersUnmute() = runComposeUiTest {
        playbackState = PLAYING_STATE.copy(isMuted = true)
        showControls()

        onNodeWithContentDescription(textOf(Res.string.shared_content_description_unmute_video)).assertIsDisplayed()
    }

    @Test
    fun playVideo_withoutInteraction_hidesControlsAfterDelay() = runComposeUiTest {
        mainClock.autoAdvance = false
        showControls()

        mainClock.advanceTimeBy(VIDEO_CONTROLS_HIDE_DELAY_MILLIS - TIME_MARGIN_MILLIS)
        assertControlsVisible(isVisible = true)
        mainClock.advanceTimeBy(TIME_MARGIN_MILLIS + ANIMATION_MILLIS)
        assertControlsVisible(isVisible = false)
    }

    @Test
    fun pauseVideo_withoutInteraction_keepsControls() = runComposeUiTest {
        mainClock.autoAdvance = false
        playbackState = PLAYING_STATE.copy(isPlaying = false)
        showControls()

        mainClock.advanceTimeBy(VIDEO_CONTROLS_HIDE_DELAY_MILLIS + ANIMATION_MILLIS)

        assertControlsVisible(isVisible = true)
    }

    @Test
    fun tapVideo_withHiddenControls_showsControlsAgain() = runComposeUiTest {
        hideControls()

        onNodeWithTag(CONTROLS_TAG).performTouchInput { down(Offset(x = 10f, y = 10f)); up() }
        mainClock.advanceTimeBy(ANIMATION_MILLIS)

        assertControlsVisible(isVisible = true)
    }

    @Test
    fun moveMouse_withHiddenControls_showsControlsAgain() = runComposeUiTest {
        hideControls()

        onNodeWithTag(CONTROLS_TAG).performMouseInput {
            enter(Offset(x = 10f, y = 10f))
            moveTo(Offset(x = 30f, y = 30f))
        }
        mainClock.advanceTimeBy(ANIMATION_MILLIS)

        assertControlsVisible(isVisible = true)
    }

    @Test
    fun playVideo_underRestingMouse_hidesControlsWhileTimeAdvances() = runComposeUiTest {
        mainClock.autoAdvance = false
        showControls()
        onNodeWithTag(CONTROLS_TAG).performMouseInput { moveTo(center.copy(y = bottom - MOUSE_BOTTOM_DISTANCE_PX)) }

        val updateCount = ((VIDEO_CONTROLS_HIDE_DELAY_MILLIS + ANIMATION_MILLIS) / PLAYBACK_UPDATE_MILLIS).toInt()
        repeat(times = updateCount) { index ->
            playbackState = PLAYING_STATE.copy(positionSeconds = index.toFloat() % DURATION_SECONDS)
            mainClock.advanceTimeBy(PLAYBACK_UPDATE_MILLIS)
        }

        assertControlsVisible(isVisible = false)
    }

    @Test
    fun releaseFinger_afterLongPress_doesNotShowControlsAgain() = runComposeUiTest {
        mainClock.autoAdvance = false
        showControls()
        onNodeWithTag(CONTROLS_TAG).performTouchInput { down(Offset(x = 10f, y = 10f)) }
        mainClock.advanceTimeBy(VIDEO_CONTROLS_HIDE_DELAY_MILLIS + ANIMATION_MILLIS)

        onNodeWithTag(CONTROLS_TAG).performTouchInput { up() }
        mainClock.advanceTimeBy(ANIMATION_MILLIS)

        assertControlsVisible(isVisible = false)
    }

    @Test
    fun focusVideo_withHiddenControls_showsControlsAgain() = runComposeUiTest {
        hideControls()

        onNodeWithTag(CONTROLS_TAG).requestFocus()
        mainClock.advanceTimeBy(ANIMATION_MILLIS)

        assertControlsVisible(isVisible = true)
    }

    @Test
    fun pressKey_withFocusedVideoAndHiddenControls_showsControlsAgain() = runComposeUiTest {
        mainClock.autoAdvance = false
        showControls()
        onNodeWithTag(CONTROLS_TAG).requestFocus()
        mainClock.advanceTimeBy(VIDEO_CONTROLS_HIDE_DELAY_MILLIS + ANIMATION_MILLIS)
        assertControlsVisible(isVisible = false)

        onNodeWithTag(CONTROLS_TAG).performKeyInput { pressKey(Key.ShiftLeft) }
        mainClock.advanceTimeBy(ANIMATION_MILLIS)

        assertControlsVisible(isVisible = true)
    }

    @Test
    fun pressKey_afterFocusedButtonWasHidden_showsControlsAgain() = runComposeUiTest {
        mainClock.autoAdvance = false
        showControls()
        onNodeWithContentDescription(textOf(Res.string.shared_content_description_pause_video)).requestFocus()
        mainClock.advanceTimeBy(VIDEO_CONTROLS_HIDE_DELAY_MILLIS + ANIMATION_MILLIS)
        assertControlsVisible(isVisible = false)

        onNodeWithTag(CONTROLS_TAG).assertIsFocused().performKeyInput { pressKey(Key.ShiftLeft) }
        mainClock.advanceTimeBy(ANIMATION_MILLIS)

        assertControlsVisible(isVisible = true)
    }

    @Test
    fun showControls_atAWholeSecond_showsThatSecond() = runComposeUiTest {
        playbackState = PLAYING_STATE.copy(positionSeconds = 7f, durationSeconds = 23f)
        showControls()

        onNodeWithText("0:07").assertIsDisplayed()
    }

    @Test
    fun runShowControlsAction_withHiddenControls_showsControlsAgain() = runComposeUiTest {
        hideControls()

        onNodeWithTag(CONTROLS_TAG).performSemanticsAction(SemanticsActions.OnClick)
        mainClock.advanceTimeBy(ANIMATION_MILLIS)

        assertControlsVisible(isVisible = true)
    }

    @Test
    fun clickSeekBar_atItsMiddle_seeksToHalfOnce() = runComposeUiTest {
        showControls()

        onNodeWithContentDescription(textOf(Res.string.shared_content_description_video_position)).performClick()

        assertEquals(1, seekFractions.size)
        assertEquals(0.5f, seekFractions.single(), absoluteTolerance = 0.02f)
    }

    @Test
    fun dragSeekBar_untilReleased_showsDraggedTimeAndSeeksOnce() = runComposeUiTest {
        showControls()
        val seekBar = onNodeWithContentDescription(textOf(Res.string.shared_content_description_video_position))

        seekBar.performTouchInput {
            down(Offset(x = centerX / 2, y = centerY))
            moveTo(Offset(x = centerX, y = centerY))
        }
        waitForIdle()

        onNodeWithText("0:05").assertDoesNotExist()
        assertEquals(emptyList(), seekFractions)
        val draggedPosition = seekBar.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        onNodeWithText(formatVideoTime(seconds = draggedPosition * DURATION_SECONDS)).assertIsDisplayed()

        seekBar.performTouchInput { up() }
        waitForIdle()

        assertEquals(listOf(draggedPosition), seekFractions)
        onNodeWithText("0:05").assertIsDisplayed()
    }

    @Test
    fun holdSeekBar_longerThanHideDelay_keepsControlsWhilePlaying() = runComposeUiTest {
        mainClock.autoAdvance = false
        showControls()
        val seekBar = onNodeWithContentDescription(textOf(Res.string.shared_content_description_video_position))

        seekBar.performTouchInput {
            down(Offset(x = centerX / 2, y = centerY))
            moveTo(Offset(x = centerX, y = centerY))
        }
        mainClock.advanceTimeBy(VIDEO_CONTROLS_HIDE_DELAY_MILLIS + ANIMATION_MILLIS)

        assertControlsVisible(isVisible = true)
    }

    @Test
    fun showControls_beforeDurationIsKnown_disablesSeekBar() = runComposeUiTest {
        playbackState = VideoPlaybackState()
        showControls()

        onNodeWithContentDescription(textOf(Res.string.shared_content_description_video_position)).assertIsNotEnabled()
    }

    @Test
    fun pressKey_onFocusedVideo_reachesTheContentAround() = runComposeUiTest {
        var parentKeyDownCount = 0
        setContent {
            Box(
                modifier = Modifier.onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) parentKeyDownCount++
                    false
                },
            ) {
                ControlsUnderTest()
            }
        }
        onNodeWithTag(CONTROLS_TAG).requestFocus()

        onNodeWithTag(CONTROLS_TAG).performKeyInput { pressKey(Key.ShiftLeft) }

        assertEquals(1, parentKeyDownCount)
    }

    @Test
    fun showControls_always_describesTheAreaThatBringsThemBack() = runComposeUiTest {
        showControls()

        onNodeWithTag(CONTROLS_TAG)
            .assertContentDescriptionEquals(textOf(Res.string.shared_content_description_show_video_controls))
    }

    @Test
    fun showControls_whilePlaying_putsSeekBarAtPlayedFraction() = runComposeUiTest {
        showControls()

        onNodeWithContentDescription(textOf(Res.string.shared_content_description_video_position))
            .assertRangeInfoEquals(ProgressBarRangeInfo(current = 0.25f, range = 0f..1f))
    }

    @Test
    fun dragOverVideo_reachesTheContentAround() = runComposeUiTest {
        var parentPressCount = 0
        setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.any { it.pressed && !it.previousPressed && !it.isConsumed }) parentPressCount++
                            }
                        }
                    },
            ) {
                ControlsUnderTest()
            }
        }

        onNodeWithTag(CONTROLS_TAG).performTouchInput { down(Offset(x = 10f, y = 10f)); up() }

        assertEquals(1, parentPressCount)
    }

    private fun ComposeUiTest.showControls() {
        setContent { ControlsUnderTest() }
        mainClock.advanceTimeByFrame()
    }

    private fun ComposeUiTest.hideControls() {
        mainClock.autoAdvance = false
        showControls()
        mainClock.advanceTimeBy(VIDEO_CONTROLS_HIDE_DELAY_MILLIS + ANIMATION_MILLIS)
        assertControlsVisible(isVisible = false)
    }

    private fun ComposeUiTest.assertControlsVisible(isVisible: Boolean) {
        val seekBars = onAllNodes(hasContentDescription(textOf(Res.string.shared_content_description_video_position)))
        assertEquals(isVisible, seekBars.fetchSemanticsNodes().isNotEmpty())
    }

    private fun textOf(resource: StringResource): String = labels.getValue(resource)

    @Composable
    private fun ControlsUnderTest() {
        labels = LABEL_RESOURCES.associateWith { resource -> stringResource(resource) }
        AppTheme {
            VideoControls(
                modifier = Modifier.testTag(CONTROLS_TAG),
                playbackState = playbackState,
                onPlayPauseButtonClick = { playPauseClickCount++ },
                onMuteButtonClick = { muteClickCount++ },
                onSeek = { fraction -> seekFractions += fraction },
            )
        }
    }

    private companion object {
        val PLAYING_STATE = VideoPlaybackState(isPlaying = true, positionSeconds = 5f, durationSeconds = DURATION_SECONDS)
        val LABEL_RESOURCES = listOf(
            Res.string.shared_content_description_play_video,
            Res.string.shared_content_description_pause_video,
            Res.string.shared_content_description_mute_video,
            Res.string.shared_content_description_unmute_video,
            Res.string.shared_content_description_video_position,
            Res.string.shared_content_description_show_video_controls,
        )
        const val DURATION_SECONDS = 20f
        const val CONTROLS_TAG = "video_controls"
        const val MOUSE_BOTTOM_DISTANCE_PX = 30f
        const val PLAYBACK_UPDATE_MILLIS = 200L
        const val TIME_MARGIN_MILLIS = 200L
        const val ANIMATION_MILLIS = 1000L
    }
}
