package core.domain.camera.controller

import core.domain.camera.analysis.FrameAnalysisOutputFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FrameAnalysisSettingsTest {
    @Test
    fun resolve_withOnlyAnImageAnalyzer_keepsTheCameraDefaults() {
        val settings = resolveFrameAnalysisSettings(requestedSettings = emptyList(), hasImageAnalyzer = true)

        assertEquals(FrameAnalysisSettings(), settings)
    }

    @Test
    fun resolve_withEqualFormats_usesThatFormat() {
        val settings = resolveFrameAnalysisSettings(requestedSettings = listOf(RGBA, RGBA), hasImageAnalyzer = false)

        assertEquals(RGBA.copy(isPreviewAspectRatioUsed = true), settings)
    }

    @Test
    fun resolve_withAFrameAnalyzerNextToAnImageAnalyzer_usesThePreviewAspectRatio() {
        val settings = resolveFrameAnalysisSettings(requestedSettings = listOf(FrameAnalysisSettings()), hasImageAnalyzer = true)

        assertEquals(FrameAnalysisSettings(isPreviewAspectRatioUsed = true), settings)
    }

    @Test
    fun resolve_withDifferentFormats_fails() {
        assertFailsWith<IllegalStateException> {
            resolveFrameAnalysisSettings(requestedSettings = listOf(RGBA, FrameAnalysisSettings()), hasImageAnalyzer = false)
        }
    }

    @Test
    fun resolve_withRgbaAndAnImageAnalyzer_fails() {
        assertFailsWith<IllegalStateException> {
            resolveFrameAnalysisSettings(requestedSettings = listOf(RGBA), hasImageAnalyzer = true)
        }
    }

    private companion object {
        val RGBA = FrameAnalysisSettings(outputImageFormat = FrameAnalysisOutputFormat.RGBA_8888)
    }
}
