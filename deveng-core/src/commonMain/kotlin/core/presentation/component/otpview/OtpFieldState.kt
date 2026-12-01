package core.presentation.component.otpview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import core.util.EMPTY

/**
 * The text of the hidden input field. It runs ahead of the caller's value until the caller echoes it back,
 * so a late echo cannot undo fast typing. A value the field never reported is the caller's own change and
 * replaces the text.
 */
internal class OtpFieldState(initialDigits: String) {

    var text by mutableStateOf(initialDigits)
        private set

    private var lastSeenDigits = initialDigits
    private val awaitedEchoes = mutableListOf<String>()

    fun sync(otpDigits: String) {
        if (otpDigits == lastSeenDigits) return
        lastSeenDigits = otpDigits

        val echoIndex = awaitedEchoes.indexOf(otpDigits)
        if (echoIndex >= 0) {
            awaitedEchoes.subList(0, echoIndex + 1).clear()
        } else {
            awaitedEchoes.clear()
            text = otpDigits
        }
    }

    /** Returns the code to report, or null when the input is rejected or changes nothing. */
    fun acceptInput(newText: String, length: Int, allowLetters: Boolean): String? {
        // A keyboard shortcut paste inserts the clipboard text after the typed characters.
        val insertedCode = codeFromClipboard(newText.removePrefix(text), length, allowLetters)
        val code = if (insertedCode?.length == length) insertedCode else normalize(newText, length, allowLetters)

        return code?.takeIf { it != text }?.also(::report)
    }

    /** Returns the pasted code to report, or null when the clipboard does not hold a valid code. */
    fun acceptClipboard(clipboardText: String?, length: Int, allowLetters: Boolean): String? =
        codeFromClipboard(clipboardText, length, allowLetters)?.also(::report)

    private fun report(code: String) {
        text = code
        awaitedEchoes += code
    }

    private fun codeFromClipboard(clipboardText: String?, length: Int, allowLetters: Boolean): String? =
        normalize(clipboardText?.trim() ?: String.EMPTY, length, allowLetters)?.takeIf { it.isNotEmpty() }

    private fun normalize(input: String, length: Int, allowLetters: Boolean): String? {
        val isAllowedCharacter: (Char) -> Boolean =
            if (allowLetters) Char::isLetterOrDigit else Char::isDigit
        if (input.length > length || !input.all(isAllowedCharacter)) return null

        return input.map { character -> character.uppercaseChar() }.joinToString(separator = "")
    }
}
