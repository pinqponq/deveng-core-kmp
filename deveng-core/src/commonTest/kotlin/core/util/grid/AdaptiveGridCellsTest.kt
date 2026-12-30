package core.util.grid

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class AdaptiveGridCellsTest {

    private val gridCells = AdaptiveGridCells(minimumColumnCount = 2, cellMinWidth = 150.dp)

    @Test
    fun calculateCellSizes_inNarrowPhoneWindow_keepsTheMinimumColumnCount() {
        assertEquals(expected = listOf(138, 138), actual = calculateCellSizes(availableSize = 288))
    }

    @Test
    fun calculateCellSizes_inPhoneWindow_keepsTheMinimumColumnCount() {
        assertEquals(expected = listOf(184, 184), actual = calculateCellSizes(availableSize = 380))
    }

    @Test
    fun calculateCellSizes_inWideWindow_addsColumnsThatFit() {
        val cellSizes = calculateCellSizes(availableSize = 1248)

        assertEquals(expected = 7, actual = cellSizes.size)
        assertEquals(expected = 1248 - 6 * SPACING, actual = cellSizes.sum())
    }

    private fun calculateCellSizes(availableSize: Int): List<Int> = with(gridCells) {
        Density(density = 1f).calculateCrossAxisCellSizes(availableSize = availableSize, spacing = SPACING)
    }

    private companion object {
        const val SPACING = 12
    }
}
