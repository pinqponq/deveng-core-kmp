package global.deveng.core

import com.deveng.calf.io.KmpFile

actual fun KmpFile.toPickedVideoPath(): String = uri.toString()
