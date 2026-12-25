package core.videotrim.internal

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ReadableColorTest {
    @Test
    fun contrast_isTheOneOfWcag() {
        assertEquals(21f, Color.White.contrastWith(Color.Black), absoluteTolerance = 0.01f)
        assertEquals(21f, Color.Black.contrastWith(Color.White), absoluteTolerance = 0.01f)
        assertEquals(1f, Color.Red.contrastWith(Color.Red), absoluteTolerance = 0.01f)
        assertEquals(5.25f, Color.Red.contrastWith(Color.Black), absoluteTolerance = 0.01f)
    }

    @Test
    fun readableColor_staysAsItIs() {
        assertEquals(Color.Red, Color.Red.readableOn(background = Color.Black, contentColor = Color.White))
    }

    @Test
    fun weakColor_movesOnlyAsFarAsNeeded() {
        val weakRed = Color(0xFFE43030)
        val background = Color(0xFF232529)

        val readableRed = weakRed.readableOn(background, contentColor = Color.White)

        assertNotEquals(weakRed, readableRed)
        assertTrue(readableRed.contrastWith(background) in 4.5f..5.5f, "${readableRed.contrastWith(background)}")
        assertTrue(readableRed.red > readableRed.green + 0.3f, "It has to look red: $readableRed")
    }

    @Test
    fun colorOnABackgroundWithoutReadableColors_becomesTheContentColor() {
        val contentColor = Color(0xFF888888)

        assertEquals(contentColor, Color.Gray.readableOn(background = Color.Gray, contentColor = contentColor))
    }
}
