package core.presentation.component.paginatedlistview

import kotlin.test.Test
import kotlin.test.assertTrue

class PaginatedListViewBinaryCompatibilityTest {
    @Test
    fun paginatedListView_keepsTheSignatureWithoutStateSlots() {
        val parameterTypeLists = paginatedListViewParameterTypeLists()

        val slotParameterCount = 2
        val isSignatureWithoutSlotsPresent = parameterTypeLists.any { parameterTypes ->
            parameterTypeLists.any { otherParameterTypes ->
                otherParameterTypes.size - parameterTypes.size == slotParameterCount
            }
        }

        assertTrue(isSignatureWithoutSlotsPresent, "Methods found: $parameterTypeLists")
    }

    @Test
    fun paginatedListView_keepsTheSignatureWithStateSlotsWithoutTheFirstPageLoadingSlot() {
        val parameterTypeLists = paginatedListViewParameterTypeLists()
        val newestParameterTypes = parameterTypeLists.maxBy { parameterTypes -> parameterTypes.size }
        val firstPageLoadingSlotIndex = newestParameterTypes.lastIndexOf(COMPOSABLE_SLOT_TYPE)
        val previousParameterTypes = newestParameterTypes.filterIndexed { index, _ -> index != firstPageLoadingSlotIndex }

        assertTrue(previousParameterTypes in parameterTypeLists, "Methods found: $parameterTypeLists")
    }

    private fun paginatedListViewParameterTypeLists(): List<List<String>> =
        Class.forName("core.presentation.component.PaginatedListViewKt").methods
            .filter { method -> method.name == "PaginatedListView" }
            .map { method -> method.parameterTypes.map { parameterType -> parameterType.name } }

    private companion object {
        const val COMPOSABLE_SLOT_TYPE = "kotlin.jvm.functions.Function2"
    }
}
