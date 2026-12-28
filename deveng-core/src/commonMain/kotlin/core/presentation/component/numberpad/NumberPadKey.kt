package core.presentation.component.numberpad

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import core.presentation.theme.LocalComponentTheme

/**
 * One key of [NumberPad]. It has no click debounce, because quick taps on one key are normal while typing a code.
 */
@Composable
internal fun NumberPadKey(
    isEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val numberPadTheme = LocalComponentTheme.current.numberPad
    val contentColor = if (isEnabled) {
        numberPadTheme.keyContentColor
    } else {
        numberPadTheme.keyContentColor.copy(alpha = numberPadTheme.disabledContentAlpha)
    }

    Surface(
        modifier = modifier
            .heightIn(min = numberPadTheme.keyHeight)
            .semantics { role = Role.Button },
        enabled = isEnabled,
        shape = numberPadTheme.keyShape,
        color = numberPadTheme.keyColor,
        contentColor = contentColor,
        onClick = onClick
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
