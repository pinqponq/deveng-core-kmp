package core.presentation.component.sessionlistitem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import core.presentation.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SessionListItemTest {

    @Test
    fun clickEndSession_sendsClickOnce() = runComposeUiTest {
        var clickCount = 0
        setContent {
            AppTheme {
                SessionListItem(
                    title = TITLE,
                    description = DESCRIPTION,
                    endSessionText = END_SESSION,
                    onEndSessionClick = { clickCount++ }
                )
            }
        }

        onNodeWithText(END_SESSION).performClick()

        assertEquals(1, clickCount)
    }

    @Test
    fun showItem_whileSessionIsEnding_showsProgressAndKeepsTheButtonName() = runComposeUiTest {
        setContent {
            AppTheme {
                SessionListItem(
                    title = TITLE,
                    description = DESCRIPTION,
                    endSessionText = END_SESSION,
                    onEndSessionClick = {},
                    isEndSessionInProgress = true
                )
            }
        }

        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
        onNodeWithText(END_SESSION).assertExists().assertIsNotEnabled()
    }

    @Test
    fun showItem_withLongTitleOnNarrowScreen_keepsButtonInsideTheRow() = runComposeUiTest {
        setContent {
            AppTheme {
                Box(modifier = Modifier.width(ROW_WIDTH)) {
                    SessionListItem(
                        title = TITLE.repeat(LONG_TITLE_REPEAT_COUNT),
                        description = DESCRIPTION,
                        endSessionText = END_SESSION,
                        onEndSessionClick = {}
                    )
                }
            }
        }

        val button = onNodeWithText(END_SESSION)
        button.assertHeightIsAtLeast(MINIMUM_BUTTON_HEIGHT)
        button.assertWidthIsAtLeast(MINIMUM_BUTTON_WIDTH)
        assertTrue(button.getUnclippedBoundsInRoot().right <= ROW_WIDTH)
    }

    private companion object {
        const val TITLE = "Chrome, Windows "
        const val DESCRIPTION = "Last used today"
        const val END_SESSION = "Sign out"
        const val LONG_TITLE_REPEAT_COUNT = 10
        val ROW_WIDTH = 320.dp
        val MINIMUM_BUTTON_HEIGHT = 40.dp
        val MINIMUM_BUTTON_WIDTH = 48.dp
    }
}
