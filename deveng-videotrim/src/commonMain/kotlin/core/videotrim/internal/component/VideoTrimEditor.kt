package core.videotrim.internal.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.presentation.component.CustomButton
import core.presentation.component.CustomIconButton
import core.presentation.theme.CoreMediumTextStyle
import core.presentation.theme.CoreRegularTextStyle
import core.presentation.theme.CoreSemiBoldTextStyle
import core.videotrim.VideoTrimTexts
import core.videotrim.VideoTrimTheme
import core.videotrim.internal.VideoThumbnailLoader
import core.videotrim.internal.VideoTrimController
import core.videotrim.internal.VideoTrimUiState
import global.deveng.deveng_videotrim.generated.resources.Res
import global.deveng.deveng_videotrim.generated.resources.videotrim_ic_pause
import global.deveng.deveng_videotrim.generated.resources.videotrim_ic_play

private val PlayButtonSize = 48.dp
private val DurationTextSize = 18.sp
private val SizeTextSize = 14.sp
private val ErrorTextSize = 14.sp

@Composable
internal fun VideoTrimEditor(
    controller: VideoTrimController,
    createThumbnailLoader: (heightPixels: Int) -> VideoThumbnailLoader,
    texts: VideoTrimTexts,
    theme: VideoTrimTheme,
) {
    val uiState = controller.uiState

    VideoTimeline(
        controller = controller,
        createThumbnailLoader = createThumbnailLoader,
        texts = texts,
        theme = theme,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(theme.contentSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CustomIconButton(
            buttonSize = PlayButtonSize,
            icon = if (uiState.isPlaying) Res.drawable.videotrim_ic_pause else Res.drawable.videotrim_ic_play,
            iconDescription = if (uiState.isPlaying) texts.pauseButtonDescription else texts.playButtonDescription,
            iconTint = theme.playButtonIconColor,
            backgroundColor = theme.playButtonBackgroundColor,
            shadowElevation = 0.dp,
            clickDebounceMillis = 0,
            onClick = controller::togglePlayback,
        )

        Column {
            Text(
                text = texts.selectionDuration(uiState.selection.durationMillis),
                style = CoreSemiBoldTextStyle().copy(fontSize = DurationTextSize),
                color = theme.contentColor,
            )
            Text(
                text = texts.estimatedSize(uiState.estimatedSizeBytes),
                style = CoreRegularTextStyle().copy(fontSize = SizeTextSize),
                color = theme.secondaryContentColor,
            )
        }
    }

    // An empty line keeps the timeline under the finger where it is when a message appears during a drag.
    Text(
        text = uiState.errorText(texts).orEmpty(),
        style = CoreMediumTextStyle().copy(fontSize = ErrorTextSize),
        color = theme.errorColor,
    )

    CustomButton(
        modifier = Modifier.fillMaxWidth(),
        text = if (uiState.isTrimFailedErrorVisible) texts.retryButton else texts.confirmButton,
        enabled = uiState.isConfirmEnabled,
        onClick = controller::trim,
    )
}

private fun VideoTrimUiState.errorText(texts: VideoTrimTexts): String? = when {
    isDurationLimitErrorVisible -> texts.durationLimitExceeded
    isSizeLimitErrorVisible -> texts.sizeLimitExceeded
    isTrimFailedErrorVisible -> texts.trimFailed
    else -> null
}
