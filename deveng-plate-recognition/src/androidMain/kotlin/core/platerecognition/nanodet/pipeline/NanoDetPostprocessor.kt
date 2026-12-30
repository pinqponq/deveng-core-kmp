package core.platerecognition.nanodet.pipeline

import core.platerecognition.nanodet.model.NanoDetModelContract
import core.platerecognition.nanodet.model.PlateBoundingBox
import core.platerecognition.nanodet.model.PlateDetectionResult
import java.nio.FloatBuffer
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

internal class NanoDetPostprocessor(
    private val inputWidth: Int,
    private val inputHeight: Int
) {
    private val priors = createCenterPriors()

    /** Returns the box with the highest confidence. The caller decides whether that confidence is enough. */
    fun decode(predictions: FloatBuffer): PlateDetectionResult? {
        val bestIndex = findBestPrediction(predictions) ?: return null
        val predictionOffset = bestIndex * NanoDetModelContract.OUTPUT_CHANNELS
        val prior = priors[bestIndex]
        val leftDistance = distributionToDistance(predictions, predictionOffset, side = 0) * prior.stride
        val topDistance = distributionToDistance(predictions, predictionOffset, side = 1) * prior.stride
        val rightDistance = distributionToDistance(predictions, predictionOffset, side = 2) * prior.stride
        val bottomDistance = distributionToDistance(predictions, predictionOffset, side = 3) * prior.stride

        return PlateDetectionResult(
            confidence = predictions.get(predictionOffset),
            boundingBox = PlateBoundingBox(
                left = max(0f, prior.x - leftDistance),
                top = max(0f, prior.y - topDistance),
                right = min(inputWidth - 1f, prior.x + rightDistance),
                bottom = min(inputHeight - 1f, prior.y + bottomDistance),
            ),
        )
    }

    private fun findBestPrediction(predictions: FloatBuffer): Int? {
        var bestIndex: Int? = null
        var bestConfidence = 0f
        for (index in priors.indices) {
            val confidence = predictions.get(index * NanoDetModelContract.OUTPUT_CHANNELS)
            if (confidence > bestConfidence) {
                bestIndex = index
                bestConfidence = confidence
            }
        }

        return bestIndex
    }

    private fun distributionToDistance(
        predictions: FloatBuffer,
        predictionOffset: Int,
        side: Int
    ): Float {
        val regressionChannelsPerSide = NanoDetModelContract.MAX_REGRESSION_DISTANCE + 1
        val offset = predictionOffset + 1 + side * regressionChannelsPerSide
        var maxChannelValue = predictions.get(offset)

        for (index in 1 until regressionChannelsPerSide) {
            maxChannelValue = max(maxChannelValue, predictions.get(offset + index))
        }

        var sum = 0.0
        var weightedSum = 0.0

        for (index in 0 until regressionChannelsPerSide) {
            val probability = exp((predictions.get(offset + index) - maxChannelValue).toDouble())
            sum += probability
            weightedSum += probability * index
        }

        return (weightedSum / sum).toFloat()
    }

    internal fun createCenterPriors(): List<CenterPrior> = buildList {
        NanoDetModelContract.strides.forEach { stride ->
            val featureWidth = ceil(inputWidth.toDouble() / stride).toInt()
            val featureHeight = ceil(inputHeight.toDouble() / stride).toInt()
            for (y in 0 until featureHeight) {
                for (x in 0 until featureWidth) {
                    add(
                        CenterPrior(
                            x = x * stride.toFloat(),
                            y = y * stride.toFloat(),
                            stride = stride.toFloat()
                        )
                    )
                }
            }
        }
    }

    internal data class CenterPrior(
        val x: Float,
        val y: Float,
        val stride: Float
    )
}
