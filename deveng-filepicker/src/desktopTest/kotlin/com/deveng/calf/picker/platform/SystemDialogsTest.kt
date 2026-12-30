package com.deveng.calf.picker.platform

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SystemDialogsTest {

    private val requests = mutableListOf<FileDialogRequest>()
    private var chosenFiles = emptyList<File>()
    private val dialogs = SystemDialogs(
        fileChooser = { request ->
            requests += request
            chosenFiles
        }
    )

    @Test
    fun showFileDialog_withMultipleSelection_returnsOnlyFilesWithAnAcceptedExtension() {
        chosenFiles = listOf(File("a.JPG"), File("b.mp4"), File("notes.txt"))
        val handle = createFileDialog(extensions = arrayOf("jpg", "mp4"), isMultiple = true)

        val paths = dialogs.showFileDialog(handle = handle)

        assertContentEquals(arrayOf("a.JPG", "b.mp4"), paths)
        assertEquals(FileDialogMode.OPEN_FILES, requests.single().mode)
    }

    @Test
    fun showFileDialog_withSingleSelection_asksForOneFileWithTheGivenSettings() {
        chosenFiles = listOf(File("ticket.pdf"))
        val handle = createFileDialog(extensions = arrayOf("pdf"), isMultiple = false)

        dialogs.showFileDialog(handle = handle)

        val expectedRequest = FileDialogRequest(
            mode = FileDialogMode.OPEN_FILE,
            title = TITLE,
            initialDirectory = DIRECTORY,
            extensions = listOf("pdf"),
            parentWindowHandle = PARENT_WINDOW_HANDLE,
        )
        assertEquals(expectedRequest, requests.single())
    }

    @Test
    fun showFileDialog_withoutExtensions_acceptsEveryFile() {
        chosenFiles = listOf(File("archive.unknown"))
        val handle = createFileDialog(extensions = null, isMultiple = false)

        assertContentEquals(arrayOf("archive.unknown"), dialogs.showFileDialog(handle = handle))
    }

    @Test
    fun showDirectoryDialog_whenAFolderIsChosen_returnsItsPath() {
        chosenFiles = listOf(File("photos"))
        val handle = dialogs.createDirectoryDialog(title = TITLE, initialDirectory = DIRECTORY, parentWindow = PARENT_WINDOW_HANDLE)

        assertEquals("photos", dialogs.showDirectoryDialog(handle = handle))
        assertEquals(FileDialogMode.OPEN_DIRECTORY, requests.single().mode)
    }

    @Test
    fun showSaveDialog_whenAFileIsChosen_offersTheDefaultNameAndReturnsThePath() {
        chosenFiles = listOf(File("renamed.pdf"))
        val handle = createSaveDialog()

        assertEquals("renamed.pdf", dialogs.showSaveDialog(handle = handle))
        assertEquals(FileDialogMode.SAVE, requests.single().mode)
        assertEquals("report.pdf", requests.single().fileName)
    }

    @Test
    fun showDialogs_whenTheUserCancels_returnNothing() {
        val fileHandle = createFileDialog(extensions = null, isMultiple = true)
        val saveHandle = createSaveDialog()

        assertContentEquals(emptyArray(), dialogs.showFileDialog(handle = fileHandle))
        assertNull(dialogs.showSaveDialog(handle = saveHandle))
    }

    @Test
    fun showFileDialog_afterTheDialogIsDestroyed_opensNoDialog() {
        chosenFiles = listOf(File("a.jpg"))
        val handle = createFileDialog(extensions = null, isMultiple = false)

        dialogs.destroyDialog(handle = handle)

        assertContentEquals(emptyArray(), dialogs.showFileDialog(handle = handle))
        assertEquals(emptyList(), requests)
    }

    private fun createFileDialog(extensions: Array<String>?, isMultiple: Boolean): Long = dialogs.createFileDialog(
        title = TITLE,
        initialDirectory = DIRECTORY,
        extensions = extensions,
        multiple = isMultiple,
        parentWindow = PARENT_WINDOW_HANDLE,
    )

    private fun createSaveDialog(): Long = dialogs.createSaveDialog(
        title = TITLE,
        initialDirectory = DIRECTORY,
        defaultName = "report.pdf",
        extension = "pdf",
        parentWindow = PARENT_WINDOW_HANDLE,
    )

    private companion object {
        const val PARENT_WINDOW_HANDLE = 42L
        const val TITLE = "Pick"
        const val DIRECTORY = "/home"
    }
}
