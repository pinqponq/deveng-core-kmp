package core.presentation.haptics

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

// Inside a scrollable container Compose reports a press up to this much after the touch.
private const val SCROLLABLE_PRESS_DELAY_MILLIS = 100L

/**
 * Plays the light tap haptic when a tap is completed and draws [visualIndication]. The haptic waits for the release,
 * so a touch that turns into a scroll stays silent. A press as long as a long press stays silent too, because
 * long-clickable elements already play their own haptic.
 */
internal data class TapHapticIndication(
    val visualIndication: IndicationNodeFactory? = null
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TapHapticIndicationNode(interactionSource = interactionSource, visualIndication = visualIndication)
}

/** The indication that a [TapHapticIndication] draws, or the indication itself when it plays no haptic. */
internal fun Indication.withoutTapHaptic(): Indication =
    (this as? TapHapticIndication)?.visualIndication ?: this

private class TapHapticIndicationNode(
    private val interactionSource: InteractionSource,
    visualIndication: IndicationNodeFactory?
) : DelegatingNode(), CompositionLocalConsumerModifierNode {

    private var isLongPress = false

    init {
        if (visualIndication != null) delegate(visualIndication.create(interactionSource))
    }

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions
                .filterIsInstance<PressInteraction>()
                .collectLatest { interaction -> handlePress(interaction) }
        }
    }

    private suspend fun handlePress(interaction: PressInteraction) {
        when (interaction) {
            is PressInteraction.Press -> {
                isLongPress = false
                delay(currentValueOf(LocalViewConfiguration).longPressTimeoutMillis - SCROLLABLE_PRESS_DELAY_MILLIS)
                isLongPress = true
            }

            is PressInteraction.Release ->
                if (!isLongPress) AppHaptics(currentValueOf(LocalHapticFeedback)).tap()
        }
    }
}
