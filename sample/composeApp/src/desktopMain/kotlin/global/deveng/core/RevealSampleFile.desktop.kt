package global.deveng.core

import core.util.file.revealInFileManager
import java.io.File

internal actual val revealSampleFile: (() -> Boolean)? = {
    val sampleFile = File(System.getProperty("java.io.tmpdir"), "deveng-core-sample.txt")
    sampleFile.writeText(text = "Written by the deveng-core sample app.")
    revealInFileManager(file = sampleFile)
}
