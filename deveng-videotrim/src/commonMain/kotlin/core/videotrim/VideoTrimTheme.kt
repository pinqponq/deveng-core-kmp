package core.videotrim

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import core.presentation.theme.CoreMediumTextStyle
import core.presentation.theme.CoreRegularTextStyle
import core.presentation.theme.CoreSemiBoldTextStyle
import core.presentation.theme.LocalComponentTheme

/** Styling for [VideoTrimScreen]: colors, text styles, sizes and paddings. Buttons follow the core component theme. */
@Immutable
data class VideoTrimTheme(
    val backgroundColor: Color,
    val contentColor: Color,
    val secondaryContentColor: Color,
    val errorColor: Color,
    val videoBackgroundColor: Color,
    val timelineBackgroundColor: Color,
    val unselectedPartColor: Color,
    val selectionColor: Color,
    val selectionGripColor: Color,
    val playheadColor: Color,
    val playButtonBackgroundColor: Color,
    val playButtonIconColor: Color,
    val titleTextStyle: TextStyle,
    val messageTextStyle: TextStyle,
    val selectionDurationTextStyle: TextStyle,
    val estimatedSizeTextStyle: TextStyle,
    val errorTextStyle: TextStyle,
    val timelineTimeTextStyle: TextStyle,
    val playButtonSize: Dp = 48.dp,
    val timelineHeight: Dp = 56.dp,
    val timelineCornerRadius: Dp = 8.dp,
    val handleWidth: Dp = 20.dp,
    val selectionBorderWidth: Dp = 3.dp,
    val playheadWidth: Dp = 3.dp,
    val contentPadding: Dp = 16.dp,
    val contentSpacing: Dp = 12.dp,
)

object VideoTrimDefaults {
    private const val UNSELECTED_PART_ALPHA = 0.6f
    private const val SECONDARY_CONTENT_ALPHA = 0.7f
    private const val EMPTY_TIMELINE_ALPHA = 0.12f
    private const val READABLE_TEXT_CONTRAST = 4.5f
    private const val CONTRAST_STEP_COUNT = 10

    /**
     * Colors from the app's [MaterialTheme] and text styles from the core typography. The handles and the play button look
     * like the buttons of the core component theme. The playhead is white because it lies on the pictures of the video.
     */
    @Composable
    fun theme(): VideoTrimTheme {
        val colorScheme = MaterialTheme.colorScheme
        val buttonTheme = LocalComponentTheme.current.button

        return VideoTrimTheme(
            backgroundColor = colorScheme.surface,
            contentColor = colorScheme.onSurface,
            secondaryContentColor = colorScheme.onSurface.copy(alpha = SECONDARY_CONTENT_ALPHA),
            errorColor = colorScheme.error.readableOn(background = colorScheme.surface, contentColor = colorScheme.onSurface),
            videoBackgroundColor = colorScheme.scrim,
            timelineBackgroundColor = colorScheme.onSurface.copy(alpha = EMPTY_TIMELINE_ALPHA),
            unselectedPartColor = colorScheme.scrim.copy(alpha = UNSELECTED_PART_ALPHA),
            selectionColor = buttonTheme.containerColor,
            selectionGripColor = buttonTheme.contentColor,
            playheadColor = Color.White,
            playButtonBackgroundColor = buttonTheme.containerColor,
            playButtonIconColor = buttonTheme.contentColor,
            titleTextStyle = CoreSemiBoldTextStyle().copy(fontSize = 18.sp),
            messageTextStyle = CoreMediumTextStyle().copy(fontSize = 16.sp),
            selectionDurationTextStyle = CoreSemiBoldTextStyle().copy(fontSize = 18.sp),
            estimatedSizeTextStyle = CoreRegularTextStyle().copy(fontSize = 14.sp),
            errorTextStyle = CoreMediumTextStyle().copy(fontSize = 14.sp),
            timelineTimeTextStyle = CoreRegularTextStyle().copy(fontSize = 12.sp),
        )
    }

    /** Moves the color toward [contentColor] in small steps until small text in it is readable on [background]. */
    private fun Color.readableOn(background: Color, contentColor: Color): Color = (0..CONTRAST_STEP_COUNT)
        .map { step -> lerp(this, contentColor, step.toFloat() / CONTRAST_STEP_COUNT) }
        .firstOrNull { it.contrastWith(background) >= READABLE_TEXT_CONTRAST }
        ?: contentColor

    /** The contrast ratio of WCAG 2. */
    private fun Color.contrastWith(other: Color): Float {
        val lighter = maxOf(luminance(), other.luminance())
        val darker = minOf(luminance(), other.luminance())

        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
