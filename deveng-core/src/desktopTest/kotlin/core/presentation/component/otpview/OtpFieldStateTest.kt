package core.presentation.component.otpview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OtpFieldStateTest {

    @Test
    fun sync_withTheOldValueAfterTheFirstCharacter_keepsTheTypedText() {
        val state = OtpFieldState("")
        state.type("1")

        state.sync("")

        assertEquals("1", state.text)
    }

    @Test
    fun sync_withALateEcho_keepsTheNewerText() {
        val state = OtpFieldState("")
        state.type("1")
        state.type("12")

        state.sync("1")

        assertEquals("12", state.text)
    }

    @Test
    fun sync_withTheCallersOwnValue_replacesTheText() {
        val state = OtpFieldState("")
        state.type("1")
        state.sync("1")

        state.sync("987")

        assertEquals("987", state.text)
    }

    @Test
    fun sync_whenTheCallerClearsTheCode_clearsTheText() {
        val state = OtpFieldState("")
        state.type("1")
        state.sync("1")

        state.sync("")

        assertEquals("", state.text)
    }

    @Test
    fun sync_whenTheCallerShortensTheCodeAfterItsEcho_replacesTheText() {
        val state = OtpFieldState("")
        state.type("1")
        state.type("12")
        state.sync("1")
        state.sync("12")

        state.sync("1")

        assertEquals("1", state.text)
    }

    @Test
    fun sync_afterConflatedEchoes_stillTakesTheCallersOwnValue() {
        val state = OtpFieldState("")
        state.type("1")
        state.type("12")
        state.sync("12")

        state.sync("1")

        assertEquals("1", state.text)
    }

    @Test
    fun acceptClipboard_thenAnOlderEcho_keepsThePastedCode() {
        val state = OtpFieldState("")
        state.type("1")

        state.acceptClipboard(clipboardText = "123456", length = 6, allowLetters = false)
        state.sync("1")

        assertEquals("123456", state.text)
    }

    @Test
    fun acceptInput_withTheSameText_reportsNothing() {
        val state = OtpFieldState("12")

        assertNull(state.type("12"))
    }

    private fun OtpFieldState.type(newText: String): String? =
        acceptInput(newText = newText, length = 6, allowLetters = false)
}
