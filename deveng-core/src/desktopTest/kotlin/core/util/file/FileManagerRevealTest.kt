package core.util.file

import java.awt.Desktop
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FileManagerRevealTest {

    private val temporaryDirectory = createTempDirectory(prefix = "file-manager-reveal").toFile().absoluteFile
    private val savedFile = File(temporaryDirectory, "picture.jpg").apply { createNewFile() }

    @AfterTest
    fun tearDown() {
        temporaryDirectory.deleteRecursively()
    }

    @Test
    fun revealFile_whenTheFileManagerCanSelectFiles_selectsTheFile() {
        val fileManager = FakeFileManager(supportedActions = setOf(Desktop.Action.BROWSE_FILE_DIR, Desktop.Action.OPEN))

        assertTrue(actual = revealInFileManager(file = savedFile, fileManager = fileManager))
        assertEquals(expected = listOf(savedFile), actual = fileManager.selectedFiles)
        assertTrue(actual = fileManager.openedDirectories.isEmpty())
    }

    @Test
    fun revealFile_whenFilesCannotBeSelected_opensTheFolder() {
        val fileManager = FakeFileManager(supportedActions = setOf(Desktop.Action.OPEN))

        assertTrue(actual = revealInFileManager(file = savedFile, fileManager = fileManager))
        assertEquals(expected = listOf(temporaryDirectory), actual = fileManager.openedDirectories)
    }

    @Test
    fun revealFile_whenNoActionIsSupported_returnsFalse() {
        assertFalse(
            actual = revealInFileManager(file = savedFile, fileManager = FakeFileManager(supportedActions = emptySet()))
        )
    }

    @Test
    fun revealFile_withoutFileManager_returnsFalse() {
        assertFalse(actual = revealInFileManager(file = savedFile, fileManager = null))
    }

    @Test
    fun revealFile_whenOpeningFails_returnsFalse() {
        val fileManager = FakeFileManager(
            supportedActions = setOf(Desktop.Action.OPEN),
            openingFailure = IOException("no file manager")
        )

        assertFalse(actual = revealInFileManager(file = savedFile, fileManager = fileManager))
    }

    @Test
    fun revealFile_whenTheFileIsMissing_throws() {
        savedFile.delete()

        assertFailsWith<IllegalArgumentException> { revealInFileManager(file = savedFile, fileManager = null) }
    }

    private class FakeFileManager(
        private val supportedActions: Set<Desktop.Action>,
        private val openingFailure: IOException? = null
    ) : FileManager {
        val selectedFiles = mutableListOf<File>()
        val openedDirectories = mutableListOf<File>()

        override fun isActionSupported(action: Desktop.Action): Boolean = action in supportedActions

        override fun selectFile(file: File) {
            selectedFiles += file
        }

        override fun openDirectory(directory: File) {
            openingFailure?.let { failure -> throw failure }
            openedDirectories += directory
        }
    }
}
