package core.presentation.component.mediaviewer.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.presentation.component.CustomIconButton
import core.presentation.theme.CoreMediumTextStyle
import core.presentation.theme.LocalComponentTheme
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_content_description_mute_video
import global.deveng.deveng_core.generated.resources.shared_content_description_pause_video
import global.deveng.deveng_core.generated.resources.shared_content_description_play_video
import global.deveng.deveng_core.generated.resources.shared_content_description_unmute_video
import global.deveng.deveng_core.generated.resources.shared_ic_pause
import global.deveng.deveng_core.generated.resources.shared_ic_play
import global.deveng.deveng_core.generated.resources.shared_ic_volume_off
import global.deveng.deveng_core.generated.resources.shared_ic_volume_on
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

// Wide enough for "00:00", so the seek bar does not move when the digits change.
private val TimeTextMinWidth = 40.dp
private val TimeTextSize = 13.sp

/**
 * Styled by [core.presentation.theme.MediaViewerHeaderTheme], so it looks like the viewer's header.
 */
@Composable
internal fun VideoControlBar(
    uiState: VideoControlBarUiState,
    onPlayPauseButtonClick: () -> Unit,
    onMuteButtonClick: () -> Unit,
    onScrub: (fraction: Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalComponentTheme.current.mediaViewerHeader

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = theme.outerHorizontalPadding, vertical = theme.outerVerticalPadding)
            .background(color = theme.panelBackgroundColor, shape = RoundedCornerShape(size = theme.panelCornerRadius))
            .padding(horizontal = theme.panelHorizontalPadding, vertical = theme.panelVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(space = theme.actionSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoControlButton(
            icon = if (uiState.isPauseIconVisible) Res.drawable.shared_ic_pause else Res.drawable.shared_ic_play,
            contentDescription = stringResource(
                resource = if (uiState.isPauseIconVisible) {
                    Res.string.shared_content_description_pause_video
                } else {
                    Res.string.shared_content_description_play_video
                },
            ),
            onClick = onPlayPauseButtonClick,
        )

        VideoTimeText(text = uiState.positionText, textAlign = TextAlign.End)

        VideoSeekBar(
            modifier = Modifier.weight(weight = 1f),
            playedFraction = uiState.playedFraction,
            isEnabled = uiState.isSeekEnabled,
            onScrub = onScrub,
            onScrubFinished = onScrubFinished,
        )

        VideoTimeText(text = uiState.durationText, textAlign = TextAlign.Start)

        VideoControlButton(
            icon = if (uiState.isMutedIconVisible) Res.drawable.shared_ic_volume_off else Res.drawable.shared_ic_volume_on,
            contentDescription = stringResource(
                resource = if (uiState.isMutedIconVisible) {
                    Res.string.shared_content_description_unmute_video
                } else {
                    Res.string.shared_content_description_mute_video
                },
            ),
            onClick = onMuteButtonClick,
        )
    }
}

@Composable
private fun VideoControlButton(
    icon: DrawableResource,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val theme = LocalComponentTheme.current.mediaViewerHeader

    CustomIconButton(
        icon = icon,
        iconDescription = contentDescription,
        iconTint = theme.closeIconTint,
        iconModifier = Modifier.size(size = theme.closeIconSize),
        buttonSize = theme.closeButtonSize,
        backgroundColor = Color.Transparent,
        shadowElevation = 0.dp,
        onClick = onClick,
    )
}

@Composable
private fun VideoTimeText(
    text: String,
    textAlign: TextAlign,
) {
    Text(
        modifier = Modifier.widthIn(min = TimeTextMinWidth),
        text = text,
        style = CoreMediumTextStyle().copy(fontSize = TimeTextSize),
        color = LocalComponentTheme.current.mediaViewerHeader.closeIconTint,
        textAlign = textAlign,
        maxLines = 1,
    )
}
