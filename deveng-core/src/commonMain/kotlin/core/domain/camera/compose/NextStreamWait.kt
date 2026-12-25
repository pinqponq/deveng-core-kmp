package core.domain.camera.compose

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

private val NEXT_STREAM_TIMEOUT = 2.seconds

/**
 * Suspends until the stream of a newly bound camera starts. The flow holds whether the preview is streaming. The
 * stream of the old camera stops shortly after the new camera is bound, so a value of true at the start is the old one.
 * Returns after [NEXT_STREAM_TIMEOUT] also when the camera sends no new picture.
 */
internal suspend fun Flow<Boolean>.awaitNextStream() {
    withTimeoutOrNull(NEXT_STREAM_TIMEOUT) { dropWhile { isStreaming -> isStreaming }.first { isStreaming -> isStreaming } }
}
