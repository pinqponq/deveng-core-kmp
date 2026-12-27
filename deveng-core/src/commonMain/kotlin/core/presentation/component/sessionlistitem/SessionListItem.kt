package core.presentation.component.sessionlistitem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import core.presentation.theme.CoreMediumTextStyle
import core.presentation.theme.CoreRegularTextStyle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * List row for one open session of a user: the device or browser, a short description and a button that ends it.
 *
 * @param title Name of the device or browser.
 * @param description Text under the title, e.g. when the session was last used.
 * @param endSessionText Label of the button that ends the session.
 * @param onEndSessionClick Callback invoked when that button is clicked.
 * @param modifier Modifier to be applied to the row.
 * @param icon Optional icon shown before the texts.
 * @param shape Shape of the row.
 * @param containerColor Background color of the row.
 * @param iconTint Tint of the icon.
 * @param endSessionTextColor Color of the button label.
 * @param titleTextStyle Text style of the title.
 * @param descriptionTextStyle Text style of the description.
 * @param contentPadding Padding inside the row.
 * @param iconSize Width and height of the icon.
 * @param contentSpacing Space between the icon, the texts and the button.
 * @param textSpacing Space between the title and the description.
 * @param isEndSessionInProgress Whether the session is being ended. The button then shows a progress indicator
 * and cannot be clicked.
 * @param progressIndicatorSize Width and height of that progress indicator.
 * @param progressIndicatorStrokeWidth Line width of that progress indicator.
 */
@Composable
fun SessionListItem(
    title: String,
    description: String,
    endSessionText: String,
    onEndSessionClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: DrawableResource? = null,
    shape: Shape = RoundedCornerShape(8.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    endSessionTextColor: Color = MaterialTheme.colorScheme.error,
    titleTextStyle: TextStyle = CoreMediumTextStyle().copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
    descriptionTextStyle: TextStyle = CoreRegularTextStyle().copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
    iconSize: Dp = 24.dp,
    contentSpacing: Dp = 12.dp,
    textSpacing: Dp = 2.dp,
    isEndSessionInProgress: Boolean = false,
    progressIndicatorSize: Dp = 20.dp,
    progressIndicatorStrokeWidth: Dp = 2.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(color = containerColor, shape = shape)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(contentSpacing)
    ) {
        if (icon != null) {
            Icon(
                modifier = Modifier.size(iconSize),
                painter = painterResource(icon),
                contentDescription = null,
                tint = iconTint
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(textSpacing)
        ) {
            Text(text = title, style = titleTextStyle)
            Text(text = description, style = descriptionTextStyle)
        }

        TextButton(onClick = onEndSessionClick, enabled = !isEndSessionInProgress) {
            Box(contentAlignment = Alignment.Center) {
                // Stays under the indicator, so the button keeps its width and its name. A transparent color is used
                // because Android hides a text with alpha 0 from screen readers.
                Text(
                    text = endSessionText,
                    style = titleTextStyle.copy(
                        color = if (isEndSessionInProgress) Color.Transparent else endSessionTextColor
                    )
                )

                if (isEndSessionInProgress) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(progressIndicatorSize),
                        color = endSessionTextColor,
                        strokeWidth = progressIndicatorStrokeWidth
                    )
                }
            }
        }
    }
}
