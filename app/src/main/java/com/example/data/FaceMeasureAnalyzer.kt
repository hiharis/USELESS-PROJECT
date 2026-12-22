package com.example.data

import android.graphics.PointF
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlin.math.abs

/**
 * Bundled ML Kit Face Detection analyzer for CameraX.
 * Extracts only the four normalized geometric measurements passed to Python mood.py.
 */
class FaceMeasureAnalyzer(
    private val onResult: (FaceMeasurements?) -> Unit,
) : ImageAnalysis.Analyzer {

    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setMinFaceSize(0.2f)
            .build()
    )

    @Volatile
    private var closed = false

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (closed || mediaImage == null) {
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        detector.process(inputImage)
            .addOnSuccessListener { faces ->
                if (!closed) {
                    val primaryFace = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                    val measurements = primaryFace?.let(::extractMeasurements)
                    onResult(measurements)
                }
            }
            .addOnFailureListener {
                if (!closed) onResult(null)
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    fun close() {
        closed = true
        detector.close()
    }

    /**
     * Computes:
     *  - smile: ML Kit smilingProbability (0..1)
     *  - mouthCornerHeight: (mouthCenterY - mouthCornersAvgY) / faceWidth (positive when smiling)
     *  - eyebrowHeight: (eyesAvgY - browsAvgY) / faceWidth (smaller when frowning/angry)
     *  - eyebrowGap: horizontal gap between inner brow ends / faceWidth (smaller when furrowed)
     */
    private fun extractMeasurements(face: Face): FaceMeasurements? {
        val smile = face.smilingProbability ?: return null

        val faceContour = face.getContour(FaceContour.FACE)?.points
        val faceWidth = if (!faceContour.isNullOrEmpty()) {
            (faceContour.maxOf { it.x } - faceContour.minOf { it.x }).takeIf { it > 1f }
        } else {
            face.boundingBox.width().toFloat().takeIf { it > 1f }
        } ?: return null

        val upperLipTop = face.getContour(FaceContour.UPPER_LIP_TOP)?.points.orEmpty()
        val lowerLipBottom = face.getContour(FaceContour.LOWER_LIP_BOTTOM)?.points.orEmpty()
        val upperLipBottom = face.getContour(FaceContour.UPPER_LIP_BOTTOM)?.points.orEmpty()
        val lowerLipTop = face.getContour(FaceContour.LOWER_LIP_TOP)?.points.orEmpty()

        val leftEye = face.getContour(FaceContour.LEFT_EYE)?.points.orEmpty()
        val rightEye = face.getContour(FaceContour.RIGHT_EYE)?.points.orEmpty()
        val leftBrow = face.getContour(FaceContour.LEFT_EYEBROW_TOP)?.points.orEmpty()
        val rightBrow = face.getContour(FaceContour.RIGHT_EYEBROW_TOP)?.points.orEmpty()

        if (upperLipTop.isEmpty() || lowerLipBottom.isEmpty() ||
            leftEye.isEmpty() || rightEye.isEmpty() ||
            leftBrow.isEmpty() || rightBrow.isEmpty()
        ) {
            return null
        }

        // Outer mouth corners (independent of contour point ordering)
        val allMouthOuter = upperLipTop + lowerLipBottom
        val leftCorner = allMouthOuter.minByOrNull { it.x } ?: return null
        val rightCorner = allMouthOuter.maxByOrNull { it.x } ?: return null
        val cornerAvgY = (leftCorner.y + rightCorner.y) / 2f

        // Center of mouth along the inner lip seam
        val centerCandidates = (upperLipBottom + lowerLipTop).ifEmpty { allMouthOuter }
        val mouthMidX = (leftCorner.x + rightCorner.x) / 2f
        val mouthHalfSpan = ((rightCorner.x - leftCorner.x) * 0.2f).coerceAtLeast(1f)
        val centerPoints = centerCandidates.filter { abs(it.x - mouthMidX) <= mouthHalfSpan }
            .ifEmpty { centerCandidates }
        val mouthCenterY = centerPoints.avgY()

        // Image Y increases downward, so positive means corners lifted above mouth center
        val mouthCornerHeight = (mouthCenterY - cornerAvgY) / faceWidth

        val eyeY = (leftEye.avgY() + rightEye.avgY()) / 2f
        val browY = (leftBrow.avgY() + rightBrow.avgY()) / 2f
        val eyebrowHeight = (eyeY - browY) / faceWidth

        // Inner gap between the two eyebrows
        val leftBrowCenterX = leftBrow.avgX()
        val rightBrowCenterX = rightBrow.avgX()
        val eyebrowGapPx = if (leftBrowCenterX < rightBrowCenterX) {
            rightBrow.minOf { it.x } - leftBrow.maxOf { it.x }
        } else {
            leftBrow.minOf { it.x } - rightBrow.maxOf { it.x }
        }
        val eyebrowGap = abs(eyebrowGapPx) / faceWidth

        return FaceMeasurements(
            smile = smile,
            mouthCornerHeight = mouthCornerHeight,
            eyebrowHeight = eyebrowHeight,
            eyebrowGap = eyebrowGap,
        )
    }

    private fun List<PointF>.avgX(): Float = sumOf { it.x.toDouble() }.toFloat() / size
    private fun List<PointF>.avgY(): Float = sumOf { it.y.toDouble() }.toFloat() / size
}
