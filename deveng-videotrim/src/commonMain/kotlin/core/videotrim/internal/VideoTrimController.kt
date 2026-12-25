package core.videotrim.internal

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import core.util.CustomLogger
import core.videotrim.VideoMetadata
import core.videotrim.VideoTrimLimits
import core.videotrim.VideoTrimRequest
import core.videotrim.VideoTrimResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val POSITION_INTERVAL_MILLIS = 33L

/** Holds what the trim screen shows, and drives the player and the trimmer. Used on the main thread only. */
@Stable
internal class VideoTrimController(
    private val sourcePath: String,
    private val limits: VideoTrimLimits,
    private val platform: VideoTrimPlatform,
    parentScope: CoroutineScope,
    private val onTrimmed: (VideoTrimResult.Success) -> Unit,
) {
    var uiState by mutableStateOf(VideoTrimUiState())
        private set

    var positionMillis by mutableLongStateOf(0)
        private set

    var player by mutableStateOf<VideoTrimPlayer?>(null)
        private set

    private val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))
    private var metadata: VideoMetadata? = null
    private var playbackJob: Job? = null
    private var previewJob: Job? = null
    private var pendingPreviewMillis: Long? = null
    private var trimJob: Job? = null
    private var isPlaybackResumedAfterDrag = false
    private var unmovedTimelineMillis = 0.0

    fun load() {
        if (!platform.trimmer.isSupported) {
            uiState = uiState.copy(phase = VideoTrimPhase.UNSUPPORTED)
            return
        }

        uiState = uiState.copy(phase = VideoTrimPhase.LOADING)
        scope.launch {
            try {
                startEditing(platform.trimmer.readMetadata(sourcePath))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                CustomLogger.log("The video to trim cannot be read: ${error.stackTraceToString()}")
                uiState = uiState.copy(phase = VideoTrimPhase.LOAD_FAILED)
            }
        }
    }

    fun togglePlayback() {
        if (uiState.isPlaying) {
            pause()
            return
        }

        val isAtSelectionEnd = positionMillis !in uiState.selection || positionMillis >= uiState.selection.endMillis
        playFrom(if (isAtSelectionEnd) uiState.selection.startMillis else positionMillis)
    }

    fun pause() {
        playbackJob?.cancel()
        player?.pause()
        uiState = uiState.copy(isPlaying = false)
    }

    fun playFromTimelineTap(timeMillis: Long) {
        if (isEditing() && timeMillis in uiState.selection) playFrom(timeMillis)
    }

    fun startHandleDrag() {
        isPlaybackResumedAfterDrag = uiState.isPlaying
        pause()
    }

    fun moveHandle(handle: VideoTrimHandle, timeMillis: Long) {
        if (!isEditing()) return

        val selection = when (handle) {
            VideoTrimHandle.START -> uiState.selection.withStart(timeMillis, limits.minDurationMillis)
            VideoTrimHandle.END -> uiState.selection.withEnd(timeMillis, limits.minDurationMillis, uiState.videoDurationMillis)
        }
        val handleMillis = if (handle == VideoTrimHandle.START) selection.startMillis else selection.endMillis
        if (selection != uiState.selection) {
            showSelection(selection)
            uiState = uiState.copy(window = uiState.window.movedToShow(handleMillis))
        }
        showPictureAt(handleMillis)
    }

    fun finishHandleDrag() {
        if (isPlaybackResumedAfterDrag) playFrom(uiState.selection.startMillis)
        isPlaybackResumedAfterDrag = false
    }

    fun zoomTimeline(zoom: Float, focusFraction: Float) {
        uiState = uiState.copy(window = uiState.window.zoomedBy(zoom, focusFraction, uiState.videoDurationMillis))
    }

    fun moveTimeline(fraction: Float) {
        // A slow drag moves less than a millisecond at a time, which has to add up.
        unmovedTimelineMillis += uiState.window.durationMillis * fraction.toDouble()
        val deltaMillis = unmovedTimelineMillis.toLong()
        unmovedTimelineMillis -= deltaMillis
        uiState = uiState.copy(window = uiState.window.movedBy(deltaMillis, uiState.videoDurationMillis))
    }

    fun trim() {
        if (!isEditing() || !uiState.isConfirmEnabled) return

        pause()
        uiState = uiState.copy(phase = VideoTrimPhase.TRIMMING, trimProgress = 0f, isTrimRetry = false, isTrimFailedErrorVisible = false)
        trimJob = scope.launch {
            val request = VideoTrimRequest(
                sourcePath = sourcePath,
                startMillis = uiState.selection.startMillis,
                endMillis = uiState.selection.endMillis,
                maxSizeBytes = limits.maxSizeBytes,
            )
            val result = platform.trimmer.trim(request) { progress, attempt ->
                uiState = uiState.copy(trimProgress = progress, isTrimRetry = attempt > 1)
            }
            when (result) {
                is VideoTrimResult.Success -> {
                    uiState = uiState.copy(phase = VideoTrimPhase.EDITING)
                    onTrimmed(result)
                }

                is VideoTrimResult.Failed -> {
                    CustomLogger.log("The video cannot be trimmed: ${result.error.stackTraceToString()}")
                    uiState = uiState.copy(phase = VideoTrimPhase.EDITING, isTrimFailedErrorVisible = true)
                }

                VideoTrimResult.Unsupported -> uiState = uiState.copy(phase = VideoTrimPhase.UNSUPPORTED)
            }
        }
    }

    fun cancelTrim() {
        trimJob?.cancel()
        uiState = uiState.copy(phase = VideoTrimPhase.EDITING)
    }

    fun release() {
        scope.cancel()
        player?.release()
        player = null
    }

    private fun isEditing(): Boolean = uiState.phase == VideoTrimPhase.EDITING

    private fun startEditing(videoMetadata: VideoMetadata) {
        val wholeVideo = VideoTimeRange(0, videoMetadata.durationMillis)
        metadata = videoMetadata
        player = platform.createPlayer(sourcePath, videoMetadata)
        uiState = uiState.copy(
            phase = VideoTrimPhase.EDITING,
            videoDurationMillis = videoMetadata.durationMillis,
            window = wholeVideo,
        )
        showSelection(wholeVideo.withEnd(longestAllowedMillis(videoMetadata), limits.minDurationMillis, videoMetadata.durationMillis))
        showPictureAt(0)
    }

    private fun longestAllowedMillis(videoMetadata: VideoMetadata): Long {
        val longestFittingMillis = limits.maxSizeBytes?.let { VideoEncodingPlanner.longestFittingDurationMillis(videoMetadata, it) }

        return listOfNotNull(videoMetadata.durationMillis, limits.maxDurationMillis, longestFittingMillis).min()
    }

    private fun showSelection(selection: VideoTimeRange) {
        val videoMetadata = metadata ?: return
        val estimatedSizeBytes =
            VideoEncodingPlanner.estimateSizeBytes(videoMetadata, selection.durationMillis, limits.maxSizeBytes)
        uiState = uiState.copy(
            selection = selection,
            estimatedSizeBytes = estimatedSizeBytes,
            isDurationLimitErrorVisible = limits.maxDurationMillis?.let { selection.durationMillis > it } ?: false,
            isSizeLimitErrorVisible = limits.maxSizeBytes?.let { estimatedSizeBytes > it } ?: false,
            isTrimFailedErrorVisible = false,
        )
    }

    private fun playFrom(timeMillis: Long) {
        val currentPlayer = player ?: return
        playbackJob?.cancel()
        previewJob?.cancel()
        pendingPreviewMillis = null
        positionMillis = timeMillis
        uiState = uiState.copy(isPlaying = true)
        playbackJob = scope.launch {
            currentPlayer.seekTo(timeMillis)
            uiState = uiState.copy(isPictureVisible = true)
            currentPlayer.play()
            followPlayback(currentPlayer)
        }
    }

    private suspend fun followPlayback(currentPlayer: VideoTrimPlayer) {
        while (true) {
            delay(POSITION_INTERVAL_MILLIS)
            val playedMillis = currentPlayer.positionMillis
            if (playedMillis >= uiState.selection.endMillis || currentPlayer.isAtVideoEnd) {
                positionMillis = uiState.selection.startMillis
                currentPlayer.seekTo(uiState.selection.startMillis)
                currentPlayer.play()
            } else {
                positionMillis = playedMillis
                if (currentPlayer.isPaused) pause()
            }
        }
    }

    /** Skips the times that a fast drag passes while the player is still busy with an earlier one. */
    private fun showPictureAt(timeMillis: Long) {
        val currentPlayer = player ?: return
        positionMillis = timeMillis
        pendingPreviewMillis = timeMillis
        if (previewJob?.isActive == true) return

        previewJob = scope.launch {
            while (true) {
                val nextMillis = pendingPreviewMillis ?: break
                pendingPreviewMillis = null
                currentPlayer.seekTo(nextMillis)
                uiState = uiState.copy(isPictureVisible = true)
            }
        }
    }
}
