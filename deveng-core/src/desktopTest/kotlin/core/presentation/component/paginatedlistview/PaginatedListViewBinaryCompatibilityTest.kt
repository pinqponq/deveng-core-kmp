package core.presentation.component.paginatedlistview

import kotlin.test.Test
import kotlin.test.assertTrue

class PaginatedListViewBinaryCompatibilityTest {
    @Test
    fun paginatedListView_keepsTheSignatureWithoutStateSlots() {
        val paginatedListViewClass = Class.forName("core.presentation.component.PaginatedListViewKt")
        val parameterTypeLists = paginatedListViewClass.methods
            .filter { method -> method.name == "PaginatedListView" }
            .map { method -> method.parameterTypes.map { parameterType -> parameterType.name } }

        val slotParameterCount = 2
        val isSignatureWithoutSlotsPresent = parameterTypeLists.any { parameterTypes ->
            parameterTypeLists.any { otherParameterTypes ->
                otherParameterTypes.size - parameterTypes.size == slotParameterCount
            }
        }

        assertTrue(isSignatureWithoutSlotsPresent, "Methods found: $parameterTypeLists")
    }

    @Test
    fun paginatedListView_keepsTheSignatureWithoutTheFirstPageLoadingSlot() {
        val paginatedListViewClass = Class.forName("core.presentation.component.PaginatedListViewKt")
        val parameterTypeLists = paginatedListViewClass.methods
            .filter { method -> method.name == "PaginatedListView" }
            .map { method -> method.parameterTypes.map { parameterType -> parameterType.name } }

        val loadingSlotParameterCount = 1
        val isSignatureWithoutLoadingSlotPresent = parameterTypeLists.any { parameterTypes ->
            parameterTypeLists.any { otherParameterTypes ->
                otherParameterTypes.size - parameterTypes.size == loadingSlotParameterCount
            }
        }

        assertTrue(isSignatureWithoutLoadingSlotPresent, "Methods found: $parameterTypeLists")
    }
}
