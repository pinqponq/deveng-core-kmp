package core.util.multiplatform

import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformMousePointerTest {

    @Test
    fun checkMousePointerHost_acrossPlatforms_isTrueOnlyOnWebAndDesktop() {
        val mousePointerHosts = Platform.entries.filter { platform -> platform.isMousePointerHost() }

        assertEquals(expected = setOf(Platform.WEB, Platform.DESKTOP), actual = mousePointerHosts.toSet())
    }
}
