package core.videotrim.internal.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import core.presentation.component.CustomButton
import core.presentation.component.CustomHeader
import core.videotrim.VideoTrimTexts
import core.videotrim.VideoTrimTheme
import core.videotrim.internal.VideoThumbnailLoader
import core.videotrim.internal.VideoTrimController
import core.videotrim.internal.VideoTrimPhase

internal val MinimumTouchHeight = 48.dp

@Composable
internal fun VideoTrimScreenContent(
    controller: VideoTrimController,
    createThumbnailLoader: (heightPixels: Int) -> VideoThumbnailLoader,
    texts: VideoTrimTexts,
    theme: VideoTrimTheme,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().background(theme.backgroundColor)) {
        CustomHeader(
            containerPadding = PaddingValues(horizontal = theme.contentPadding, vertical = theme.contentPadding / 2),
            backgroundColor = theme.backgroundColor,
            leftIconDescription = texts.closeButtonDescription,
            onLeftIconClick = onClose,
            centerSlot = {
                Text(
                    text = texts.title,
                    style = theme.titleTextStyle,
                    color = theme.contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )

        when (controller.uiState.phase) {
            VideoTrimPhase.LOADING -> VideoTrimCenteredContent(theme) { CircularProgressIndicator(color = theme.selectionColor) }

            VideoTrimPhase.LOAD_FAILED -> VideoTrimCenteredContent(theme) {
                VideoTrimMessage(text = texts.loadFailed, theme = theme)
                CustomButton(
                    modifier = Modifier.fillMaxWidth().heightIn(min = MinimumTouchHeight),
                    text = texts.retryButton,
                    onClick = controller::load,
                )
            }

            VideoTrimPhase.UNSUPPORTED -> VideoTrimCenteredContent(theme) { VideoTrimMessage(text = texts.unsupported, theme = theme) }

            VideoTrimPhase.EDITING, VideoTrimPhase.TRIMMING -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(theme.videoBackgroundColor)
                        .semantics { contentDescription = texts.videoDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    controller.player?.Picture(backgroundColor = theme.videoBackgroundColor, modifier = Modifier.fillMaxSize())
                    if (!controller.uiState.isPictureVisible) CircularProgressIndicator(color = theme.playheadColor)
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(theme.contentPadding),
                    verticalArrangement = Arrangement.spacedBy(theme.contentSpacing),
                ) {
                    if (controller.uiState.phase == VideoTrimPhase.TRIMMING) {
                        VideoTrimProgress(
                            progress = controller.uiState.trimProgress,
                            progressPercent = controller.uiState.trimProgressPercent,
                            isRetry = controller.uiState.isTrimRetry,
                            texts = texts,
                            theme = theme,
                            onCancelButtonClick = controller::cancelTrim,
                        )
                    } else {
                        VideoTrimEditor(
                            controller = controller,
                            createThumbnailLoader = createThumbnailLoader,
                            texts = texts,
                            theme = theme,
                        )
                    }
                }
            }
        }
    }
}
