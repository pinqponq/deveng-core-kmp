package core.presentation.component.mediaviewer.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import core.presentation.component.CustomSlider
import core.presentation.theme.LocalComponentTheme
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_content_description_video_position
import org.jetbrains.compose.resources.stringResource

private val TrackHeight = 4.dp
private val ThumbSize = 12.dp

// Material makes a slider at least this tall and puts a lower thumb at the top of that height,
// so the thumb and the track both fill it to share one center line.
private val SliderHeight = 16.dp
private const val UNPLAYED_TRACK_ALPHA = 0.3f

@Composable
internal fun VideoSeekBar(
    playedFraction: Float,
    isEnabled: Boolean,
    onScrub: (fraction: Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = LocalComponentTheme.current.mediaViewerHeader.closeIconTint
    val positionContentDescription = stringResource(resource = Res.string.shared_content_description_video_position)

    CustomSlider(
        containerModifier = modifier,
        sliderModifier = Modifier.semantics { contentDescription = positionContentDescription },
        minValue = 0f,
        maxValue = 1f,
        value = playedFraction,
        isEnabled = isEnabled,
        isCurrentValueVisible = false,
        onValueChange = onScrub,
        onValueChangeFinished = { onScrubFinished() },
        thumb = {
            Box(
                modifier = Modifier.height(height = SliderHeight),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(size = ThumbSize)
                        .background(color = color, shape = CircleShape),
                )
            }
        },
        track = { trackFraction ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height = SliderHeight),
                contentAlignment = Alignment.CenterStart,
            ) {
                VideoSeekBarTrack(playedFraction = trackFraction, color = color)
            }
        },
    )
}

@Composable
private fun VideoSeekBarTrack(
    playedFraction: Float,
    color: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height = TrackHeight)
            .clip(shape = RoundedCornerShape(size = TrackHeight))
            .background(color = color.copy(alpha = UNPLAYED_TRACK_ALPHA)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = playedFraction)
                .fillMaxHeight()
                .background(color = color),
        )
    }
}
