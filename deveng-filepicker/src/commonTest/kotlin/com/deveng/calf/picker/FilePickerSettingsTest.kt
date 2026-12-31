package com.deveng.calf.picker

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class FilePickerSettingsTest {

    @Test
    fun createDefaultSettings_withoutArguments_hasNoSizeLimitAndCompatibleImages() {
        val settings = defaultFilePickerSettings()

        assertNull(settings.title)
        assertNull(settings.initialDirectory)
        assertNull(settings.maxFileSizeBytes)
        assertEquals(ImageRepresentationMode.Compatible, settings.imageRepresentationMode)
    }

    @Test
    fun createSettings_withMaxFileSize_keepsTheLimit() {
        val settings = FilePickerSettings(maxFileSizeBytes = MAX_FILE_SIZE_BYTES)

        assertEquals(MAX_FILE_SIZE_BYTES, settings.maxFileSizeBytes)
    }

    @Test
    fun createSettings_withAllArguments_keepsEveryValue() {
        val settings = FilePickerSettings(
            title = TITLE,
            initialDirectory = INITIAL_DIRECTORY,
            imageRepresentationMode = ImageRepresentationMode.Current,
            maxFileSizeBytes = MAX_FILE_SIZE_BYTES,
        )

        assertEquals(TITLE, settings.title)
        assertEquals(INITIAL_DIRECTORY, settings.initialDirectory)
        assertEquals(ImageRepresentationMode.Current, settings.imageRepresentationMode)
        assertEquals(MAX_FILE_SIZE_BYTES, settings.maxFileSizeBytes)
    }

    @Test
    fun compareSettings_withSameValues_areEqual() {
        assertEquals(
            FilePickerSettings(title = TITLE, maxFileSizeBytes = MAX_FILE_SIZE_BYTES),
            FilePickerSettings(title = TITLE, maxFileSizeBytes = MAX_FILE_SIZE_BYTES),
        )
    }

    @Test
    fun compareSettings_withSameValues_haveSameHashCode() {
        assertEquals(
            FilePickerSettings(title = TITLE, maxFileSizeBytes = MAX_FILE_SIZE_BYTES).hashCode(),
            FilePickerSettings(title = TITLE, maxFileSizeBytes = MAX_FILE_SIZE_BYTES).hashCode(),
        )
    }

    @Test
    fun compareSettings_withOneDifferentValue_areNotEqual() {
        val base = FilePickerSettingsImpl(title = TITLE, initialDirectory = INITIAL_DIRECTORY, maxFileSizeBytes = MAX_FILE_SIZE_BYTES)

        assertNotEquals(base, base.copy(title = "Other"))
        assertNotEquals(base, base.copy(initialDirectory = "/other"))
        assertNotEquals(base, base.copy(imageRepresentationMode = ImageRepresentationMode.Current))
        assertNotEquals(base, base.copy(maxFileSizeBytes = 1L))
        assertNotEquals(base, base.copy(isFileOverLimitCopied = true))
        assertNotEquals(base.hashCode(), base.copy(isFileOverLimitCopied = true).hashCode())
        assertNotEquals(base.hashCode(), base.copy(title = "Other").hashCode())
        assertNotEquals(base.hashCode(), base.copy(initialDirectory = "/other").hashCode())
        assertNotEquals(base.hashCode(), base.copy(imageRepresentationMode = ImageRepresentationMode.Current).hashCode())
        assertNotEquals(base.hashCode(), base.copy(maxFileSizeBytes = 1L).hashCode())
    }

    @Test
    fun resolveCopyLimit_byDefault_isTheMaxFileSize() {
        val settings = FilePickerSettings(maxFileSizeBytes = MAX_FILE_SIZE_BYTES)

        assertFalse(settings.isFileOverLimitCopied)
        assertEquals(MAX_FILE_SIZE_BYTES, settings.sizeLimitForCopyBytes())
    }

    @Test
    fun resolveCopyLimit_whenFilesOverLimitAreCopied_isAbsent() {
        val settings = FilePickerSettings(maxFileSizeBytes = MAX_FILE_SIZE_BYTES, isFileOverLimitCopied = true)

        assertEquals(MAX_FILE_SIZE_BYTES, settings.maxFileSizeBytes)
        assertNull(settings.sizeLimitForCopyBytes())
    }

    private companion object {
        const val TITLE = "Pick a photo"
        const val INITIAL_DIRECTORY = "/pictures"
        const val MAX_FILE_SIZE_BYTES = 260L * 1024 * 1024
    }
}
