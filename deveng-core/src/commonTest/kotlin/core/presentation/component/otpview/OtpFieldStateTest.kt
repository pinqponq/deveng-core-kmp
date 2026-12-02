package core.presentation.component.otpview

import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OtpFieldStateTest {

    @Test
    fun sync_withTheOldValueAfterTheFirstCharacter_keepsTheTypedText() {
        val state = OtpFieldState("")
        state.type(FIRST_DIGIT)

        state.sync("")

        assertEquals(FIRST_DIGIT, state.text)
    }

    @Test
    fun sync_withALateEcho_keepsTheNewerText() {
        val state = OtpFieldState("")
        state.type(FIRST_DIGIT)
        state.type(FIRST_TWO_DIGITS)

        state.sync(FIRST_DIGIT)

        assertEquals(FIRST_TWO_DIGITS, state.text)
    }

    @Test
    fun sync_withTheCallersOwnValue_replacesTheText() {
        val state = OtpFieldState("")
        state.type(FIRST_DIGIT)
        state.sync(FIRST_DIGIT)

        state.sync(CALLER_CODE)

        assertEquals(CALLER_CODE, state.text)
    }

    @Test
    fun sync_whenTheCallerClearsTheCode_clearsTheText() {
        val state = OtpFieldState("")
        state.type(FIRST_DIGIT)
        state.sync(FIRST_DIGIT)

        state.sync("")

        assertEquals("", state.text)
    }

    @Test
    fun sync_whenTheCallerShortensTheCodeAfterItsEcho_replacesTheText() {
        val state = OtpFieldState("")
        state.type(FIRST_DIGIT)
        state.type(FIRST_TWO_DIGITS)
        state.sync(FIRST_DIGIT)
        state.sync(FIRST_TWO_DIGITS)

        state.sync(FIRST_DIGIT)

        assertEquals(FIRST_DIGIT, state.text)
    }

    @Test
    fun sync_afterConflatedEchoes_stillTakesTheCallersOwnValue() {
        val state = OtpFieldState("")
        state.type(FIRST_DIGIT)
        state.type(FIRST_TWO_DIGITS)
        state.sync(FIRST_TWO_DIGITS)

        state.sync(FIRST_DIGIT)

        assertEquals(FIRST_DIGIT, state.text)
    }

    @Test
    fun acceptClipboard_thenAnOlderEcho_keepsThePastedCode() {
        val state = OtpFieldState("")
        state.type(FIRST_DIGIT)

        state.acceptClipboard(clipboardText = FULL_CODE, length = CODE_LENGTH, allowLetters = false)
        state.sync(FIRST_DIGIT)

        assertEquals(FULL_CODE, state.text)
    }

    @Test
    fun acceptInput_withTheSameText_reportsNothing() {
        val state = OtpFieldState(FIRST_TWO_DIGITS)

        assertNull(state.type(FIRST_TWO_DIGITS))
    }

    @Test
    fun acceptInput_withAComposingLetter_keepsTheComposition() {
        val state = OtpFieldState("")

        state.type(COMPOSING_LETTER, composition = COMPOSING_RANGE, allowLetters = true)

        assertEquals(COMPOSING_RANGE, state.composition)
    }

    @Test
    fun acceptInput_whenTheTextIsNormalized_dropsTheComposition() {
        val state = OtpFieldState("")

        state.type(COMPOSING_LETTER.lowercase(), composition = COMPOSING_RANGE, allowLetters = true)

        assertEquals(COMPOSING_LETTER, state.text)
        assertNull(state.composition)
    }

    @Test
    fun acceptClipboard_afterComposing_dropsTheComposition() {
        val state = OtpFieldState("")
        state.type(COMPOSING_LETTER, composition = COMPOSING_RANGE, allowLetters = true)

        state.acceptClipboard(clipboardText = FULL_CODE, length = CODE_LENGTH, allowLetters = true)

        assertNull(state.composition)
    }

    @Test
    fun sync_withTheCallersOwnValueWhileComposing_dropsTheComposition() {
        val state = OtpFieldState("")
        state.type(COMPOSING_LETTER, composition = COMPOSING_RANGE, allowLetters = true)
        state.sync(COMPOSING_LETTER)

        state.sync(CALLER_CODE)

        assertEquals(CALLER_CODE, state.text)
        assertNull(state.composition)
    }

    private fun OtpFieldState.type(
        newText: String,
        composition: TextRange? = null,
        allowLetters: Boolean = false
    ): String? = acceptInput(newText = newText, newComposition = composition, length = CODE_LENGTH, allowLetters = allowLetters)

    private companion object {
        const val FULL_CODE = "123456"
        const val CODE_LENGTH = 6
        const val FIRST_DIGIT = "1"
        const val FIRST_TWO_DIGITS = "12"
        const val CALLER_CODE = "987"
        const val COMPOSING_LETTER = "A"
        val COMPOSING_RANGE = TextRange(0, 1)
    }
}
