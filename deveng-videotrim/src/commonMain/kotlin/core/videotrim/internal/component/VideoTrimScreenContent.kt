package core.videotrim.internal.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import core.presentation.component.CustomButton
import core.presentation.component.CustomHeader
import core.presentation.theme.CoreMediumTextStyle
import core.presentation.theme.CoreSemiBoldTextStyle
import core.videotrim.VideoTrimTexts
import core.videotrim.VideoTrimTheme
import core.videotrim.internal.VideoThumbnailLoader
import core.videotrim.internal.VideoTrimController
import core.videotrim.internal.VideoTrimPhase

private val TitleTextSize = 18.sp
private val MessageTextSize = 16.sp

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
            leftIconTint = theme.contentColor,
            leftIconDescription = texts.closeButtonDescription,
            onLeftIconClick = onClose,
            centerSlot = {
                Text(
                    text = texts.title,
                    style = CoreSemiBoldTextStyle().copy(fontSize = TitleTextSize),
                    color = theme.contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )

        when (controller.uiState.phase) {
            VideoTrimPhase.LOADING -> CenteredContent(theme) { CircularProgressIndicator(color = theme.selectionColor) }

            VideoTrimPhase.LOAD_FAILED -> CenteredContent(theme) {
                MessageText(text = texts.loadFailed, theme = theme)
                CustomButton(modifier = Modifier.fillMaxWidth(), text = texts.retryButton, onClick = controller::load)
            }

            VideoTrimPhase.UNSUPPORTED -> CenteredContent(theme) { MessageText(text = texts.unsupported, theme = theme) }

            VideoTrimPhase.EDITING, VideoTrimPhase.TRIMMING -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(theme.videoBackgroundColor)
                        .semantics { contentDescription = texts.videoDescription },
                ) {
                    controller.player?.Picture(modifier = Modifier.fillMaxSize())
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(theme.contentPadding),
                    verticalArrangement = Arrangement.spacedBy(theme.contentSpacing),
                ) {
                    if (controller.uiState.phase == VideoTrimPhase.TRIMMING) {
                        VideoTrimProgress(
                            progress = controller.uiState.trimProgress,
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

@Composable
private fun CenteredContent(theme: VideoTrimTheme, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(theme.contentPadding),
        verticalArrangement = Arrangement.spacedBy(theme.contentSpacing, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}

@Composable
private fun MessageText(text: String, theme: VideoTrimTheme) {
    Text(
        text = text,
        style = CoreMediumTextStyle().copy(fontSize = MessageTextSize),
        color = theme.contentColor,
        textAlign = TextAlign.Center,
    )
}
