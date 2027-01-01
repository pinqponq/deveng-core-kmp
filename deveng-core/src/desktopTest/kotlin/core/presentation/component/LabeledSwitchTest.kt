package core.presentation.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import core.presentation.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LabeledSwitchTest {

    @Test
    fun clickSwitch_withDefaultEnabledState_sendsNewCheckedState() = runDesktopComposeUiTest {
        val clickedStates = mutableListOf<Boolean>()
        setContent {
            AppTheme(darkTheme = false) {
                LabeledSwitch(label = LABEL, isChecked = false, onSwitchClick = { isChecked -> clickedStates += isChecked })
            }
        }

        onNode(isToggleable()).performClick()

        assertEquals(listOf(true), clickedStates)
    }

    @Test
    fun clickSwitch_whenDisabled_sendsNothing() = runDesktopComposeUiTest {
        val clickedStates = mutableListOf<Boolean>()
        setContent {
            AppTheme(darkTheme = false) {
                LabeledSwitch(
                    label = LABEL,
                    isChecked = false,
                    isEnabled = false,
                    onSwitchClick = { isChecked -> clickedStates += isChecked }
                )
            }
        }

        onNode(isToggleable()).assertIsNotEnabled().performClick()

        assertTrue(clickedStates.isEmpty())
    }

    @Test
    fun labeledSwitch_withLongLabelAtStart_keepsTheSwitchWidth() = runDesktopComposeUiTest {
        setSwitchInNarrowRow(label = LONG_LABEL, isLabelAtStart = true)

        assertSwitchKeepsItsWidthBesideTheLabel(label = LONG_LABEL)
    }

    @Test
    fun labeledSwitch_withLongLabelAtEnd_keepsTheSwitchWidth() = runDesktopComposeUiTest {
        setSwitchInNarrowRow(label = LONG_LABEL, isLabelAtStart = false)

        assertSwitchKeepsItsWidthBesideTheLabel(label = LONG_LABEL)
    }

    @Test
    fun labeledSwitch_withShortLabelAtStart_placesTheLabelAtTheRowStart() = runDesktopComposeUiTest {
        setSwitchInNarrowRow(label = LABEL, isLabelAtStart = true)

        onNodeWithText(LABEL).assertLeftPositionInRootIsEqualTo(0.dp)
        assertSwitchKeepsItsWidthBesideTheLabel(label = LABEL)
    }

    @Test
    fun labeledSwitch_withShortLabelAtEnd_placesTheLabelDirectlyBesideTheSwitch() = runDesktopComposeUiTest {
        setSwitchInNarrowRow(label = LABEL, isLabelAtStart = false)

        val labelWidth = onNodeWithText(LABEL).getUnclippedBoundsInRoot().width
        onNodeWithText(LABEL).assertLeftPositionInRootIsEqualTo(ROW_WIDTH - SWITCH_WIDTH - labelWidth)
        assertSwitchKeepsItsWidthBesideTheLabel(label = LABEL)
    }

    private fun ComposeUiTest.setSwitchInNarrowRow(label: String, isLabelAtStart: Boolean) {
        setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.width(ROW_WIDTH)) {
                    LabeledSwitch(
                        label = label,
                        isChecked = true,
                        isLabelAtStart = isLabelAtStart,
                        switchScale = 1f,
                        onSwitchClick = {}
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.assertSwitchKeepsItsWidthBesideTheLabel(label: String) {
        val switchBounds = onNode(isToggleable()).getUnclippedBoundsInRoot()
        val labelBounds = onNodeWithText(label).getUnclippedBoundsInRoot()
        assertDpEquals(expected = SWITCH_WIDTH, actual = switchBounds.width)
        assertDpEquals(expected = ROW_WIDTH, actual = switchBounds.right)
        assertTrue(labelBounds.right <= switchBounds.left + POSITION_TOLERANCE)
    }

    private fun assertDpEquals(expected: Dp, actual: Dp) =
        assertEquals(expected.value, actual.value, absoluteTolerance = POSITION_TOLERANCE.value)

    private companion object {
        const val LABEL = "Recording"
        const val LONG_LABEL = "Open the camera in widget mode every time the application starts"
        val ROW_WIDTH = 240.dp
        val SWITCH_WIDTH = 52.dp
        val POSITION_TOLERANCE = 0.5.dp
    }
}
