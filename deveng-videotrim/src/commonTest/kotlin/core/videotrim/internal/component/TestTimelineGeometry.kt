package core.videotrim.internal.component

internal const val TEST_TIMELINE_WIDTH_PIXELS = 240

/** The handles are 20 px wide, which leaves 200 px for the 200 seconds of the video: one second is one pixel. */
internal fun testTimelineGeometry() =
    VideoTimelineGeometry(widthPixels = TEST_TIMELINE_WIDTH_PIXELS.toFloat(), handleWidthPixels = 20f)
