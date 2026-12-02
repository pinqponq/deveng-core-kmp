package core.presentation.component

import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertTrue

class CustomButtonBinaryCompatibilityTest {

    @Test
    fun customButtonClass_keepsTheSignatureWithoutIsLoadingNextToTheNewOne() {
        val customButtonMethods = Class.forName(CUSTOM_BUTTON_FILE_CLASS).declaredMethods
            .filter { method -> method.name.startsWith(CUSTOM_BUTTON_NAME_PREFIX) && Modifier.isPublic(method.modifiers) }
        val parameterLists = customButtonMethods.map { method -> method.parameterTypes.toList() }

        val hasOldNextToNew = parameterLists.any { newParameters ->
            parameterLists.any { oldParameters ->
                oldParameters.size == newParameters.size - 1 &&
                    newParameters.indices.any { index ->
                        newParameters[index] == Boolean::class.javaPrimitiveType &&
                            newParameters.filterIndexed { otherIndex, _ -> otherIndex != index } == oldParameters
                    }
            }
        }

        assertTrue(hasOldNextToNew, "CustomButton signatures: $parameterLists")
    }

    private companion object {
        const val CUSTOM_BUTTON_FILE_CLASS = "core.presentation.component.CustomButtonKt"
        const val CUSTOM_BUTTON_NAME_PREFIX = "CustomButton-"
    }
}
