package core.presentation.component.qrcode

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import core.presentation.component.Slot
import core.presentation.theme.LocalComponentTheme

private const val COVER_ALPHA = 0.94f

/**
 * Panel for a QR code that another device scans and that can be replaced while it is on the screen, e.g. a
 * sign-in code. It keeps the same size in every state. The colors come from
 * [core.presentation.theme.QrCodeViewTheme], so the margin around the code has the light color a scanner needs.
 *
 * @param data Payload to encode. The panel shows a progress indicator while it is null.
 * @param modifier Modifier to be applied to the panel.
 * @param contentDescription Accessibility description of the QR code.
 * @param qrCodeSize Width and height of the QR code without the margin.
 * @param contentPadding Margin between the QR code and the edge of the panel.
 * @param shape Shape of the panel.
 * @param coverContent Optional content shown in the center of the panel instead of a readable code, e.g. a message
 * and a button for a new code. The code stays faintly visible behind it.
 */
@Composable
fun QrCodePanel(
    data: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    qrCodeSize: Dp = 280.dp,
    contentPadding: Dp = 24.dp,
    shape: Shape = RoundedCornerShape(24.dp),
    coverContent: Slot? = null
) {
    val qrCodeTheme = LocalComponentTheme.current.qrCodeView

    Box(
        modifier = modifier
            .clip(shape)
            .background(color = qrCodeTheme.lightColor)
            .size(qrCodeSize + contentPadding * 2),
        contentAlignment = Alignment.Center
    ) {
        if (data != null) {
            CustomQrCodeView(
                data = data,
                modifier = Modifier.size(qrCodeSize),
                contentDescription = contentDescription.takeIf { coverContent == null }
            )
        }

        if (coverContent != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color = qrCodeTheme.lightColor.copy(alpha = COVER_ALPHA))
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                coverContent()
            }
        } else if (data == null) {
            CircularProgressIndicator(color = qrCodeTheme.darkColor)
        }
    }
}
