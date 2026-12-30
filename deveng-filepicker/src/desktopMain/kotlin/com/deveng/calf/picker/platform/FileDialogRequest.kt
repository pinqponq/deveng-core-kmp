package com.deveng.calf.picker.platform

import java.io.File

internal data class FileDialogRequest(
    val mode: FileDialogMode,
    val title: String? = null,
    val initialDirectory: String? = null,
    val fileName: String? = null,
    val extensions: List<String> = emptyList(),
    val parentWindowHandle: Long = 0L,
) {
    fun accepts(file: File): Boolean =
        extensions.isEmpty() || extensions.any { extension -> file.extension.equals(other = extension, ignoreCase = true) }
}

internal enum class FileDialogMode { OPEN_FILE, OPEN_FILES, OPEN_DIRECTORY, SAVE }
