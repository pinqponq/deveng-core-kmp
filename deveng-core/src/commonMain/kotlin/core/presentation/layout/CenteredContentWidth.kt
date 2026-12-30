package core.presentation.layout

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

/**
 * Keeps content readable in a wide window: it fills the width up to [contentMaxWidth] and is centered when the window
 * is wider.
 *
 * @param contentMaxWidth Largest width of the content without its own horizontal padding.
 * @param contentHorizontalPadding Horizontal padding the content adds after this modifier. It is added to the limit on
 * both sides, so that the padding does not make the content narrower than [contentMaxWidth].
 */
fun Modifier.centeredContentWidth(
    contentMaxWidth: Dp,
    contentHorizontalPadding: Dp = 0.dp
): Modifier = this
    .fillMaxWidth()
    .wrapContentWidth(align = Alignment.CenterHorizontally)
    .widthIn(max = contentMaxWidth + contentHorizontalPadding * 2)
    .fillMaxWidth()

/**
 * Horizontal padding that centers content of at most [contentMaxWidth] in [availableWidth].
 *
 * A lazy list with this content padding keeps the full width, so the mouse wheel also scrolls it over the empty space
 * beside the content.
 *
 * @param availableWidth Width of the list, usually `BoxWithConstraints.maxWidth`.
 * @param minimumPadding Padding that is kept when the content fills the whole width.
 * @param contentMaxWidth Largest width of the content between the paddings.
 */
fun calculateCenteredContentHorizontalPadding(
    availableWidth: Dp,
    minimumPadding: Dp,
    contentMaxWidth: Dp
): Dp = ((availableWidth - contentMaxWidth) / 2).coerceAtLeast(minimumValue = minimumPadding)
