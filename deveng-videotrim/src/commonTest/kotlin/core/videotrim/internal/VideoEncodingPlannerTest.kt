package core.videotrim.internal

import core.videotrim.fake.testVideoMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoEncodingPlannerTest {
    @Test
    fun createPlan_withoutSizeLimit_keepsPictureSizeAndSourceBitrate() {
        val plan = VideoEncodingPlanner.createPlan(testVideoMetadata(), TEN_SECONDS, maxSizeBytes = null)

        assertEquals(
            VideoEncodingPlan(
                widthPixels = 1920,
                heightPixels = 1080,
                videoBitrate = 8_000_000,
                audioBitrate = 128_000,
                estimatedSizeBytes = 10_160_000,
                estimatedAudioSizeBytes = 160_000,
                isBitrateStrict = false,
            ),
            plan,
        )
    }

    @Test
    fun createPlan_withUnknownOrVeryHighSourceBitrate_usesTheHighestUsefulBitrate() {
        val highestUsefulBitrate = 9_331_200

        listOf(null, 100_000_000L).forEach { sourceBitrate ->
            val metadata = testVideoMetadata(videoBitrate = sourceBitrate)
            val plan = VideoEncodingPlanner.createPlan(metadata, TEN_SECONDS, maxSizeBytes = null)

            assertEquals(highestUsefulBitrate, plan?.videoBitrate)
        }
    }

    @Test
    fun createPlan_withoutSound_leavesNoRoomForAudio() {
        val plan = VideoEncodingPlanner.createPlan(testVideoMetadata(hasAudio = false), TEN_SECONDS, maxSizeBytes = null)

        assertNull(plan?.audioBitrate)
        assertEquals(10_000_000, plan?.estimatedSizeBytes)
    }

    @Test
    fun createPlan_withTightSizeLimit_lowersTheBitrateBeforeThePictureSize() {
        val plan = assertNotNull(VideoEncodingPlanner.createPlan(testVideoMetadata(), TEN_SECONDS, maxSizeBytes = 5_000_000))

        assertEquals(3_552_000, plan.videoBitrate)
        assertEquals(1920 to 1080, plan.widthPixels to plan.heightPixels)
        assertEquals(4_600_000, plan.estimatedSizeBytes)
        assertTrue(plan.isBitrateStrict)
    }

    @Test
    fun createPlan_forSourceWithLowBitrate_isStrictOnlyWhenAHighBitrateWouldNotFit() {
        val metadata = testVideoMetadata(videoBitrate = 1_000_000)

        listOf(2_000_000L to true, 20_000_000L to false).forEach { (maxSizeBytes, isStrict) ->
            val plan = assertNotNull(VideoEncodingPlanner.createPlan(metadata, TEN_SECONDS, maxSizeBytes))

            assertEquals(1_000_000, plan.videoBitrate)
            assertEquals(isStrict, plan.isBitrateStrict)
        }
    }

    @Test
    fun createPlan_forARetry_isAlwaysStrict() {
        val plan = VideoEncodingPlanner.createPlan(testVideoMetadata(), TEN_SECONDS, maxSizeBytes = 100_000_000, retryVideoBitrate = 9_000_000)

        assertEquals(true, plan?.isBitrateStrict)
    }

    @Test
    fun createPlan_withTighterSizeLimit_shrinksThePicture() {
        val plan = VideoEncodingPlanner.createPlan(testVideoMetadata(), TEN_SECONDS, maxSizeBytes = 2_000_000)

        assertEquals(1280 to 720, plan?.widthPixels to plan?.heightPixels)
        assertEquals(1_344_000, plan?.videoBitrate)
    }

    @Test
    fun createPlan_forPortraitVideo_shrinksTheShortSide() {
        val metadata = testVideoMetadata(widthPixels = 1080, heightPixels = 1920)
        val plan = VideoEncodingPlanner.createPlan(metadata, TEN_SECONDS, maxSizeBytes = 1_000_000)

        assertEquals(480 to 854, plan?.widthPixels to plan?.heightPixels)
    }

    @Test
    fun createPlan_forOddPictureSize_returnsEvenSides() {
        val metadata = testVideoMetadata(widthPixels = 641, heightPixels = 361)
        val plan = VideoEncodingPlanner.createPlan(metadata, TEN_SECONDS, maxSizeBytes = null)

        assertEquals(642 to 362, plan?.widthPixels to plan?.heightPixels)
    }

    @Test
    fun createPlan_whenNothingFits_returnsNull() {
        assertNull(VideoEncodingPlanner.createPlan(testVideoMetadata(), TEN_SECONDS, maxSizeBytes = 500_000))
    }

    @Test
    fun createPlan_forSourceWithFewBits_keepsThePictureSize() {
        val metadata = testVideoMetadata(videoBitrate = 500_000)
        val plan = VideoEncodingPlanner.createPlan(metadata, TEN_SECONDS, maxSizeBytes = null)

        assertEquals(1920 to 1080, plan?.widthPixels to plan?.heightPixels)
        assertEquals(500_000, plan?.videoBitrate)
    }

    @Test
    fun createPlan_forAnotherAttempt_acceptsLowerQualityWithASmallerPicture() {
        val plan = VideoEncodingPlanner.createPlan(testVideoMetadata(), TEN_SECONDS, 2_000_000, retryVideoBitrate = 50_000)

        assertEquals(426 to 240, plan?.widthPixels to plan?.heightPixels)
        assertEquals(50_000, plan?.videoBitrate)
        assertNull(VideoEncodingPlanner.createPlan(testVideoMetadata(), TEN_SECONDS, 2_000_000, retryVideoBitrate = 0))
    }

    @Test
    fun estimateSize_whenThePartFits_isTheSizeOfThePlan() {
        assertEquals(4_600_000, VideoEncodingPlanner.estimateSizeBytes(testVideoMetadata(), TEN_SECONDS, maxSizeBytes = 5_000_000))
    }

    @Test
    fun estimateSize_whenNothingFits_isAboveTheLimit() {
        val estimatedSizeBytes = VideoEncodingPlanner.estimateSizeBytes(testVideoMetadata(), TEN_SECONDS, maxSizeBytes = 500_000)

        assertEquals(549_566, estimatedSizeBytes)
    }

    @Test
    fun longestFittingDuration_isTheLastOneThatHasAPlan() {
        val metadata = testVideoMetadata()
        val longestMillis = VideoEncodingPlanner.longestFittingDurationMillis(metadata, maxSizeBytes = 5_000_000)

        assertTrue(longestMillis > TEN_SECONDS)
        assertNotNull(VideoEncodingPlanner.createPlan(metadata, longestMillis, maxSizeBytes = 5_000_000))
        assertNull(VideoEncodingPlanner.createPlan(metadata, longestMillis + 10, maxSizeBytes = 5_000_000))
    }

    private companion object {
        const val TEN_SECONDS = 10_000L
    }
}
