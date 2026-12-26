package core.videotrim.internal

import platform.AVFoundation.AVAsset
import platform.AVFoundation.AVMutableVideoComposition
import platform.AVFoundation.AVVideoColorPrimaries_ITU_R_709_2
import platform.AVFoundation.AVVideoTransferFunction_ITU_R_709_2
import platform.AVFoundation.AVVideoYCbCrMatrix_ITU_R_709_2
import platform.AVFoundation.setColorPrimaries
import platform.AVFoundation.setColorTransferFunction
import platform.AVFoundation.setColorYCbCrMatrix

/** Turns the picture upright and converts HDR colors to standard ones, which H.264 holds. */
internal fun AVAsset.createStandardColorComposition(): AVMutableVideoComposition =
    AVMutableVideoComposition.videoCompositionWithPropertiesOfAsset(this).apply {
        setColorPrimaries(AVVideoColorPrimaries_ITU_R_709_2)
        setColorTransferFunction(AVVideoTransferFunction_ITU_R_709_2)
        setColorYCbCrMatrix(AVVideoYCbCrMatrix_ITU_R_709_2)
    }
