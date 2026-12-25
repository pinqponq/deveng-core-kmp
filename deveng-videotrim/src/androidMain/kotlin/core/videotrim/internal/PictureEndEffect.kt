@file:OptIn(UnstableApi::class)

package core.videotrim.internal

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.GlObjectsProvider
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.PassthroughShaderProgram

/** Drops the pictures from [endMicros] on. */
internal class PictureEndEffect(private val endMicros: Long) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = PictureEndShaderProgram(endMicros)
}

private class PictureEndShaderProgram(private val endMicros: Long) : PassthroughShaderProgram() {
    override fun queueInputFrame(
        glObjectsProvider: GlObjectsProvider,
        inputTexture: GlTextureInfo,
        presentationTimeUs: Long,
    ) {
        if (presentationTimeUs < endMicros) {
            super.queueInputFrame(glObjectsProvider, inputTexture, presentationTimeUs)
        } else {
            inputListener.onInputFrameProcessed(inputTexture)
            inputListener.onReadyToAcceptInputFrame()
        }
    }
}
