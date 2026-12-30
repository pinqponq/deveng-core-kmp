package core.util.file

import co.touchlab.kermit.Logger
import java.awt.Desktop
import java.io.File
import java.io.IOException

/**
 * Shows [file] in the system's file manager. Where the system cannot select a file, its folder is opened instead.
 * The desktop has no share sheet, so an app can use this to hand a saved file to the user.
 *
 * @param file A file that exists.
 * @return false when the file manager could not be opened.
 * @throws IllegalArgumentException when [file] does not exist.
 */
fun revealInFileManager(file: File): Boolean = revealInFileManager(
    file = file,
    fileManager = if (Desktop.isDesktopSupported()) AwtFileManager(desktop = Desktop.getDesktop()) else null
)

internal fun revealInFileManager(file: File, fileManager: FileManager?): Boolean {
    require(file.exists()) { "The file to show does not exist." }

    val isRevealed = try {
        when {
            fileManager == null -> false

            fileManager.isActionSupported(action = Desktop.Action.BROWSE_FILE_DIR) -> {
                fileManager.selectFile(file = file)
                true
            }

            fileManager.isActionSupported(action = Desktop.Action.OPEN) -> {
                fileManager.openDirectory(directory = file.absoluteFile.parentFile)
                true
            }

            else -> false
        }
    } catch (exception: IOException) {
        Logger.w(exception) { "Opening the file manager failed." }
        return false
    }

    if (!isRevealed) Logger.w { "This system has no file manager that can show a file." }
    return isRevealed
}

internal interface FileManager {
    fun isActionSupported(action: Desktop.Action): Boolean

    fun selectFile(file: File)

    fun openDirectory(directory: File)
}

private class AwtFileManager(private val desktop: Desktop) : FileManager {

    override fun isActionSupported(action: Desktop.Action): Boolean = desktop.isSupported(action)

    override fun selectFile(file: File) = desktop.browseFileDirectory(file)

    override fun openDirectory(directory: File) = desktop.open(directory)
}
