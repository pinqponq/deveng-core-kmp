package core.videotrim

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Styling for [VideoTrimScreen]: colors, timeline sizes and paddings. Buttons and texts follow the core component theme. */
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
    val timelineHeight: Dp = 56.dp,
    val timelineCornerRadius: Dp = 8.dp,
    val handleWidth: Dp = 16.dp,
    val selectionBorderWidth: Dp = 3.dp,
    val playheadWidth: Dp = 3.dp,
    val contentPadding: Dp = 16.dp,
    val contentSpacing: Dp = 12.dp,
)

object VideoTrimDefaults {
    private const val UNSELECTED_PART_ALPHA = 0.6f
    private const val SECONDARY_CONTENT_ALPHA = 0.7f

    /** Colors from the app's [MaterialTheme]. */
    @Composable
    fun theme(): VideoTrimTheme {
        val colorScheme = MaterialTheme.colorScheme

        return VideoTrimTheme(
            backgroundColor = colorScheme.surface,
            contentColor = colorScheme.onSurface,
            secondaryContentColor = colorScheme.onSurface.copy(alpha = SECONDARY_CONTENT_ALPHA),
            errorColor = colorScheme.error,
            videoBackgroundColor = colorScheme.scrim,
            timelineBackgroundColor = colorScheme.surfaceVariant,
            unselectedPartColor = colorScheme.scrim.copy(alpha = UNSELECTED_PART_ALPHA),
            selectionColor = colorScheme.primary,
            selectionGripColor = colorScheme.onPrimary,
            playheadColor = Color.White,
            playButtonBackgroundColor = colorScheme.primary,
            playButtonIconColor = colorScheme.onPrimary,
        )
    }
}
