package core.presentation.component.qrcode

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import core.presentation.component.Slot
import core.presentation.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class QrCodePanelTest {

    @Test
    fun showPanel_whenDataArrives_replacesProgressWithCodeInTheSameSize() = runComposeUiTest {
        var data by mutableStateOf<String?>(null)
        setContent {
            AppTheme {
                QrCodePanel(
                    data = data,
                    modifier = Modifier.testTag(PANEL_TAG),
                    contentDescription = CODE_DESCRIPTION
                )
            }
        }
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
        val loadingBounds = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()

        data = CODE
        waitForIdle()

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
        onNodeWithContentDescription(CODE_DESCRIPTION).assertExists()
        assertEquals(loadingBounds, onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot())
    }

    @Test
    fun clickCoverButton_whenCoverIsShown_sendsClickAndHidesCodeFromAccessibility() = runComposeUiTest {
        var clickCount = 0
        setContent {
            AppTheme {
                QrCodePanel(
                    data = CODE,
                    contentDescription = CODE_DESCRIPTION,
                    coverContent = coverButton(onClick = { clickCount++ })
                )
            }
        }

        onNodeWithText(COVER_BUTTON).performClick()

        assertEquals(1, clickCount)
        onNodeWithContentDescription(CODE_DESCRIPTION).assertDoesNotExist()
    }

    @Test
    fun showCover_whenDataIsMissing_hidesProgress() = runComposeUiTest {
        setContent {
            AppTheme {
                QrCodePanel(data = null, coverContent = coverButton(onClick = {}))
            }
        }

        onNodeWithText(COVER_BUTTON).assertExists()
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
    }

    @Test
    fun showPanel_withLessSpaceThanItNeeds_shrinksTheCodeAndKeepsTheMargin() = runComposeUiTest {
        setContent {
            AppTheme {
                Box(modifier = Modifier.size(width = NARROW_WIDTH, height = 600.dp)) {
                    QrCodePanel(
                        data = CODE,
                        modifier = Modifier.testTag(PANEL_TAG),
                        contentDescription = CODE_DESCRIPTION,
                        contentPadding = MARGIN
                    )
                }
            }
        }

        val panel = onNodeWithTag(PANEL_TAG).getUnclippedBoundsInRoot()
        val code = onNodeWithContentDescription(CODE_DESCRIPTION).getUnclippedBoundsInRoot()

        assertEquals(NARROW_WIDTH, panel.width)
        assertEquals(NARROW_WIDTH, panel.height)
        assertTrue(code.left - panel.left >= MARGIN)
        assertTrue(panel.right - code.right >= MARGIN)
        assertTrue(code.top - panel.top >= MARGIN)
        assertTrue(panel.bottom - code.bottom >= MARGIN)
    }

    private fun coverButton(onClick: () -> Unit): Slot = {
        TextButton(onClick = onClick) { Text(text = COVER_BUTTON) }
    }

    private companion object {
        val NARROW_WIDTH = 272.dp
        val MARGIN = 24.dp
        const val PANEL_TAG = "panel"
        const val CODE = "sign-in-code"
        const val CODE_DESCRIPTION = "Sign-in code"
        const val COVER_BUTTON = "New code"
    }
}
