package core.presentation.component.keyboard

import androidx.compose.runtime.Immutable

/**
 * The keys that [CustomKeyboard] shows. Create an own layout for other keys, for example Turkish letters.
 *
 * @property label Text of the switch key that opens this layout.
 * @property rows Characters of each row, from top to bottom. Each character is one key. The last row also
 * holds the switch key and the shift key at its start and the delete key at its end.
 * @property shiftRows Characters that the shift key puts in the places of [rows], so each row has as many characters as
 * the same row of [rows]. Without them there is no shift key.
 */
@Immutable
data class KeyboardLayout(
    val label: String,
    val rows: List<String>,
    val shiftRows: List<String> = emptyList()
) {
    init {
        require(rows.any { it.isNotEmpty() }) { "The keyboard layout \"$label\" has no characters." }
        require(shiftRows.isEmpty() || shiftRows.map { it.length } == rows.map { it.length }) {
            "The rows and the shift rows of the keyboard layout \"$label\" have different lengths."
        }
    }

    /** This layout after a click on the shift key. A second click brings the first characters back. */
    internal val shiftedLayout: KeyboardLayout?
        get() = if (shiftRows.isEmpty()) null else copy(rows = shiftRows, shiftRows = rows)

    /** This layout with a row of digits above it, for a wide screen. */
    fun withDigitRow(): KeyboardLayout = copy(
        rows = listOf(DIGIT_ROW) + rows,
        shiftRows = if (shiftRows.isEmpty()) emptyList() else listOf(DIGIT_ROW) + shiftRows
    )

    companion object {
        private const val DIGIT_ROW = "1234567890"

        /** Keys 0 to 9 in the order of a phone keypad. */
        val Digits = KeyboardLayout(label = "123", rows = listOf("123", "456", "789", "0"))

        /** Only capital letters A to Z in the QWERTY order. */
        val CapitalLetters = KeyboardLayout(label = "ABC", rows = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"))

        /** Only small letters a to z in the QWERTY order. */
        val SmallLetters = KeyboardLayout(label = "abc", rows = CapitalLetters.rows.map { it.lowercase() })

        /** [SmallLetters] with a shift key that switches to [CapitalLetters] and back. */
        val Letters = KeyboardLayout(label = "ABC", rows = SmallLetters.rows, shiftRows = CapitalLetters.rows)
    }
}
