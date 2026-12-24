package core.presentation.component.mediaviewer.internal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_content_description_show_video_controls
import org.jetbrains.compose.resources.stringResource

/**
 * Controls drawn over a video. While the video plays they hide after [VIDEO_CONTROLS_HIDE_DELAY_MILLIS]
 * without a tap, a mouse movement or a key press; a paused video keeps them on screen. Pointer and key
 * events are only observed, never consumed, so a pager or a swipe-to-dismiss around the video still gets them.
 *
 * @param onSeek Invoked once, with a fraction from 0 to 1, when a seek bar drag ends.
 */
@Composable
internal fun VideoControls(
    playbackState: VideoPlaybackState,
    onPlayPauseButtonClick: () -> Unit,
    onMuteButtonClick: () -> Unit,
    onSeek: (fraction: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val controlsState = remember { VideoControlsState() }
    val focusRequester = remember { FocusRequester() }
    val areControlsVisible = controlsState.areControlsVisible(isPlaying = playbackState.isPlaying)
    val showControlsContentDescription = stringResource(resource = Res.string.shared_content_description_show_video_controls)

    LaunchedEffect(controlsState.interactionCount, playbackState.isPlaying) {
        controlsState.showUntilHideDelayPasses()
    }

    // A button that leaves the screen loses its focus, and then no key press would reach the controls.
    LaunchedEffect(areControlsVisible) {
        if (!areControlsVisible) {
            controlsState.keepFocus { focusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = showControlsContentDescription
                onClick {
                    controlsState.registerInteraction()
                    true
                }
            }
            .onFocusChanged { focusState -> controlsState.updateFocus(hasFocus = focusState.hasFocus) }
            .onPreviewKeyEvent {
                controlsState.registerInteraction()
                false
            }
            .focusRequester(focusRequester)
            .focusable()
            .pointerInput(controlsState) {
                awaitPointerEventScope {
                    // Compose repeats a Move event at the same position when the layout under a resting
                    // mouse changes, and gives a hovering mouse no previous position, so it is kept here.
                    var lastPosition: Offset? = null
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val position = event.changes.first().position
                        val hasMoved = event.type == PointerEventType.Move && position != lastPosition
                        lastPosition = position
                        if (hasMoved || event.type == PointerEventType.Press) {
                            controlsState.registerInteraction()
                        }
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = areControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            VideoControlBar(
                uiState = controlsState.controlBarUiState(playbackState = playbackState),
                onPlayPauseButtonClick = onPlayPauseButtonClick,
                onMuteButtonClick = onMuteButtonClick,
                onScrub = controlsState::scrubTo,
                onScrubFinished = { controlsState.finishScrub()?.let(onSeek) },
            )
        }
    }
}
