package com.apqarinom.quantitativedigitalsensor.cv

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.util.Locale
import kotlin.math.roundToInt

data class AnalysisResult(
    val croppedRoiBitmap: Bitmap,
    val hexCode: String,
    val hueDegrees: Double,
    val saturationPct: Double,
    val valuePct: Double,
    val snappedRect: Rect
)

data class ObjectSnapResult(
    val transparentCutoutBitmap: Bitmap,
    val hexCode: String,
    val hueDegrees: Double,
    val saturationPct: Double,
    val valuePct: Double,
    val snappedContourPoints: List<Offset>,
    val boundingRect: Rect
)

object OpenCvProcessor {
    private const val TAG = "OpenCvProcessor"
    private var isInitialized = false

    fun initOpenCV(): Boolean {
        if (isInitialized) return true
        isInitialized = try {
            if (OpenCVLoader.initLocal()) {
                Log.d(TAG, "OpenCV initialized successfully via initLocal()")
                true
            } else {
                Log.e(TAG, "OpenCV initialization failed")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "OpenCVLoader exception", e)
            false
        }
        return isInitialized
    }

    /**
     * Post-Capture Freehand Object Snapping (Snap-to-Edge Segmentation):
     * Takes the user's freehand gesture, detects object edges using Canny edge detection,
     * fits the outer object contour, crops strictly inside the object mask, applies Gray World
     * white balance, and extracts exact average HSV and HEX metrics.
     */
    fun snapAndAnalyzeObject(
        fullBitmap: Bitmap,
        touchPoints: List<Offset>
    ): ObjectSnapResult? {
        initOpenCV()

        if (touchPoints.size < 3) return null

        return try {
            val bitmapWidth = fullBitmap.width
            val bitmapHeight = fullBitmap.height

            val minX = touchPoints.minOf { it.x }.coerceIn(0f, bitmapWidth.toFloat())
            val minY = touchPoints.minOf { it.y }.coerceIn(0f, bitmapHeight.toFloat())
            val maxX = touchPoints.maxOf { it.x }.coerceIn(0f, bitmapWidth.toFloat())
            val maxY = touchPoints.maxOf { it.y }.coerceIn(0f, bitmapHeight.toFloat())

            val cropLeft = minX.roundToInt().coerceIn(0, bitmapWidth - 1)
            val cropTop = minY.roundToInt().coerceIn(0, bitmapHeight - 1)
            val cropWidth = (maxX - minX).roundToInt().coerceIn(1, bitmapWidth - cropLeft)
            val cropHeight = (maxY - minY).roundToInt().coerceIn(1, bitmapHeight - cropTop)

            val croppedBitmap = Bitmap.createBitmap(fullBitmap, cropLeft, cropTop, cropWidth, cropHeight)

            val croppedRgbMat = Mat()
            org.opencv.android.Utils.bitmapToMat(croppedBitmap, croppedRgbMat)

            if (croppedRgbMat.channels() == 4) {
                Imgproc.cvtColor(croppedRgbMat, croppedRgbMat, Imgproc.COLOR_RGBA2RGB)
            }

            // 1. Convert user's touch points to cropped local coordinates
            val localPoints = touchPoints.map {
                Point((it.x - cropLeft).toDouble(), (it.y - cropTop).toDouble())
            }
            val localMatOfPoint = MatOfPoint().apply { fromList(localPoints) }

            val userDrawingMask = Mat.zeros(cropHeight, cropWidth, CvType.CV_8UC1)
            Imgproc.fillPoly(userDrawingMask, listOf(localMatOfPoint), Scalar(255.0))

            // 2. Canny Edge Detection within the drawn region
            val grayMat = Mat()
            Imgproc.cvtColor(croppedRgbMat, grayMat, Imgproc.COLOR_RGB2GRAY)

            val blurMat = Mat()
            Imgproc.GaussianBlur(grayMat, blurMat, Size(5.0, 5.0), 0.0)

            val edgesMat = Mat()
            Imgproc.Canny(blurMat, edgesMat, 40.0, 120.0)

            val maskedEdges = Mat()
            Core.bitwise_and(edgesMat, userDrawingMask, maskedEdges)

            // 3. Find Object Edge Contours
            val contours = ArrayList<MatOfPoint>()
            val hierarchy = Mat()
            Imgproc.findContours(maskedEdges, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

            var bestContour: MatOfPoint? = null
            var maxArea = 0.0

            for (contour in contours) {
                val area = Imgproc.contourArea(contour)
                if (area > maxArea) {
                    maxArea = area
                    bestContour = contour
                }
            }

            // Fallback to user drawing polygon if Canny detected no outer edge
            val objectContour = bestContour ?: localMatOfPoint

            // Smooth contour with approxPolyDP
            val contour2f = MatOfPoint2f(*objectContour.toArray())
            val approx2f = MatOfPoint2f()
            val arcLength = Imgproc.arcLength(contour2f, true)
            Imgproc.approxPolyDP(contour2f, approx2f, 0.012 * arcLength, true)

            val smoothedContour = MatOfPoint(*approx2f.toArray())

            // Convert contour points back to full image view space
            val snappedPointsInFullImage = smoothedContour.toArray().map {
                Offset((it.x + cropLeft).toFloat(), (it.y + cropTop).toFloat())
            }

            // 4. Create Filled Object Mask
            val objectMask = Mat.zeros(cropHeight, cropWidth, CvType.CV_8UC1)
            Imgproc.drawContours(objectMask, listOf(smoothedContour), -1, Scalar(255.0), -1)

            // 5. Apply Gray World White Balance on object pixels
            val normalizedRgbMat = applyGrayWorldWhiteBalance(croppedRgbMat)

            // 6. Calculate Average RGB & HEX for object pixels
            val meanRgb = Core.mean(normalizedRgbMat, objectMask)
            val avgR = meanRgb.`val`[0].coerceIn(0.0, 255.0).roundToInt()
            val avgG = meanRgb.`val`[1].coerceIn(0.0, 255.0).roundToInt()
            val avgB = meanRgb.`val`[2].coerceIn(0.0, 255.0).roundToInt()

            val hexCode = String.format(Locale.US, "#%02X%02X%02X", avgR, avgG, avgB)

            // 7. Calculate Average HSV metrics for object pixels
            val hsvMat = Mat()
            Imgproc.cvtColor(normalizedRgbMat, hsvMat, Imgproc.COLOR_RGB2HSV)

            val meanHsv = Core.mean(hsvMat, objectMask)
            val hueDegrees = (meanHsv.`val`[0] * 2.0).coerceIn(0.0, 360.0)
            val saturationPct = (meanHsv.`val`[1] / 255.0 * 100.0).coerceIn(0.0, 100.0)
            val valuePct = (meanHsv.`val`[2] / 255.0 * 100.0).coerceIn(0.0, 100.0)

            // 8. Generate Transparent Cutout Bitmap (ARGB_8888)
            val rgbaCutoutMat = Mat.zeros(cropHeight, cropWidth, CvType.CV_8UC4)
            val rgbaNormalized = Mat()
            Imgproc.cvtColor(normalizedRgbMat, rgbaNormalized, Imgproc.COLOR_RGB2RGBA)

            // Copy RGB pixels onto transparent background using objectMask
            rgbaNormalized.copyTo(rgbaCutoutMat, objectMask)

            val transparentBitmap = Bitmap.createBitmap(cropWidth, cropHeight, Bitmap.Config.ARGB_8888)
            org.opencv.android.Utils.matToBitmap(rgbaCutoutMat, transparentBitmap)

            // Release mats
            croppedRgbMat.release()
            localMatOfPoint.release()
            userDrawingMask.release()
            grayMat.release()
            blurMat.release()
            edgesMat.release()
            maskedEdges.release()
            hierarchy.release()
            contour2f.release()
            approx2f.release()
            objectMask.release()
            normalizedRgbMat.release()
            hsvMat.release()
            rgbaNormalized.release()
            rgbaCutoutMat.release()

            ObjectSnapResult(
                transparentCutoutBitmap = transparentBitmap,
                hexCode = hexCode,
                hueDegrees = hueDegrees,
                saturationPct = saturationPct,
                valuePct = valuePct,
                snappedContourPoints = snappedPointsInFullImage,
                boundingRect = Rect(minX, minY, maxX, maxY)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in Snap-to-Edge object segmentation", e)
            null
        }
    }

    /**
     * Converts a freehand drawing path (List<Offset>) into a binary mask and uses
     * OpenCV Imgproc.findContours and boundingRect to snap the rough gesture to a tight ROI rect.
     */
    fun snapContourToRoi(
        drawingPoints: List<Offset>,
        viewWidth: Float,
        viewHeight: Float
    ): Rect {
        if (drawingPoints.size < 3 || viewWidth <= 0f || viewHeight <= 0f) {
            val size = minOf(viewWidth, viewHeight) * 0.5f
            val left = (viewWidth - size) / 2f
            val top = (viewHeight - size) / 2f
            return Rect(left, top, left + size, top + size)
        }

        return try {
            val mask = Mat.zeros(viewHeight.roundToInt(), viewWidth.roundToInt(), CvType.CV_8UC1)
            val cvPoints = drawingPoints.map { Point(it.x.toDouble(), it.y.toDouble()) }
            val matOfPoint = MatOfPoint().apply { fromList(cvPoints) }

            Imgproc.fillPoly(mask, listOf(matOfPoint), Scalar(255.0))

            val contours = ArrayList<MatOfPoint>()
            val hierarchy = Mat()
            Imgproc.findContours(mask, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

            var boundingRect: Rect? = null
            var maxArea = 0.0

            for (contour in contours) {
                val area = Imgproc.contourArea(contour)
                if (area > maxArea) {
                    maxArea = area
                    val cvRect = Imgproc.boundingRect(contour)
                    boundingRect = Rect(
                        left = cvRect.x.toFloat(),
                        top = cvRect.y.toFloat(),
                        right = (cvRect.x + cvRect.width).toFloat(),
                        bottom = (cvRect.y + cvRect.height).toFloat()
                    )
                }
            }

            matOfPoint.release()
            mask.release()
            hierarchy.release()

            boundingRect ?: computeBoundingBoxFallback(drawingPoints, viewWidth, viewHeight)
        } catch (e: Exception) {
            Log.e(TAG, "Error in contour snapping", e)
            computeBoundingBoxFallback(drawingPoints, viewWidth, viewHeight)
        }
    }

    private fun computeBoundingBoxFallback(
        points: List<Offset>,
        viewWidth: Float,
        viewHeight: Float
    ): Rect {
        val minX = points.minOf { it.x }.coerceIn(0f, viewWidth)
        val minY = points.minOf { it.y }.coerceIn(0f, viewHeight)
        val maxX = points.maxOf { it.x }.coerceIn(0f, viewWidth)
        val maxY = points.maxOf { it.y }.coerceIn(0f, viewHeight)
        return Rect(minX, minY, maxX, maxY)
    }

    /**
     * Applies Gray World White Balance (Color Normalization) to an OpenCV Mat.
     * Reduces bias caused by ambient lighting (yellowish/bluish room tint).
     */
    fun applyGrayWorldWhiteBalance(srcRgbMat: Mat): Mat {
        val dstMat = Mat()
        srcRgbMat.copyTo(dstMat)

        val channels = ArrayList<Mat>()
        Core.split(dstMat, channels)

        if (channels.size >= 3) {
            val meanR = Core.mean(channels[0]).`val`[0]
            val meanG = Core.mean(channels[1]).`val`[0]
            val meanB = Core.mean(channels[2]).`val`[0]

            val meanGray = (meanR + meanG + meanB) / 3.0

            if (meanR > 0) channels[0].convertTo(channels[0], -1, meanGray / meanR, 0.0)
            if (meanG > 0) channels[1].convertTo(channels[1], -1, meanGray / meanG, 0.0)
            if (meanB > 0) channels[2].convertTo(channels[2], -1, meanGray / meanB, 0.0)

            Core.merge(channels, dstMat)
        }

        channels.forEach { it.release() }
        return dstMat
    }

    /**
     * Crops image using snapped ROI bounds, normalizes colors, and extracts
     * quantitative HSV metrics (Hue in degrees, Saturation %, Value %) and HEX code string.
     */
    fun processFrame(
        fullBitmap: Bitmap,
        roiRect: Rect
    ): AnalysisResult? {
        initOpenCV()

        val cropLeft = roiRect.left.roundToInt().coerceIn(0, fullBitmap.width - 1)
        val cropTop = roiRect.top.roundToInt().coerceIn(0, fullBitmap.height - 1)
        val cropWidth = roiRect.width.roundToInt().coerceIn(1, fullBitmap.width - cropLeft)
        val cropHeight = roiRect.height.roundToInt().coerceIn(1, fullBitmap.height - cropTop)

        val croppedBitmap = Bitmap.createBitmap(fullBitmap, cropLeft, cropTop, cropWidth, cropHeight)

        val rgbMat = Mat()
        org.opencv.android.Utils.bitmapToMat(croppedBitmap, rgbMat)

        if (rgbMat.channels() == 4) {
            Imgproc.cvtColor(rgbMat, rgbMat, Imgproc.COLOR_RGBA2RGB)
        }

        val normalizedRgbMat = applyGrayWorldWhiteBalance(rgbMat)

        val normalizedBitmap = Bitmap.createBitmap(cropWidth, cropHeight, Bitmap.Config.ARGB_8888)
        val rgbaForBitmap = Mat()
        Imgproc.cvtColor(normalizedRgbMat, rgbaForBitmap, Imgproc.COLOR_RGB2RGBA)
        org.opencv.android.Utils.matToBitmap(rgbaForBitmap, normalizedBitmap)
        rgbaForBitmap.release()

        val meanRgb = Core.mean(normalizedRgbMat)
        val avgR = meanRgb.`val`[0].coerceIn(0.0, 255.0).roundToInt()
        val avgG = meanRgb.`val`[1].coerceIn(0.0, 255.0).roundToInt()
        val avgB = meanRgb.`val`[2].coerceIn(0.0, 255.0).roundToInt()

        val hexCode = String.format(Locale.US, "#%02X%02X%02X", avgR, avgG, avgB)

        val hsvMat = Mat()
        Imgproc.cvtColor(normalizedRgbMat, hsvMat, Imgproc.COLOR_RGB2HSV)

        val meanHsv = Core.mean(hsvMat)
        val hueDegrees = (meanHsv.`val`[0] * 2.0).coerceIn(0.0, 360.0)
        val saturationPct = (meanHsv.`val`[1] / 255.0 * 100.0).coerceIn(0.0, 100.0)
        val valuePct = (meanHsv.`val`[2] / 255.0 * 100.0).coerceIn(0.0, 100.0)

        rgbMat.release()
        normalizedRgbMat.release()
        hsvMat.release()

        return AnalysisResult(
            croppedRoiBitmap = normalizedBitmap,
            hexCode = hexCode,
            hueDegrees = hueDegrees,
            saturationPct = saturationPct,
            valuePct = valuePct,
            snappedRect = roiRect
        )
    }
}
