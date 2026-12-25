package global.deveng.core

import com.deveng.calf.io.KmpFile
import com.deveng.calf.io.getPath

actual fun KmpFile.toPickedVideoPath(): String = getPath().orEmpty()
