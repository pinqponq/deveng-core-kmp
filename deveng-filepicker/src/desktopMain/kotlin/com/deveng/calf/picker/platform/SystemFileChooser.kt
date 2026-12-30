package com.deveng.calf.picker.platform

import androidx.compose.ui.awt.ComposeWindow
import java.awt.Dialog
import java.awt.FileDialog
import java.awt.Frame
import java.awt.KeyboardFocusManager
import java.awt.Window
import java.io.File
import java.io.FilenameFilter
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

internal fun interface SystemFileChooser {
    /** Waits until the user closes the dialog. Returns no file when the user cancels. */
    fun chooseFiles(request: FileDialogRequest): List<File>
}

internal class AwtFileChooser : SystemFileChooser {
    override fun chooseFiles(request: FileDialogRequest): List<File> {
        var chosenFiles = emptyList<File>()
        SwingUtilities.invokeAndWait {
            val parentWindow = findParentWindow(handle = request.parentWindowHandle)
            chosenFiles = if (request.mode == FileDialogMode.OPEN_DIRECTORY) {
                chooseDirectory(request = request, parentWindow = parentWindow)
            } else {
                chooseWithFileDialog(request = request, parentWindow = parentWindow)
            }
        }

        return chosenFiles
    }

    private fun findParentWindow(handle: Long): Window? =
        Window.getWindows().firstOrNull { window -> window is ComposeWindow && window.windowHandle == handle }
            ?: KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow

    private fun chooseWithFileDialog(request: FileDialogRequest, parentWindow: Window?): List<File> {
        val dialogMode = if (request.mode == FileDialogMode.SAVE) FileDialog.SAVE else FileDialog.LOAD
        val title = request.title.orEmpty()
        val dialog = if (parentWindow is Dialog) {
            FileDialog(parentWindow, title, dialogMode)
        } else {
            FileDialog(parentWindow as? Frame, title, dialogMode)
        }
        dialog.apply {
            directory = request.initialDirectory
            file = request.fileName
            isMultipleMode = request.mode == FileDialogMode.OPEN_FILES
            filenameFilter = FilenameFilter { directory, name -> request.accepts(file = File(directory, name)) }
        }

        dialog.isVisible = true
        return dialog.files.toList().also { dialog.dispose() }
    }

    private fun chooseDirectory(request: FileDialogRequest, parentWindow: Window?): List<File> {
        val chooser = JFileChooser(request.initialDirectory).apply {
            dialogTitle = request.title
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        }

        val isDirectoryChosen = chooser.showOpenDialog(parentWindow) == JFileChooser.APPROVE_OPTION
        return if (isDirectoryChosen) listOf(chooser.selectedFile) else emptyList()
    }
}
