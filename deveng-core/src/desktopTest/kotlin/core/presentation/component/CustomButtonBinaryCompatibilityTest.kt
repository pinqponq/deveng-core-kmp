package core.presentation.component

import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertTrue

class CustomButtonBinaryCompatibilityTest {

    @Test
    fun loadCustomButtonClass_withIsLoadingOverload_keepsTheOldSignature() {
        val parameterLists = loadCustomButtonParameterLists()

        assertTrue(
            hasSignatureWithoutOneParameter(parameterLists = parameterLists, removedType = Boolean::class.javaPrimitiveType),
            "CustomButton signatures: $parameterLists"
        )
    }

    @Test
    fun loadCustomButtonClass_withLeadingIconSpacingOverload_keepsTheSignatureWithoutIt() {
        val parameterLists = loadCustomButtonParameterLists()

        assertTrue(
            hasSignatureWithoutOneParameter(parameterLists = parameterLists, removedType = Float::class.javaPrimitiveType),
            "CustomButton signatures: $parameterLists"
        )
    }

    private fun loadCustomButtonParameterLists(): List<List<Class<*>>> =
        Class.forName(CUSTOM_BUTTON_FILE_CLASS).declaredMethods
            .filter { method -> method.name.startsWith(CUSTOM_BUTTON_NAME_PREFIX) && Modifier.isPublic(method.modifiers) }
            .map { method -> method.parameterTypes.toList() }

    private fun hasSignatureWithoutOneParameter(parameterLists: List<List<Class<*>>>, removedType: Class<*>?): Boolean =
        parameterLists.any { newParameters ->
            parameterLists.any { oldParameters ->
                oldParameters.size == newParameters.size - 1 &&
                    newParameters.indices.any { index ->
                        newParameters[index] == removedType &&
                            newParameters.filterIndexed { otherIndex, _ -> otherIndex != index } == oldParameters
                    }
            }
        }

    private companion object {
        const val CUSTOM_BUTTON_FILE_CLASS = "core.presentation.component.CustomButtonKt"
        const val CUSTOM_BUTTON_NAME_PREFIX = "CustomButton-"
    }
}
