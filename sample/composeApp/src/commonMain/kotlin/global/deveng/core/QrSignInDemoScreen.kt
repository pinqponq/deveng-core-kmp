package global.deveng.core

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import core.presentation.component.CustomIconButton
import core.presentation.component.qrcode.QrCodePanel
import core.presentation.component.sessionlistitem.SessionListItem
import core.presentation.theme.CoreMediumTextStyle
import deveng_core_kmp.sample.composeapp.generated.resources.Res
import deveng_core_kmp.sample.composeapp.generated.resources.ic_arrow_left
import deveng_core_kmp.sample.composeapp.generated.resources.ic_photo_library
import kotlinx.coroutines.delay

private const val DEMO_CODE = "https://deveng.global/sign-in-demo"
private const val END_SESSION_DURATION_MILLISECONDS = 1500L

private enum class QrPanelDemoState(val label: String) {
    LOADING(label = "Loading"),
    READY(label = "Ready"),
    EXPIRED(label = "Expired")
}

@Composable
internal fun QrSignInDemoScreen(onBack: () -> Unit) {
    var panelState by remember { mutableStateOf(QrPanelDemoState.READY) }
    var endingSession by remember { mutableStateOf<String?>(null) }
    val sessions = remember { mutableStateListOf("Chrome, Windows", "Safari, macOS") }

    LaunchedEffect(endingSession) {
        val session = endingSession ?: return@LaunchedEffect
        delay(END_SESSION_DURATION_MILLISECONDS)
        sessions.remove(session)
        endingSession = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(color = MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 72.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(space = 16.dp)
        ) {
            QrPanelDemoState.entries.forEach { state ->
                TextButton(onClick = { panelState = state }) { Text(text = state.label) }
            }

            QrCodePanel(
                data = DEMO_CODE.takeIf { panelState != QrPanelDemoState.LOADING },
                contentDescription = "Demo sign-in code",
                coverContent = if (panelState == QrPanelDemoState.EXPIRED) {
                    { ExpiredCodeCover(onNewCodeClick = { panelState = QrPanelDemoState.READY }) }
                } else {
                    null
                }
            )

            sessions.forEach { session ->
                SessionListItem(
                    title = session,
                    description = "Last used today",
                    endSessionText = "Sign out",
                    onEndSessionClick = { if (endingSession == null) endingSession = session },
                    icon = Res.drawable.ic_photo_library,
                    isEndSessionInProgress = session == endingSession
                )
            }
        }

        CustomIconButton(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(all = 16.dp),
            icon = Res.drawable.ic_arrow_left,
            iconDescription = "Back",
            onClick = onBack
        )
    }
}

@Composable
private fun ExpiredCodeCover(onNewCodeClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "This code is no longer valid",
            style = CoreMediumTextStyle().copy(color = Color.Black)
        )
        TextButton(onClick = onNewCodeClick) { Text(text = "New code") }
    }
}
