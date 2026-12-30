package core.util.grid

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * As many columns of at least [cellMinWidth] as fit, but never fewer than [minimumColumnCount].
 * [GridCells.Adaptive] goes down to one column, so on a narrow phone it can show fewer columns than wanted.
 *
 * @param minimumColumnCount Number of columns that is kept even when the cells become narrower than [cellMinWidth].
 * @param cellMinWidth Smallest width of a cell once more columns than [minimumColumnCount] fit.
 */
data class AdaptiveGridCells(
    private val minimumColumnCount: Int,
    private val cellMinWidth: Dp
) : GridCells {

    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val fittingColumnCount = (availableSize + spacing) / (cellMinWidth.roundToPx() + spacing)
        val columns = GridCells.Fixed(count = maxOf(fittingColumnCount, minimumColumnCount))
        return with(columns) { calculateCrossAxisCellSizes(availableSize = availableSize, spacing = spacing) }
    }
}
