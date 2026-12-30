package core.util.file

import java.awt.Desktop
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FileManagerRevealTest {

    @Test
    fun revealFile_whenTheFileManagerCanSelectFiles_selectsTheFile() {
        val fileManager = FakeFileManager(supportedActions = setOf(Desktop.Action.BROWSE_FILE_DIR, Desktop.Action.OPEN))

        assertTrue(actual = revealInFileManager(file = FILE, fileManager = fileManager))
        assertEquals(expected = listOf(FILE), actual = fileManager.selectedFiles)
        assertTrue(actual = fileManager.openedDirectories.isEmpty())
    }

    @Test
    fun revealFile_whenFilesCannotBeSelected_opensTheFolder() {
        val fileManager = FakeFileManager(supportedActions = setOf(Desktop.Action.OPEN))

        assertTrue(actual = revealInFileManager(file = FILE, fileManager = fileManager))
        assertEquals(expected = listOf(FILE.absoluteFile.parentFile), actual = fileManager.openedDirectories)
    }

    @Test
    fun revealFile_whenNoActionIsSupported_returnsFalse() {
        assertFalse(
            actual = revealInFileManager(file = FILE, fileManager = FakeFileManager(supportedActions = emptySet()))
        )
    }

    @Test
    fun revealFile_withoutFileManager_returnsFalse() {
        assertFalse(actual = revealInFileManager(file = FILE, fileManager = null))
    }

    @Test
    fun revealFile_whenOpeningFails_returnsFalse() {
        val fileManager = FakeFileManager(
            supportedActions = setOf(Desktop.Action.OPEN),
            openingFailure = IOException("no file manager")
        )

        assertFalse(actual = revealInFileManager(file = FILE, fileManager = fileManager))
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

    private companion object {
        val FILE = File("exports", "picture.jpg")
    }
}
