package com.deveng.calf.picker.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DialogSelectionTest {

    @Test
    fun selectDialogs_withoutTheNativeLibrary_usesTheSystemDialogs() {
        assertIs<SystemDialogs>(selectDialogs(isNativeLibraryPackaged = false))
    }

    @Test
    fun selectDialogs_withTheNativeLibrary_usesTheNativeDialogs() {
        assertSame(JniNativeDialogs, selectDialogs(isNativeLibraryPackaged = true))
    }

    @Test
    fun resolveNativeLibraryResourcePath_acrossSystems_namesTheLibraryOfEachSystem() {
        assertEquals(
            "native/macos-arm64/libcalf_filepicker_native.dylib",
            resolveNativeLibraryResourcePath(osName = "Mac OS X", osArch = "aarch64")
        )
        assertEquals(
            "native/windows-x64/calf_filepicker_native.dll",
            resolveNativeLibraryResourcePath(osName = "Windows 11", osArch = "amd64")
        )
        assertEquals(
            "native/linux-x64/libcalf_filepicker_native.so",
            resolveNativeLibraryResourcePath(osName = "Linux", osArch = "x86_64")
        )
    }

    @Test
    fun resolveNativeLibraryResourcePath_onAnUnknownSystem_returnsNull() {
        assertNull(resolveNativeLibraryResourcePath(osName = "Plan 9", osArch = "amd64"))
        assertNull(resolveNativeLibraryResourcePath(osName = "Linux", osArch = "riscv64"))
    }

    @Test
    fun isNativeLibraryPackaged_withExistingResource_returnsTrue() {
        val existingResource = DialogSelectionTest::class.java.name.replace('.', '/') + ".class"

        assertTrue(isNativeLibraryPackaged(resourcePath = existingResource))
    }

    @Test
    fun isNativeLibraryPackaged_withMissingResource_returnsFalse() {
        assertFalse(isNativeLibraryPackaged(resourcePath = "native/missing/library.so"))
    }

    @Test
    fun isNativeLibraryPackaged_onAnUnknownSystem_returnsFalse() {
        assertFalse(isNativeLibraryPackaged(resourcePath = null))
    }
}
