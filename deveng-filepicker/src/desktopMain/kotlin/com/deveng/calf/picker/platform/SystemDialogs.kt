package com.deveng.calf.picker.platform

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

private const val FIRST_HANDLE = 1L

/**
 * Opens the JVM's own file dialogs, for an app whose resources do not contain the native library.
 * A dialog is created first and shown later, so each request waits here under its handle.
 */
internal class SystemDialogs(
    private val fileChooser: SystemFileChooser = AwtFileChooser(),
) : NativeDialogs {
    private val requests = ConcurrentHashMap<Long, FileDialogRequest>()
    private val nextHandle = AtomicLong(FIRST_HANDLE)

    override fun init() = Unit

    override fun createFileDialog(
        title: String?,
        initialDirectory: String?,
        extensions: Array<String>?,
        multiple: Boolean,
        parentWindow: Long,
    ): Long = storeRequest(
        request = FileDialogRequest(
            mode = if (multiple) FileDialogMode.OPEN_FILES else FileDialogMode.OPEN_FILE,
            title = title,
            initialDirectory = initialDirectory,
            extensions = extensions.orEmpty().toList(),
            parentWindowHandle = parentWindow,
        )
    )

    override fun createDirectoryDialog(title: String?, initialDirectory: String?, parentWindow: Long): Long =
        storeRequest(
            request = FileDialogRequest(
                mode = FileDialogMode.OPEN_DIRECTORY,
                title = title,
                initialDirectory = initialDirectory,
                parentWindowHandle = parentWindow,
            )
        )

    override fun createSaveDialog(
        title: String?,
        initialDirectory: String?,
        defaultName: String?,
        extension: String?,
        parentWindow: Long,
    ): Long = storeRequest(
        request = FileDialogRequest(
            mode = FileDialogMode.SAVE,
            title = title,
            initialDirectory = initialDirectory,
            fileName = defaultName,
            parentWindowHandle = parentWindow,
        )
    )

    override fun showFileDialog(handle: Long): Array<String> =
        chooseFiles(handle = handle).map { file -> file.path }.toTypedArray()

    override fun showDirectoryDialog(handle: Long): String? = chooseFiles(handle = handle).firstOrNull()?.path

    override fun showSaveDialog(handle: Long): String? = chooseFiles(handle = handle).firstOrNull()?.path

    override fun destroyDialog(handle: Long) {
        requests.remove(handle)
    }

    private fun storeRequest(request: FileDialogRequest): Long =
        nextHandle.getAndIncrement().also { handle -> requests[handle] = request }

    private fun chooseFiles(handle: Long): List<File> {
        val request = requests[handle] ?: return emptyList()

        // The Windows system dialog ignores the name filter, so the chosen files are checked again.
        return fileChooser.chooseFiles(request = request).filter(request::accepts)
    }
}
