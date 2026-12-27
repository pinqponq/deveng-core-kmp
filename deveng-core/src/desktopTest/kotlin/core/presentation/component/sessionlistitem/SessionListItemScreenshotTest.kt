package core.presentation.component.sessionlistitem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import core.presentation.theme.AppTheme
import core.testing.SCREENSHOT_DENSITY
import core.testing.screenshotPath
import global.deveng.deveng_core.generated.resources.Res
import global.deveng.deveng_core.generated.resources.shared_ic_person
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SessionListItemScreenshotTest {

    @Test
    fun items_matchBaseline() = captureItems(name = "session_list_item", fontScale = 1f)

    @Test
    fun itemsInLargeFont_matchBaseline() = captureItems(name = "session_list_item_large_font", fontScale = 1.5f)

    @Test
    fun itemsWhileSessionIsEnding_matchBaseline() =
        captureItems(name = "session_list_item_ending", fontScale = 1f, isEndSessionInProgress = true)

    private fun captureItems(name: String, fontScale: Float, isEndSessionInProgress: Boolean = false) =
        runDesktopComposeUiTest(width = CANVAS_WIDTH_PX, height = CANVAS_HEIGHT_PX) {
            setContent {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = SCREENSHOT_DENSITY, fontScale = fontScale)
                ) {
                    AppTheme(darkTheme = true) {
                        Column(
                            modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(Res.drawable.shared_ic_person, null).forEach { icon ->
                                SessionListItem(
                                    title = "Chrome on Windows",
                                    description = "Last used 27 December 15:31",
                                    endSessionText = "Sign out",
                                    onEndSessionClick = {},
                                    icon = icon,
                                    isEndSessionInProgress = isEndSessionInProgress
                                )
                            }
                        }
                    }
                }
            }

            waitForIdle()

            onRoot().captureRoboImage(filePath = screenshotPath(name = name))
        }

    private companion object {
        const val CANVAS_WIDTH_PX = 800
        const val CANVAS_HEIGHT_PX = 600
    }
}
