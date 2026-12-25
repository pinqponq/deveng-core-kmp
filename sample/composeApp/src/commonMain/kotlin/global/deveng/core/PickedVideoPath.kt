package global.deveng.core

import com.deveng.calf.io.KmpFile

/** Address of the picked file that stays readable after the picker closed. */
expect fun KmpFile.toPickedVideoPath(): String
