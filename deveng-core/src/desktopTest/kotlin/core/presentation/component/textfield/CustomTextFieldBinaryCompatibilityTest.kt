package core.presentation.component.textfield

import kotlin.test.Test
import kotlin.test.assertTrue

class CustomTextFieldBinaryCompatibilityTest {
    @Test
    fun loadCustomTextFieldClass_withIsErrorSpaceReservedOverload_keepsThe1_7_136Method() {
        val customTextFieldClass = Class.forName("core.presentation.component.textfield.CustomTextFieldKt")
        val methodNames = customTextFieldClass.methods.map { method -> method.name }

        assertTrue(CUSTOM_TEXT_FIELD_METHOD_IN_1_7_136 in methodNames, "Methods found: $methodNames")
    }

    private companion object {
        // The JVM name of CustomTextField in the published 1.7.136 jar; Dp parameters make the compiler add the suffix.
        const val CUSTOM_TEXT_FIELD_METHOD_IN_1_7_136 = "CustomTextField-ZUfsbnI"
    }
}
