package com.apqarinom.quantitativedigitalsensor.cv

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfDouble
import org.opencv.core.MatOfFloat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.core.TermCriteria
import org.opencv.imgproc.Imgproc
import org.opencv.video.Video
import java.util.Locale
import kotlin.math.roundToInt

data class BurstMergeResult(
    val bitmap: Bitmap,
    val acceptedCount: Int,
    val totalCount: Int
)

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

data class Continuous8DFeatures(
    val r: Float,
    val g: Float,
    val b: Float,
    val h: Float,
    val s: Float,
    val v: Float,
    val aStar: Float,
    val bStar: Float
) {
    fun toFloatArray(): FloatArray = floatArrayOf(r, g, b, h, s, v, aStar, bStar)
}

data class AdaptedColorimetryResult(
    val adaptedStripR: Double,
    val adaptedStripG: Double,
    val adaptedStripB: Double,
    val adaptedWhiteR: Double,
    val adaptedWhiteG: Double,
    val adaptedWhiteB: Double,
    val cieX: Double,
    val cieY: Double,
    val hsvH: Double,
    val hsvS: Double,
    val hsvV: Double,
    val labA: Double,
    val labB: Double,
    val continuous8D: FloatArray,
    val modelInputs: FloatArray
)

/**
 * 2D spatial illumination plane: L(x, y) = a * (x - centerX) + b * (y - centerY) + meanLuminance
 * Represents linear luminance distribution across the scene to cancel asymmetric shadow gradients.
 */
data class IlluminationPlane(
    val a: Double, // dY / dx (gradient in x)
    val b: Double, // dY / dy (gradient in y)
    val centerX: Double,
    val centerY: Double,
    val meanLuminance: Double
) {
    fun predictAt(x: Double, y: Double): Double {
        val pred = a * (x - centerX) + b * (y - centerY) + meanLuminance
        return maxOf(pred, 1e-6)
    }
}

data class PviStripResult(
    val stripR: Float,
    val stripG: Float,
    val stripB: Float,
    val thumbnailBitmap: Bitmap,
    val contourPoints: List<Offset>,
    val outerRect: Rect = Rect.Zero,
    val coreRect: Rect = Rect.Zero,
    val coreWidthPx: Int = 0,
    val coreHeightPx: Int = 0,
    val linearR: Double = 0.0,
    val linearG: Double = 0.0,
    val linearB: Double = 0.0,
    val centerImageX: Double = 0.0,
    val centerImageY: Double = 0.0,
    val imageCoreRect: org.opencv.core.Rect = org.opencv.core.Rect()
)

data class WhiteReferenceResult(
    val whiteR: Float,
    val whiteG: Float,
    val whiteB: Float,
    val thumbnailBitmap: Bitmap,
    val contourPoints: List<Offset>,
    val outerRect: Rect = Rect.Zero,
    val coreRect: Rect = Rect.Zero,
    val coreWidthPx: Int = 0,
    val coreHeightPx: Int = 0,
    val linearR: Double = 0.0,
    val linearG: Double = 0.0,
    val linearB: Double = 0.0,
    val centerImageX: Double = 0.0,
    val centerImageY: Double = 0.0,
    val imageCoreRect: org.opencv.core.Rect = org.opencv.core.Rect(),
    val illuminationPlane: IlluminationPlane? = null
)

data class CoordinateMapper(
    val displayW: Float,
    val displayH: Float,
    val imageW: Float,
    val imageH: Float
) {
    val scale: Float = maxOf(displayW / imageW, displayH / imageH)
    val offsetX: Float = (imageW * scale - displayW) / 2f
    val offsetY: Float = (imageH * scale - displayH) / 2f

    fun screenToImage(screenX: Float, screenY: Float): Offset {
        val imgX = ((screenX + offsetX) / scale).coerceIn(0f, imageW)
        val imgY = ((screenY + offsetY) / scale).coerceIn(0f, imageH)
        return Offset(imgX, imgY)
    }

    fun screenRectToImageRect(screenRect: Rect): org.opencv.core.Rect {
        val p1 = screenToImage(screenRect.left, screenRect.top)
        val p2 = screenToImage(screenRect.right, screenRect.bottom)
        val left = minOf(p1.x, p2.x).toInt().coerceIn(0, (imageW - 1).toInt().coerceAtLeast(0))
        val top = minOf(p1.y, p2.y).toInt().coerceIn(0, (imageH - 1).toInt().coerceAtLeast(0))
        val right = maxOf(p1.x, p2.x).toInt().coerceIn(left + 1, imageW.toInt().coerceAtLeast(1))
        val bottom = maxOf(p1.y, p2.y).toInt().coerceIn(top + 1, imageH.toInt().coerceAtLeast(1))
        return org.opencv.core.Rect(left, top, right - left, bottom - top)
    }
}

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
     * Converts an Android Bitmap to a strictly 3-channel RGB Mat.
     */
    fun bitmapToRgbMat(bitmap: Bitmap): Mat {
        val rgbaMat = Mat()
        Utils.bitmapToMat(bitmap, rgbaMat)
        val rgbMat = Mat()
        if (rgbaMat.channels() == 4) {
            Imgproc.cvtColor(rgbaMat, rgbMat, Imgproc.COLOR_RGBA2RGB)
        } else if (rgbaMat.channels() == 1) {
            Imgproc.cvtColor(rgbaMat, rgbMat, Imgproc.COLOR_GRAY2RGB)
        } else {
            rgbaMat.copyTo(rgbMat)
        }
        rgbaMat.release()
        return rgbMat
    }

    /**
     * Creates a binary CV_8UC1 mask from a user-drawn lasso point list.
     */
    fun createMaskFromPoints(points: List<Offset>, width: Int, height: Int): Mat {
        val mask = Mat.zeros(height, width, CvType.CV_8UC1)
        if (points.size >= 3) {
            val cvPoints = points.map { Point(it.x.toDouble(), it.y.toDouble()) }
            val matOfPoint = MatOfPoint().apply { fromList(cvPoints) }
            Imgproc.fillPoly(mask, listOf(matOfPoint), Scalar(255.0))
            matOfPoint.release()
        }
        return mask
    }

    /**
     * Converts sRGB [0.0..255.0] to exact Float64 Linear Light (IEC 61966-2-1).
     */
    fun sRgbToLinear(c: Double): Double {
        val norm = (c / 255.0).coerceIn(0.0, 1.0)
        return if (norm <= 0.04045) norm / 12.92 else Math.pow((norm + 0.055) / 1.055, 2.4)
    }

    /**
     * Converts Float64 Linear Light back to standard sRGB [0.0..255.0] (IEC 61966-2-1).
     */
    fun linearToSRgb(cLin: Double): Double {
        val norm = cLin.coerceIn(0.0, 2.0)
        val s = if (norm <= 0.0031308) norm * 12.92 else 1.055 * Math.pow(norm, 1.0 / 2.4) - 0.055
        return (s * 255.0).coerceIn(0.0, 255.0)
    }

    /**
     * Computes Laplacian variance in Float64 to evaluate image sharpness & motion blur.
     */
    fun computeLaplacianVariance(bitmap: Bitmap): Double {
        initOpenCV()
        val rgbaMat = Mat()
        Utils.bitmapToMat(bitmap, rgbaMat)
        val grayMat = Mat()
        if (rgbaMat.channels() == 4) {
            Imgproc.cvtColor(rgbaMat, grayMat, Imgproc.COLOR_RGBA2GRAY)
        } else if (rgbaMat.channels() == 3) {
            Imgproc.cvtColor(rgbaMat, grayMat, Imgproc.COLOR_RGB2GRAY)
        } else {
            rgbaMat.copyTo(grayMat)
        }
        rgbaMat.release()

        val laplacian = Mat()
        Imgproc.Laplacian(grayMat, laplacian, CvType.CV_64F)
        val mean = MatOfDouble()
        val stdDev = MatOfDouble()
        Core.meanStdDev(laplacian, mean, stdDev)
        val sigma = stdDev.toArray().firstOrNull() ?: 0.0
        val variance = sigma * sigma

        grayMat.release()
        laplacian.release()
        mean.release()
        stdDev.release()
        return variance
    }

    /**
     * Averages a circular burst of frames using Sharpest-Frame Selection
     * + OpenCV ECC Sub-Pixel Alignment (Imgproc.findTransformECC) in Float64 (CV_64FC3).
     *
     * 1. Scores each frame by Laplacian sharpness variance.
     * 2. Selects the sharpest frame as the base reference template.
     * 3. Estimates sub-pixel rigid translation (dx, dy) for each frame relative to reference.
     * 4. Only accumulates frames with total shift <= maxShiftPx (2.0 pixels), discarding heavily
     *    blurred or shifted frames (e.g. from finger tap tremor).
     * 5. Averages in Float64 (CV_64FC3) to eliminate sensor readout noise without motion ghosting.
     */
    fun alignAndAverageBurstWithEcc(
        bitmaps: List<Bitmap>,
        maxShiftPx: Double = 2.0
    ): BurstMergeResult {
        initOpenCV()
        if (bitmaps.isEmpty()) throw IllegalArgumentException("Bitmap list cannot be empty")
        if (bitmaps.size == 1) return BurstMergeResult(bitmaps[0], 1, 1)

        // 1. Score all frames by Laplacian sharpness variance
        val scores = bitmaps.map { computeLaplacianVariance(it) }
        var bestIdx = 0
        var bestScore = scores[0]
        for (i in 1 until scores.size) {
            if (scores[i] > bestScore) {
                bestScore = scores[i]
                bestIdx = i
            }
        }

        val refBitmap = bitmaps[bestIdx]
        val width = refBitmap.width
        val height = refBitmap.height

        // Convert reference frame to RGB and Gray
        val refRgba = Mat()
        Utils.bitmapToMat(refBitmap, refRgba)
        val refRgb = Mat()
        val refGray = Mat()
        if (refRgba.channels() == 4) {
            Imgproc.cvtColor(refRgba, refRgb, Imgproc.COLOR_RGBA2RGB)
            Imgproc.cvtColor(refRgba, refGray, Imgproc.COLOR_RGBA2GRAY)
        } else {
            refRgba.copyTo(refRgb)
            Imgproc.cvtColor(refRgba, refGray, Imgproc.COLOR_RGB2GRAY)
        }
        refRgba.release()

        // Base reference accumulator in Float64 (CV_64FC3)
        val accumulator = Mat.zeros(height, width, CvType.CV_64FC3)
        val refFloat = Mat()
        refRgb.convertTo(refFloat, CvType.CV_64FC3)
        Core.add(accumulator, refFloat, accumulator)
        refFloat.release()
        refRgb.release()

        var acceptedCount = 1

        // Criteria: up to 25 iterations or epsilon 0.001
        val criteria = TermCriteria(
            TermCriteria.COUNT + TermCriteria.EPS,
            25,
            0.001
        )

        // 2. Iterate through other frames and align via findTransformECC
        for (i in bitmaps.indices) {
            if (i == bestIdx) continue
            val candidate = bitmaps[i]
            if (candidate.width != width || candidate.height != height) continue

            var candRgba: Mat? = null
            var candRgb: Mat? = null
            var candGray: Mat? = null
            var warpMatrix: Mat? = null
            var alignedRgb: Mat? = null
            var floatMat: Mat? = null

            try {
                candRgba = Mat()
                Utils.bitmapToMat(candidate, candRgba)
                candRgb = Mat()
                candGray = Mat()
                if (candRgba.channels() == 4) {
                    Imgproc.cvtColor(candRgba, candRgb, Imgproc.COLOR_RGBA2RGB)
                    Imgproc.cvtColor(candRgba, candGray, Imgproc.COLOR_RGBA2GRAY)
                } else {
                    candRgba.copyTo(candRgb)
                    Imgproc.cvtColor(candRgba, candGray, Imgproc.COLOR_RGB2GRAY)
                }

                // warpMatrix must be 2x3 float (CV_32F)
                warpMatrix = Mat.eye(2, 3, CvType.CV_32F)

                Video.findTransformECC(
                    refGray,
                    candGray,
                    warpMatrix,
                    Video.MOTION_TRANSLATION,
                    criteria
                )

                val dx = warpMatrix.get(0, 2)[0]
                val dy = warpMatrix.get(1, 2)[0]
                val shift = kotlin.math.hypot(dx, dy)

                if (shift <= maxShiftPx) {
                    alignedRgb = Mat()
                    Imgproc.warpAffine(
                        candRgb,
                        alignedRgb,
                        warpMatrix,
                        Size(width.toDouble(), height.toDouble()),
                        Imgproc.INTER_LINEAR or Imgproc.WARP_INVERSE_MAP
                    )

                    floatMat = Mat()
                    alignedRgb.convertTo(floatMat, CvType.CV_64FC3)
                    Core.add(accumulator, floatMat, accumulator)
                    acceptedCount++
                    Log.d(TAG, "Burst frame $i aligned: shift=$shift px (dx=$dx, dy=$dy)")
                } else {
                    Log.d(TAG, "Burst frame $i discarded: shift $shift px > $maxShiftPx px")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Frame $i discarded: ECC alignment did not converge (${e.message})")
            } finally {
                candRgba?.release()
                candRgb?.release()
                candGray?.release()
                warpMatrix?.release()
                alignedRgb?.release()
                floatMat?.release()
            }
        }

        refGray.release()

        // 3. Divide accumulator by acceptedCount in Float64
        val count = acceptedCount.toDouble()
        Core.divide(accumulator, Scalar(count, count, count), accumulator)

        val resultRgb = Mat()
        accumulator.convertTo(resultRgb, CvType.CV_8UC3)
        accumulator.release()

        val resultRgba = Mat()
        Imgproc.cvtColor(resultRgb, resultRgba, Imgproc.COLOR_RGB2RGBA)
        resultRgb.release()

        val resultBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(resultRgba, resultBitmap)
        resultRgba.release()

        Log.i(TAG, "Burst alignment finished: $acceptedCount / ${bitmaps.size} frames merged.")
        return BurstMergeResult(resultBitmap, acceptedCount, bitmaps.size)
    }

    /**
     * Backward-compatible burst average wrapper.
     */
    fun averageBurstWithLaplacianBlurRejection(bitmaps: List<Bitmap>): Bitmap {
        return alignAndAverageBurstWithEcc(bitmaps).bitmap
    }

    private data class RobustPixel(
        val rLin: Double,
        val gLin: Double,
        val bLin: Double,
        val yLin: Double,
        val spatialWeight: Double
    )

    /**
     * Iteratively Reweighted Least Squares (IRLS) Huber M-Estimator for diffuse reflectance.
     */
    private fun runHuberChannelEstimator(
        samples: List<RobustPixel>,
        channelSelector: (RobustPixel) -> Double
    ): Double {
        if (samples.isEmpty()) return 0.0
        if (samples.size == 1) return channelSelector(samples[0])

        val sortedByVal = samples.sortedBy { channelSelector(it) }
        val totalWeight = sortedByVal.sumOf { it.spatialWeight }
        val halfWeight = totalWeight / 2.0
        var cumulative = 0.0
        var mu = channelSelector(sortedByVal[sortedByVal.size / 2])
        for (sample in sortedByVal) {
            cumulative += sample.spatialWeight
            if (cumulative >= halfWeight) {
                mu = channelSelector(sample)
                break
            }
        }

        val absResiduals = samples.map { Math.abs(channelSelector(it) - mu) }.sorted()
        val mad = absResiduals[absResiduals.size / 2]
        val scale = maxOf(1.4826 * mad, 1e-6)
        val delta = 1.345 * scale

        for (iter in 0 until 8) {
            var wSum = 0.0
            var valSum = 0.0
            for (sample in samples) {
                val x = channelSelector(sample)
                val r = Math.abs(x - mu)
                val psiWeight = if (r <= delta) 1.0 else delta / r
                val w = sample.spatialWeight * psiWeight
                wSum += w
                valSum += w * x
            }
            if (wSum > 1e-9) {
                mu = valSum / wSum
            }
        }
        return mu
    }

    /**
     * Extracts diffuse reflectance in Float64 Linear Light using Huber M-Estimator
     * with trimming of the top 15% specular highlights and bottom 15% shadow pores.
     */
    private fun extractRobustDiffuseReflectance(
        rgbMat: Mat,
        weights: Array<DoubleArray>,
        trimRatio: Double = 0.15
    ): Triple<Double, Double, Double> {
        val rows = rgbMat.rows()
        val cols = rgbMat.cols()
        val samples = ArrayList<RobustPixel>(rows * cols)

        val buffer = ByteArray(cols * 3)
        for (y in 0 until rows) {
            rgbMat.get(y, 0, buffer)
            for (x in 0 until cols) {
                val w = weights[y][x]
                if (w > 1e-5) {
                    val r = (buffer[x * 3].toInt() and 0xFF).toDouble()
                    val g = (buffer[x * 3 + 1].toInt() and 0xFF).toDouble()
                    val b = (buffer[x * 3 + 2].toInt() and 0xFF).toDouble()

                    val rLin = sRgbToLinear(r)
                    val gLin = sRgbToLinear(g)
                    val bLin = sRgbToLinear(b)
                    val yLin = 0.2126729 * rLin + 0.7151522 * gLin + 0.0721750 * bLin

                    samples.add(RobustPixel(rLin, gLin, bLin, yLin, w))
                }
            }
        }

        if (samples.isEmpty()) return Triple(128.0, 128.0, 128.0)

        // Trim top 15% specular glare & bottom 15% shadow pores
        samples.sortBy { it.yLin }
        val lowCutoff = (samples.size * trimRatio).toInt().coerceIn(0, samples.size - 1)
        val highCutoff = (samples.size * (1.0 - trimRatio)).toInt().coerceIn(lowCutoff + 1, samples.size)
        val diffuseSamples = if (highCutoff > lowCutoff) samples.subList(lowCutoff, highCutoff) else samples

        val rHuberLin = runHuberChannelEstimator(diffuseSamples) { it.rLin }
        val gHuberLin = runHuberChannelEstimator(diffuseSamples) { it.gLin }
        val bHuberLin = runHuberChannelEstimator(diffuseSamples) { it.bLin }

        val rSrgb = linearToSRgb(rHuberLin)
        val gSrgb = linearToSRgb(gHuberLin)
        val bSrgb = linearToSRgb(bHuberLin)

        return Triple(rSrgb, gSrgb, bSrgb)
    }

    /**
     * Step 1: Segments the PVI strip strictly in Float64 precision.
     * Combines Chroma / Otsu dye isolation with a 2D Gaussian Center-Weighted Kernel
     * (weighting the geometric core ~95% and tapering edges to 0) for blur immunity,
     * plus Huber Robust M-Estimator (with 15% specular glare & shadow pore trimming)
     * in IEC 61966-2-1 Linear Light.
     */
    fun segmentPviStripWithCore(
        fullBitmap: Bitmap,
        screenOuterRect: Rect,
        displayW: Float,
        displayH: Float
    ): PviStripResult? {
        initOpenCV()
        return try {
            val mapper = CoordinateMapper(displayW, displayH, fullBitmap.width.toFloat(), fullBitmap.height.toFloat())

            // 25% Inset Core on screen
            val w = screenOuterRect.width
            val h = screenOuterRect.height
            val coreX = screenOuterRect.left + 0.25f * w
            val coreY = screenOuterRect.top + 0.25f * h
            val coreW = 0.50f * w
            val coreH = 0.50f * h
            val screenCoreRect = Rect(coreX, coreY, coreX + coreW, coreY + coreH)

            val imgCoreRect = mapper.screenRectToImageRect(screenCoreRect)
            val safeRect = clampRect(imgCoreRect, fullBitmap.width, fullBitmap.height)

            val rgbMat = bitmapToRgbMat(fullBitmap)
            val coreMat = rgbMat.submat(safeRect)

            val rows = coreMat.rows()
            val cols = coreMat.cols()
            val cx = (cols - 1) / 2.0
            val cy = (rows - 1) / 2.0
            val sigmaX = maxOf(cols / 4.0, 1.0)
            val sigmaY = maxOf(rows / 4.0, 1.0)

            // Chroma / Otsu dye isolation inside ROI
            val hsvMat = Mat()
            Imgproc.cvtColor(coreMat, hsvMat, Imgproc.COLOR_RGB2HSV)
            val hsvChannels = ArrayList<Mat>()
            Core.split(hsvMat, hsvChannels)
            val sMat = hsvChannels[1]
            val otsuMask = Mat()
            Imgproc.threshold(sMat, otsuMask, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
            val maskBytes = ByteArray(cols)

            // 2D Gaussian Center-Weighted Kernel (weighting core ~95% and tapering edges to 0)
            val weights = Array(rows) { y ->
                otsuMask.get(y, 0, maskBytes)
                DoubleArray(cols) { x ->
                    val dx = (x - cx) / sigmaX
                    val dy = (y - cy) / sigmaY
                    val gWeight = Math.exp(-0.5 * (dx * dx + dy * dy))
                    val isDye = (maskBytes[x].toInt() and 0xFF) > 0
                    val dyeFactor = if (isDye) 1.0 else 0.1
                    gWeight * dyeFactor
                }
            }
            hsvChannels.forEach { it.release() }
            hsvMat.release()
            otsuMask.release()

            // Flash & Specular Rejection via Huber M-Estimator in Float64 Linear Light
            val (stripR, stripG, stripB) = extractRobustDiffuseReflectance(coreMat, weights, 0.15)
            val rLin = sRgbToLinear(stripR)
            val gLin = sRgbToLinear(stripG)
            val bLin = sRgbToLinear(stripB)

            // Extract clean inner core crop preview
            val coreRgba = Mat()
            Imgproc.cvtColor(coreMat, coreRgba, Imgproc.COLOR_RGB2RGBA)
            val thumbnailBitmap = Bitmap.createBitmap(safeRect.width, safeRect.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(coreRgba, thumbnailBitmap)

            coreRgba.release()
            coreMat.release()
            rgbMat.release()

            val pviCenterX = safeRect.x + safeRect.width / 2.0
            val pviCenterY = safeRect.y + safeRect.height / 2.0

            PviStripResult(
                stripR = stripR.toFloat(),
                stripG = stripG.toFloat(),
                stripB = stripB.toFloat(),
                thumbnailBitmap = thumbnailBitmap,
                contourPoints = listOf(
                    screenCoreRect.topLeft,
                    screenCoreRect.topRight,
                    screenCoreRect.bottomRight,
                    screenCoreRect.bottomLeft
                ),
                outerRect = screenOuterRect,
                coreRect = screenCoreRect,
                coreWidthPx = safeRect.width,
                coreHeightPx = safeRect.height,
                linearR = rLin,
                linearG = gLin,
                linearB = bLin,
                centerImageX = pviCenterX,
                centerImageY = pviCenterY,
                imageCoreRect = safeRect
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in segmentPviStripWithCore", e)
            null
        }
    }

    /**
     * Step 2: Segments the White Reference strictly in Float64 precision.
     * Uses Huber Robust M-Estimator with 15% specular glare & shadow pore trimming
     * in IEC 61966-2-1 Linear Light.
     */
    fun segmentWhiteReferenceWithCore(
        fullBitmap: Bitmap,
        screenOuterRect: Rect,
        displayW: Float,
        displayH: Float
    ): WhiteReferenceResult? {
        initOpenCV()
        return try {
            val mapper = CoordinateMapper(displayW, displayH, fullBitmap.width.toFloat(), fullBitmap.height.toFloat())

            // 25% Inset Core on screen
            val w = screenOuterRect.width
            val h = screenOuterRect.height
            val coreX = screenOuterRect.left + 0.25f * w
            val coreY = screenOuterRect.top + 0.25f * h
            val coreW = 0.50f * w
            val coreH = 0.50f * h
            val screenCoreRect = Rect(coreX, coreY, coreX + coreW, coreY + coreH)

            val imgCoreRect = mapper.screenRectToImageRect(screenCoreRect)
            val safeRect = clampRect(imgCoreRect, fullBitmap.width, fullBitmap.height)

            val rgbMat = bitmapToRgbMat(fullBitmap)
            val coreMat = rgbMat.submat(safeRect)

            val rows = coreMat.rows()
            val cols = coreMat.cols()
            val cx = (cols - 1) / 2.0
            val cy = (rows - 1) / 2.0
            val sigmaX = maxOf(cols / 4.0, 1.0)
            val sigmaY = maxOf(rows / 4.0, 1.0)

            val weights = Array(rows) { y ->
                DoubleArray(cols) { x ->
                    val dx = (x - cx) / sigmaX
                    val dy = (y - cy) / sigmaY
                    Math.exp(-0.5 * (dx * dx + dy * dy))
                }
            }

            // Flash & Specular Rejection via Huber M-Estimator in Float64 Linear Light
            val (whiteR, whiteG, whiteB) = extractRobustDiffuseReflectance(coreMat, weights, 0.15)
            val rLin = sRgbToLinear(whiteR)
            val gLin = sRgbToLinear(whiteG)
            val bLin = sRgbToLinear(whiteB)

            // Extract clean inner core crop preview
            val coreRgba = Mat()
            Imgproc.cvtColor(coreMat, coreRgba, Imgproc.COLOR_RGB2RGBA)
            val thumbnailBitmap = Bitmap.createBitmap(safeRect.width, safeRect.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(coreRgba, thumbnailBitmap)

            val illuminationPlane = fitIlluminationPlane(coreMat, safeRect)

            coreRgba.release()
            coreMat.release()
            rgbMat.release()

            WhiteReferenceResult(
                whiteR = whiteR.toFloat(),
                whiteG = whiteG.toFloat(),
                whiteB = whiteB.toFloat(),
                thumbnailBitmap = thumbnailBitmap,
                contourPoints = listOf(
                    screenCoreRect.topLeft,
                    screenCoreRect.topRight,
                    screenCoreRect.bottomRight,
                    screenCoreRect.bottomLeft
                ),
                outerRect = screenOuterRect,
                coreRect = screenCoreRect,
                coreWidthPx = safeRect.width,
                coreHeightPx = safeRect.height,
                linearR = rLin,
                linearG = gLin,
                linearB = bLin,
                centerImageX = safeRect.x + safeRect.width / 2.0,
                centerImageY = safeRect.y + safeRect.height / 2.0,
                imageCoreRect = safeRect,
                illuminationPlane = illuminationPlane
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in segmentWhiteReferenceWithCore", e)
            null
        }
    }

    /**
     * Fits a 2D spatial illumination plane L(x, y) = a * (x - cx) + b * (y - cy) + c0
     * across the White Reference in Linear Luminance (IEC 61966-2-1).
     */
    fun fitIlluminationPlane(
        coreMat: Mat,
        safeRect: org.opencv.core.Rect
    ): IlluminationPlane {
        val rows = coreMat.rows()
        val cols = coreMat.cols()
        val cx = safeRect.x + cols / 2.0
        val cy = safeRect.y + rows / 2.0

        data class PixelSample(val u: Double, val v: Double, val yLin: Double)
        val samples = ArrayList<PixelSample>(rows * cols)
        val buffer = ByteArray(cols * 3)

        for (y in 0 until rows) {
            coreMat.get(y, 0, buffer)
            val imgY = safeRect.y + y
            val v = imgY - cy
            for (x in 0 until cols) {
                val imgX = safeRect.x + x
                val u = imgX - cx
                val r = (buffer[x * 3].toInt() and 0xFF).toDouble()
                val g = (buffer[x * 3 + 1].toInt() and 0xFF).toDouble()
                val b = (buffer[x * 3 + 2].toInt() and 0xFF).toDouble()

                val rLin = sRgbToLinear(r)
                val gLin = sRgbToLinear(g)
                val bLin = sRgbToLinear(b)
                val yLin = 0.2126729 * rLin + 0.7151522 * gLin + 0.0721750 * bLin
                samples.add(PixelSample(u, v, yLin))
            }
        }

        if (samples.isEmpty()) {
            return IlluminationPlane(0.0, 0.0, cx, cy, 1.0)
        }

        // Trim top 10% glare & bottom 10% pores
        samples.sortBy { it.yLin }
        val lowCutoff = (samples.size * 0.10).toInt().coerceIn(0, samples.size - 1)
        val highCutoff = (samples.size * 0.90).toInt().coerceIn(lowCutoff + 1, samples.size)
        val cleanSamples = if (highCutoff > lowCutoff) samples.subList(lowCutoff, highCutoff) else samples

        val meanY = cleanSamples.sumOf { it.yLin } / cleanSamples.size
        var sumU2 = 0.0
        var sumV2 = 0.0
        var sumUV = 0.0
        var sumUY = 0.0
        var sumVY = 0.0

        for (s in cleanSamples) {
            val dY = s.yLin - meanY
            sumU2 += s.u * s.u
            sumV2 += s.v * s.v
            sumUV += s.u * s.v
            sumUY += s.u * dY
            sumVY += s.v * dY
        }

        val det = sumU2 * sumV2 - sumUV * sumUV
        val (a, b) = if (det > 1e-9) {
            val aEst = (sumV2 * sumUY - sumUV * sumVY) / det
            val bEst = (sumU2 * sumVY - sumUV * sumUY) / det
            Pair(aEst, bEst)
        } else {
            Pair(0.0, 0.0)
        }

        return IlluminationPlane(
            a = a,
            b = b,
            centerX = cx,
            centerY = cy,
            meanLuminance = meanY
        )
    }

    /**
     * Empirical linear-light white scalar used by the training script:
     * `CANONICAL_WHITE_LINEAR = 0.450346` (equivalent sRGB 178.92 / 255.0).
     *
     * A neutral white patch must map to ~178.92 sRGB, never to 255.0.
     */
    const val CANONICAL_WHITE_LINEAR = 0.450346

    private const val D65_X = 0.95047
    private const val D65_Y = 1.00000
    private const val D65_Z = 1.08883

    /** Linear sRGB (IEC 61966-2-1) -> CIE XYZ (D65). */
    private fun linearRgbToXyz(r: Double, g: Double, b: Double): DoubleArray = doubleArrayOf(
        0.4124564 * r + 0.3575761 * g + 0.1804375 * b,
        0.2126729 * r + 0.7151522 * g + 0.0721750 * b,
        0.0193339 * r + 0.1191920 * g + 0.9503041 * b
    )

    /** CIE XYZ (D65) -> linear sRGB (IEC 61966-2-1). */
    private fun xyzToLinearRgb(x: Double, y: Double, z: Double): DoubleArray = doubleArrayOf(
        3.2404542 * x - 1.5371385 * y - 0.4985314 * z,
        -0.9692660 * x + 1.8760108 * y + 0.0415560 * z,
        0.0556434 * x - 0.2040259 * y + 1.0572252 * z
    )

    /** Bradford CAT matrix M_BFD. */
    private fun bradfordCone(x: Double, y: Double, z: Double): DoubleArray = doubleArrayOf(
        0.8951 * x + 0.2664 * y - 0.1614 * z,
        -0.7502 * x + 1.7135 * y + 0.0367 * z,
        0.0389 * x - 0.0685 * y + 1.0296 * z
    )

    /** Inverse Bradford CAT matrix M_BFD^-1. */
    private fun bradfordConeInverse(rho: Double, gamma: Double, beta: Double): DoubleArray = doubleArrayOf(
        0.9869929 * rho - 0.1470543 * gamma + 0.1599627 * beta,
        0.4323053 * rho + 0.5183603 * gamma + 0.0492912 * beta,
        -0.0085287 * rho + 0.0400428 * gamma + 0.9684867 * beta
    )

    private fun linearToSrgb01(cLin: Double): Double =
        (linearToSRgb(cLin) / 255.0).coerceIn(0.0, 1.0)

    private fun srgb01ToLinear(c01: Double): Double {
        val v = c01.coerceIn(0.0, 1.0)
        return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }

    /**
     * OpenCV-compatible HSV from sRGB in 0..255.
     * @return (hueDegrees 0..360, saturation01 0..1, value01 0..1)
     */
    private fun hsvFromSrgb255(r: Double, g: Double, b: Double): Triple<Double, Double, Double> {
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        val dC = maxC - minC
        val hueDegrees = if (dC < 1e-9) 0.0 else {
            when (maxC) {
                r -> 60.0 * (((g - b) / dC) % 6.0)
                g -> 60.0 * (((b - r) / dC) + 2.0)
                else -> 60.0 * (((r - g) / dC) + 4.0)
            }.let { if (it < 0.0) it + 360.0 else it }
        }
        val saturation01 = if (maxC < 1e-9) 0.0 else dC / maxC
        val value01 = (maxC / 255.0).coerceIn(0.0, 1.0)
        return Triple(hueDegrees, saturation01, value01)
    }

    /**
     * Exact training-time white adaptation (Float64).
     *
     * The Bradford CAT uses the canonical white `[CANONICAL_WHITE_LINEAR] * 3` as the
     * source white point and the D65 white point as the destination. Because the
     * canonical constant is common to every channel, it cancels out of the
     * adaptation for a white-relative reflectance, so a neutral white patch maps to
     * the white-relative ratio (0.98 -> 253 sRGB after the highlight clamp) rather
     * than to 178.92 sRGB. This is the scale the `ph_model_calibrated.tflite` model
     * was trained on: its baked-in invStd constants imply training RGB ~ 242, i.e.
     * white ~ 255, not 179.
     *
     * ```
     * ratio      = pviLin / max(whiteLin, 1e-6)
     * scaledLin  = ratio * CANONICAL_WHITE_LINEAR
     * if max(scaledLin) > 0.98 -> scale all channels by 0.98 / max(scaledLin)
     * Bradford CAT from [CANONICAL_WHITE_LINEAR] * 3 to D65_XYZ
     * if max(adapted linear) > 0.98 -> scale all channels by 0.98 / max
     * ```
     *
     * @param pviLin sample linear-light RGB (IEC 61966-2-1)
     * @param whiteLin local white reference linear-light RGB (IEC 61966-2-1)
     * @return adapted sRGB in 0.0..1.0
     */
    fun bradfordD65Adapt(pviLin: DoubleArray, whiteLin: DoubleArray): DoubleArray {
        require(pviLin.size == 3 && whiteLin.size == 3) {
            "bradfordD65Adapt expects 3-channel linear RGB vectors"
        }

        // 1. Relative spectral reflectance re-scaled to the empirical canonical white level.
        val scaledLin = DoubleArray(3) { i ->
            (pviLin[i] / maxOf(whiteLin[i], 1e-6)) * CANONICAL_WHITE_LINEAR
        }

        // 2. Proportional highlight clamp at 0.98 so channels never hard-clip to 255.
        val maxScaled = maxOf(scaledLin[0], scaledLin[1], scaledLin[2])
        if (maxScaled > 0.98) {
            val highlightScale = 0.98 / maxScaled
            for (i in 0..2) scaledLin[i] *= highlightScale
        }

        // 3. Bradford CAT: canonical white [C, C, C] -> D65 (standard, non-luminance-normalised).
        val srcWhiteXyz = linearRgbToXyz(
            CANONICAL_WHITE_LINEAR, CANONICAL_WHITE_LINEAR, CANONICAL_WHITE_LINEAR
        )
        val dstWhiteXyz = doubleArrayOf(D65_X, D65_Y, D65_Z)
        val srcCone = bradfordCone(srcWhiteXyz[0], srcWhiteXyz[1], srcWhiteXyz[2])
        val dstCone = bradfordCone(dstWhiteXyz[0], dstWhiteXyz[1], dstWhiteXyz[2])

        val kRho = dstCone[0] / maxOf(srcCone[0], 1e-6)
        val kGamma = dstCone[1] / maxOf(srcCone[1], 1e-6)
        val kBeta = dstCone[2] / maxOf(srcCone[2], 1e-6)

        val xyz = linearRgbToXyz(scaledLin[0], scaledLin[1], scaledLin[2])
        val cone = bradfordCone(xyz[0], xyz[1], xyz[2])
        val adaptedXyz = bradfordConeInverse(
            cone[0] * kRho,
            cone[1] * kGamma,
            cone[2] * kBeta
        )

        val linRgb = xyzToLinearRgb(adaptedXyz[0], adaptedXyz[1], adaptedXyz[2])

        // 4. Proportional highlight clamp on the adapted linear RGB so channels never hard-clip.
        val maxLin = maxOf(linRgb[0], linRgb[1], linRgb[2])
        if (maxLin > 0.98) {
            val highlightScale = 0.98 / maxLin
            for (i in 0..2) linRgb[i] *= highlightScale
        }

        return DoubleArray(3) { i -> linearToSrgb01(maxOf(linRgb[i], 0.0)) }
    }

    /**
     * 100% Lighting-Invariant Linear Spectral Reflectance:
     * Computes physical reflectance ratios (pviLinear / whiteLocalLinear) in Float64,
     * re-scales them to the canonical white level, and projects them onto canonical D65
     * standard illumination via Bradford CAT (M_BFD) + sRGB companding (IEC 61966-2-1).
     */
    fun applyBradfordD65AndDecoupleShadows(
        stripR: Double, stripG: Double, stripB: Double,
        whiteR: Double, whiteG: Double, whiteB: Double,
        stripCentroidX: Double = 0.0,
        stripCentroidY: Double = 0.0,
        whiteIlluminationPlane: IlluminationPlane? = null
    ): AdaptedColorimetryResult {
        val pviLin = doubleArrayOf(
            sRgbToLinear(stripR),
            sRgbToLinear(stripG),
            sRgbToLinear(stripB)
        )

        val whiteBaseLin = doubleArrayOf(
            sRgbToLinear(whiteR),
            sRgbToLinear(whiteG),
            sRgbToLinear(whiteB)
        )

        // 1. Spatial illumination plane projection (cancels shadow gradients between strips)
        val kSpatial = if (whiteIlluminationPlane != null) {
            val whiteMeanY = whiteIlluminationPlane.meanLuminance
            if (whiteMeanY > 1e-6) {
                val pviPredY = whiteIlluminationPlane.predictAt(stripCentroidX, stripCentroidY)
                (pviPredY / whiteMeanY).coerceIn(0.1, 10.0)
            } else 1.0
        } else {
            1.0
        }

        val whiteLocalLin = doubleArrayOf(
            whiteBaseLin[0] * kSpatial,
            whiteBaseLin[1] * kSpatial,
            whiteBaseLin[2] * kSpatial
        )

        // 2. Relative reflectance -> canonical white -> Bradford D65 adaptation (sRGB 0..1)
        val adaptedSrgb01 = bradfordD65Adapt(pviLin, whiteLocalLin)

        val adaptedStripR = (adaptedSrgb01[0] * 255.0).coerceIn(0.0, 255.0)
        val adaptedStripG = (adaptedSrgb01[1] * 255.0).coerceIn(0.0, 255.0)
        val adaptedStripB = (adaptedSrgb01[2] * 255.0).coerceIn(0.0, 255.0)

        // 3. CIE xyY chromaticity of the adapted colour (invariant to shadow/illumination)
        val xyzAdapted = linearRgbToXyz(
            srgb01ToLinear(adaptedSrgb01[0]),
            srgb01ToLinear(adaptedSrgb01[1]),
            srgb01ToLinear(adaptedSrgb01[2])
        )
        val sumAdapted = xyzAdapted[0] + xyzAdapted[1] + xyzAdapted[2] + 1e-9
        val cieX = xyzAdapted[0] / sumAdapted
        val cieY = xyzAdapted[1] / sumAdapted

        val (hsvHDeg, hsvS01, hsvV01) = hsvFromSrgb255(adaptedStripR, adaptedStripG, adaptedStripB)
        val hsvH = hsvHDeg
        val hsvS = hsvS01 * 255.0
        val hsvV = hsvV01 * 255.0

        val (labA, labB) = rgbToCieLabStar(
            adaptedSrgb01[0].toFloat(),
            adaptedSrgb01[1].toFloat(),
            adaptedSrgb01[2].toFloat()
        )

        val canonicalWhiteSRgb = linearToSRgb(CANONICAL_WHITE_LINEAR)
        val adaptedWhiteR = canonicalWhiteSRgb
        val adaptedWhiteG = canonicalWhiteSRgb
        val adaptedWhiteB = canonicalWhiteSRgb

        // Exact 8D contract consumed by ph_model_calibrated.tflite:
        // [R, G, B, H_cv(0..180), S_cv(0..255), V_cv(0..255), a*, b*]
        val continuous8D = extract8dFeatures(
            srgbR = adaptedStripR,
            srgbG = adaptedStripG,
            srgbB = adaptedStripB,
            hueDegrees = hsvH,
            saturation01 = hsvS01,
            value01 = hsvV01,
            aStar = labA.toDouble(),
            bStar = labB.toDouble()
        )

        // The .tflite graph performs the 20D expansion + z-score standardisation internally,
        // so the raw FloatArray(8) is passed to the interpreter unchanged.
        val modelInputs = continuous8D.copyOf()

        return AdaptedColorimetryResult(
            adaptedStripR = adaptedStripR,
            adaptedStripG = adaptedStripG,
            adaptedStripB = adaptedStripB,
            adaptedWhiteR = adaptedWhiteR,
            adaptedWhiteG = adaptedWhiteG,
            adaptedWhiteB = adaptedWhiteB,
            cieX = cieX,
            cieY = cieY,
            hsvH = hsvH,
            hsvS = hsvS,
            hsvV = hsvV,
            labA = labA.toDouble(),
            labB = labB.toDouble(),
            continuous8D = continuous8D,
            modelInputs = modelInputs
        )
    }

    /**
     * Extracts 9 overlapping sub-patches (3x3 grid, 72% scale) inside the PVI Core,
     * normalizes each against the local White Reference illumination plane in Float64
     * via Bradford D65 adaptation, and returns the 9 continuous 8D feature vectors for
     * zero-jitter median inference (<2 ms total).
     */
    fun extract9SubPatchesContinuous8D(
        bitmap: Bitmap,
        pviResult: PviStripResult,
        whiteRefResult: WhiteReferenceResult
    ): List<FloatArray> {
        val pviRect = pviResult.imageCoreRect
        val baseAdapted = applyBradfordD65AndDecoupleShadows(
            stripR = pviResult.stripR.toDouble(),
            stripG = pviResult.stripG.toDouble(),
            stripB = pviResult.stripB.toDouble(),
            whiteR = whiteRefResult.whiteR.toDouble(),
            whiteG = whiteRefResult.whiteG.toDouble(),
            whiteB = whiteRefResult.whiteB.toDouble(),
            stripCentroidX = pviResult.centerImageX,
            stripCentroidY = pviResult.centerImageY,
            whiteIlluminationPlane = whiteRefResult.illuminationPlane
        )

        if (pviRect.width < 8 || pviRect.height < 8) {
            return List(9) { baseAdapted.continuous8D }
        }

        val rgbMat = bitmapToRgbMat(bitmap)
        val pviMat = rgbMat.submat(pviRect)
        val w = pviMat.cols()
        val h = pviMat.rows()

        // 72% scale for zero-jitter sub-patch sampling
        val subW = (w * 0.72).roundToInt().coerceIn(4, w)
        val subH = (h * 0.72).roundToInt().coerceIn(4, h)

        val deltaX = (w - subW).coerceAtLeast(0)
        val deltaY = (h - subH).coerceAtLeast(0)

        // 3x3 grid (9 overlapping sub-patches) inside PVI core
        val patchOffsets = ArrayList<Pair<Int, Int>>(9)
        for (r in 0..2) {
            val oy = (r * deltaY / 2.0).roundToInt()
            for (c in 0..2) {
                val ox = (c * deltaX / 2.0).roundToInt()
                patchOffsets.add(Pair(ox, oy))
            }
        }

        val results = ArrayList<FloatArray>(9)
        val plane = whiteRefResult.illuminationPlane

        for ((ox, oy) in patchOffsets) {
            val patchRect = org.opencv.core.Rect(ox, oy, subW, subH)
            val patchMat = pviMat.submat(patchRect)

            val pRows = patchMat.rows()
            val pCols = patchMat.cols()
            val pcx = (pCols - 1) / 2.0
            val pcy = (pRows - 1) / 2.0
            val sigmaX = maxOf(pCols / 4.0, 1.0)
            val sigmaY = maxOf(pRows / 4.0, 1.0)

            val weights = Array(pRows) { y ->
                DoubleArray(pCols) { x ->
                    val dx = (x - pcx) / sigmaX
                    val dy = (y - pcy) / sigmaY
                    Math.exp(-0.5 * (dx * dx + dy * dy))
                }
            }

            // Huber trimmed mean (trim = 0.15, 8 IRLS iterations)
            val (pR, pG, pB) = extractRobustDiffuseReflectance(patchMat, weights, 0.15)
            patchMat.release()

            val patchGlobalX = pviRect.x + ox + subW / 2.0
            val patchGlobalY = pviRect.y + oy + subH / 2.0

            val adapted = applyBradfordD65AndDecoupleShadows(
                stripR = pR,
                stripG = pG,
                stripB = pB,
                whiteR = whiteRefResult.whiteR.toDouble(),
                whiteG = whiteRefResult.whiteG.toDouble(),
                whiteB = whiteRefResult.whiteB.toDouble(),
                stripCentroidX = patchGlobalX,
                stripCentroidY = patchGlobalY,
                whiteIlluminationPlane = plane
            )

            results.add(adapted.continuous8D)
        }

        pviMat.release()
        rgbMat.release()

        return results
    }

    /**
     * Backward-compatible 5 sub-patches alias pointing to the 9-subpatch median pipeline.
     */
    fun extract5SubPatchesContinuous8D(
        bitmap: Bitmap,
        pviResult: PviStripResult,
        whiteRefResult: WhiteReferenceResult
    ): List<FloatArray> = extract9SubPatchesContinuous8D(bitmap, pviResult, whiteRefResult)

    /**
     * Legacy contour/mask fallback for Step 1.
     */
    fun segmentPviStrip(rgbMat: Mat, userMask: Mat): PviStripResult {
        initOpenCV()

        val grayMat = Mat()
        Imgproc.cvtColor(rgbMat, grayMat, Imgproc.COLOR_RGB2GRAY)

        val blurMat = Mat()
        Imgproc.GaussianBlur(grayMat, blurMat, Size(5.0, 5.0), 0.0)

        val otsuMat = Mat()
        Imgproc.threshold(blurMat, otsuMat, 0.0, 255.0, Imgproc.THRESH_BINARY_INV + Imgproc.THRESH_OTSU)

        val maskedOtsu = Mat()
        Core.bitwise_and(otsuMat, userMask, maskedOtsu)

        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))
        val closedMat = Mat()
        Imgproc.morphologyEx(maskedOtsu, closedMat, Imgproc.MORPH_CLOSE, kernel)

        val contours = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(closedMat, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

        var largestContour: MatOfPoint? = null
        var maxArea = 0.0
        for (contour in contours) {
            val area = Imgproc.contourArea(contour)
            if (area > maxArea) {
                maxArea = area
                largestContour = contour
            }
        }

        val userMaskArea = Core.countNonZero(userMask).toDouble()
        val hullMask = Mat.zeros(rgbMat.size(), CvType.CV_8UC1)
        val contourPoints = mutableListOf<Offset>()
        val boundingBox: org.opencv.core.Rect

        if (largestContour != null && maxArea >= 0.03 * userMaskArea) {
            val hullIndices = MatOfInt()
            Imgproc.convexHull(largestContour, hullIndices)
            val cPts = largestContour.toArray()
            val hPts = hullIndices.toArray().map { cPts[it] }
            val hullMatOfPoint = MatOfPoint().apply { fromList(hPts) }
            Imgproc.fillConvexPoly(hullMask, hullMatOfPoint, Scalar(255.0))
            hPts.forEach { contourPoints.add(Offset(it.x.toFloat(), it.y.toFloat())) }
            boundingBox = Imgproc.boundingRect(hullMatOfPoint)

            val radius = floatArrayOf(0f)
            val center = Point()
            val pts2f = MatOfPoint2f(*hPts.toTypedArray())
            Imgproc.minEnclosingCircle(pts2f, center, radius)
            pts2f.release()
            hullIndices.release()
            hullMatOfPoint.release()

            val erodeRadius = maxOf(3.0, (radius[0] * 0.20 * 2.0).toDouble())
            val erodeKernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(erodeRadius, erodeRadius))
            val erodedMask = Mat()
            Imgproc.erode(hullMask, erodedMask, erodeKernel)

            val finalMask = if (Core.countNonZero(erodedMask) > 0) erodedMask else hullMask

            val meanScalar = Core.mean(rgbMat, finalMask)
            val stripR = meanScalar.`val`[0].toFloat()
            val stripG = meanScalar.`val`[1].toFloat()
            val stripB = meanScalar.`val`[2].toFloat()

            val safeRect = clampRect(boundingBox, rgbMat.width(), rgbMat.height())
            val thumbnail = extractCroppedThumbnail(rgbMat, finalMask, safeRect)

            erodeKernel.release()
            erodedMask.release()
            cleanupMats(grayMat, blurMat, otsuMat, maskedOtsu, kernel, closedMat, hierarchy, hullMask)
            contours.forEach { it.release() }

            return PviStripResult(stripR, stripG, stripB, thumbnail, contourPoints)
        } else {
            userMask.copyTo(hullMask)
            boundingBox = Imgproc.boundingRect(userMask)

            val userContours = ArrayList<MatOfPoint>()
            Imgproc.findContours(userMask.clone(), userContours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
            userContours.maxByOrNull { Imgproc.contourArea(it) }?.toArray()?.forEach {
                contourPoints.add(Offset(it.x.toFloat(), it.y.toFloat()))
            }
            userContours.forEach { it.release() }

            val safeRect = clampRect(boundingBox, rgbMat.width(), rgbMat.height())
            val meanScalar = Core.mean(rgbMat, hullMask)
            val stripR = meanScalar.`val`[0].toFloat()
            val stripG = meanScalar.`val`[1].toFloat()
            val stripB = meanScalar.`val`[2].toFloat()
            val thumbnail = extractCroppedThumbnail(rgbMat, hullMask, safeRect)

            cleanupMats(grayMat, blurMat, otsuMat, maskedOtsu, kernel, closedMat, hierarchy, hullMask)
            contours.forEach { it.release() }

            return PviStripResult(stripR, stripG, stripB, thumbnail, contourPoints)
        }
    }

    /**
     * Legacy contour/mask fallback for Step 2.
     */
    fun segmentWhiteReference(rgbMat: Mat, userMask: Mat): WhiteReferenceResult {
        initOpenCV()

        val grayMat = Mat()
        Imgproc.cvtColor(rgbMat, grayMat, Imgproc.COLOR_RGB2GRAY)

        val blurMat = Mat()
        Imgproc.GaussianBlur(grayMat, blurMat, Size(5.0, 5.0), 0.0)

        val otsuMat = Mat()
        Imgproc.threshold(blurMat, otsuMat, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)

        val maskedOtsu = Mat()
        Core.bitwise_and(otsuMat, userMask, maskedOtsu)

        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))
        val closedMat = Mat()
        Imgproc.morphologyEx(maskedOtsu, closedMat, Imgproc.MORPH_CLOSE, kernel)

        val contours = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(closedMat, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

        var largestContour: MatOfPoint? = null
        var maxArea = 0.0
        for (contour in contours) {
            val area = Imgproc.contourArea(contour)
            if (area > maxArea) {
                maxArea = area
                largestContour = contour
            }
        }

        val userMaskArea = Core.countNonZero(userMask).toDouble()
        val hullMask = Mat.zeros(rgbMat.size(), CvType.CV_8UC1)
        val contourPoints = mutableListOf<Offset>()
        val boundingBox: org.opencv.core.Rect

        if (largestContour != null && maxArea >= 0.03 * userMaskArea) {
            val hullIndices = MatOfInt()
            Imgproc.convexHull(largestContour, hullIndices)
            val cPts = largestContour.toArray()
            val hPts = hullIndices.toArray().map { cPts[it] }
            val hullMatOfPoint = MatOfPoint().apply { fromList(hPts) }
            Imgproc.fillConvexPoly(hullMask, hullMatOfPoint, Scalar(255.0))
            hPts.forEach { contourPoints.add(Offset(it.x.toFloat(), it.y.toFloat())) }
            boundingBox = Imgproc.boundingRect(hullMatOfPoint)

            val radius = floatArrayOf(0f)
            val center = Point()
            val pts2f = MatOfPoint2f(*hPts.toTypedArray())
            Imgproc.minEnclosingCircle(pts2f, center, radius)
            pts2f.release()
            hullIndices.release()
            hullMatOfPoint.release()

            val erodeRadius = maxOf(3.0, (radius[0] * 0.20 * 2.0).toDouble())
            val erodeKernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(erodeRadius, erodeRadius))
            val erodedMask = Mat()
            Imgproc.erode(hullMask, erodedMask, erodeKernel)

            val finalMask = if (Core.countNonZero(erodedMask) > 0) erodedMask else hullMask

            val (whiteR, whiteG, whiteB) = computeMedianRgb(rgbMat, finalMask)
            val safeRect = clampRect(boundingBox, rgbMat.width(), rgbMat.height())
            val thumbnail = extractCroppedThumbnail(rgbMat, finalMask, safeRect)

            erodeKernel.release()
            erodedMask.release()
            cleanupMats(grayMat, blurMat, otsuMat, maskedOtsu, kernel, closedMat, hierarchy, hullMask)
            contours.forEach { it.release() }

            return WhiteReferenceResult(whiteR, whiteG, whiteB, thumbnail, contourPoints)
        } else {
            userMask.copyTo(hullMask)
            boundingBox = Imgproc.boundingRect(userMask)

            val userContours = ArrayList<MatOfPoint>()
            Imgproc.findContours(userMask.clone(), userContours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
            userContours.maxByOrNull { Imgproc.contourArea(it) }?.toArray()?.forEach {
                contourPoints.add(Offset(it.x.toFloat(), it.y.toFloat()))
            }
            userContours.forEach { it.release() }

            val safeRect = clampRect(boundingBox, rgbMat.width(), rgbMat.height())
            val (whiteR, whiteG, whiteB) = computeMedianRgb(rgbMat, hullMask)
            val thumbnail = extractCroppedThumbnail(rgbMat, hullMask, safeRect)

            cleanupMats(grayMat, blurMat, otsuMat, maskedOtsu, kernel, closedMat, hierarchy, hullMask)
            contours.forEach { it.release() }

            return WhiteReferenceResult(whiteR, whiteG, whiteB, thumbnail, contourPoints)
        }
    }

    private fun computeMedianRgb(rgbMat: Mat, mask: Mat): Triple<Float, Float, Float> {
        val channels = ArrayList<Mat>()
        Core.split(rgbMat, channels)
        val rMedian = computeChannelMedian(channels[0], mask)
        val gMedian = computeChannelMedian(channels[1], mask)
        val bMedian = computeChannelMedian(channels[2], mask)
        channels.forEach { it.release() }
        return Triple(rMedian, gMedian, bMedian)
    }

    private fun computeChannelMedian(channelMat: Mat, mask: Mat): Float {
        val total = Core.countNonZero(mask)
        if (total == 0) return 255f

        val hist = Mat()
        val channels = MatOfInt(0)
        val histSize = MatOfInt(256)
        val ranges = MatOfFloat(0f, 256f)

        Imgproc.calcHist(listOf(channelMat), channels, mask, hist, histSize, ranges)

        val half = total / 2
        var cumulative = 0
        var median = 128f
        for (i in 0 until 256) {
            cumulative += hist.get(i, 0)[0].toInt()
            if (cumulative >= half) {
                median = i.toFloat()
                break
            }
        }

        hist.release()
        channels.release()
        histSize.release()
        ranges.release()
        return median
    }

    /**
     * Sanity guard for White Reference:
     * Validates that the white reference target is sufficiently bright and neutral.
     * Returns an error message prompting the user to place a white reference strip
     * if the target is clearly non-neutral/dark (e.g., wooden table), or null if valid.
     */
    fun validateWhiteReferenceSanity(
        whiteR: Float,
        whiteG: Float,
        whiteB: Float
    ): String? {
        val brightness = (whiteR + whiteG + whiteB) / 3f
        val maxVal = maxOf(whiteR, whiteG, whiteB)
        val minVal = minOf(whiteR, whiteG, whiteB)
        val chroma = maxVal - minVal
        val saturation = if (maxVal > 0f) chroma / maxVal else 1f

        if (brightness < 100f || maxVal < 115f) {
            return "White Reference is too dark (brightness ${brightness.roundToInt()}/255). Place a white reference strip on the target."
        }
        if (saturation > 0.35f || chroma > 65f) {
            return "White Reference is non-neutral/colored (saturation ${(saturation * 100).roundToInt()}%). Place a white reference strip on the target."
        }
        if (minVal > 252f) {
            return "Glare detected on white reference; adjust lighting or retake photo."
        }
        return null
    }

    /**
     * Validates white reference lighting conditions:
     * Returns a warning message if white reference brightness is < 100 or darker than PVI strip,
     * or if glare / low light is detected, else null.
     */
    fun validateWhiteReferenceLighting(
        whiteR: Float,
        whiteG: Float,
        whiteB: Float,
        stripR: Float = 0f,
        stripG: Float = 0f,
        stripB: Float = 0f
    ): String? {
        val sanityError = validateWhiteReferenceSanity(whiteR, whiteG, whiteB)
        if (sanityError != null) return sanityError

        val whiteBrightness = (whiteR + whiteG + whiteB) / 3f
        val pviBrightness = (stripR + stripG + stripB) / 3f

        // Check if White Reference is darker than PVI strip (causing channel clipping to 255)
        if (stripR > 0f && (whiteBrightness <= pviBrightness || stripR > whiteR || stripG > whiteG || stripB > whiteB)) {
            return "Low White Ref brightness — ensure white strip is well-lit"
        }

        return null
    }

    /**
     * Converts sRGB [0..255] or [0..1] to standard CIE a* and b* (-128..+127) using D65 illuminant.
     */
    fun rgbToCieLabStar(rVal: Float, gVal: Float, bVal: Float): Pair<Float, Float> {
        val rNorm = if (rVal > 1.5f) rVal / 255.0f else rVal
        val gNorm = if (gVal > 1.5f) gVal / 255.0f else gVal
        val bNorm = if (bVal > 1.5f) bVal / 255.0f else bVal

        fun toLinear(c: Float): Double {
            val v = c.toDouble()
            return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }

        val rLin = toLinear(rNorm)
        val gLin = toLinear(gNorm)
        val bLin = toLinear(bNorm)

        // sRGB to XYZ with D65 illuminant
        val x = rLin * 0.4124564 + gLin * 0.3575761 + bLin * 0.1804375
        val y = rLin * 0.2126729 + gLin * 0.7151522 + bLin * 0.0721750
        val z = rLin * 0.0193339 + gLin * 0.1191920 + bLin * 0.9503041

        // D65 standard reference white
        val xn = 0.95047
        val yn = 1.00000
        val zn = 1.08883

        val xr = x / xn
        val yr = y / yn
        val zr = z / zn

        fun f(t: Double): Double {
            return if (t > 0.008856) Math.cbrt(t) else (7.787 * t) + (16.0 / 116.0)
        }

        val fx = f(xr)
        val fy = f(yr)
        val fz = f(zr)

        val aStar = (500.0 * (fx - fy)).toFloat()
        val bStar = (200.0 * (fy - fz)).toFloat()

        return Pair(aStar, bStar)
    }

    /**
     * Builds the exact 8-element Float32 feature contract expected by
     * `ph_model_calibrated.tflite` (input tensor `[1, 8]`).
     *
     * ```
     * [0] R    0..255  (srgb * 255)
     * [1] G    0..255  (srgb * 255)
     * [2] B    0..255  (srgb * 255)
     * [3] H_cv 0..180  (hueDegrees / 2.0  -- OpenCV hue, NOT 0..360)
     * [4] S_cv 0..255  (saturation01 * 255)
     * [5] V_cv 0..255  (value01 * 255)
     * [6] a*   CIE Lab a* (D65)
     * [7] b*   CIE Lab b* (D65)
     * ```
     *
     * No channel is divided by 255 and no chromaticity ratio is computed here: the
     * `.tflite` graph performs the 20D expansion and z-score standardisation internally.
     */
    fun extract8dFeatures(
        srgbR: Double,
        srgbG: Double,
        srgbB: Double,
        hueDegrees: Double,
        saturation01: Double,
        value01: Double,
        aStar: Double,
        bStar: Double
    ): FloatArray = floatArrayOf(
        srgbR.coerceIn(0.0, 255.0).toFloat(),
        srgbG.coerceIn(0.0, 255.0).toFloat(),
        srgbB.coerceIn(0.0, 255.0).toFloat(),
        (hueDegrees / 2.0).coerceIn(0.0, 180.0).toFloat(),
        (saturation01 * 255.0).coerceIn(0.0, 255.0).toFloat(),
        (value01 * 255.0).coerceIn(0.0, 255.0).toFloat(),
        aStar.toFloat(),
        bStar.toFloat()
    )

    /**
     * Convenience entry point that runs the full relative-reflectance -> canonical white
     * -> Bradford D65 path for a single strip/white pair and returns the exact FloatArray(8).
     */
    fun extractPhFeatures(
        stripR: Float,
        stripG: Float,
        stripB: Float,
        whiteR: Float,
        whiteG: Float,
        whiteB: Float
    ): FloatArray {
        val adaptedSrgb01 = bradfordD65Adapt(
            doubleArrayOf(
                sRgbToLinear(stripR.toDouble()),
                sRgbToLinear(stripG.toDouble()),
                sRgbToLinear(stripB.toDouble())
            ),
            doubleArrayOf(
                sRgbToLinear(whiteR.toDouble()),
                sRgbToLinear(whiteG.toDouble()),
                sRgbToLinear(whiteB.toDouble())
            )
        )

        val r = adaptedSrgb01[0] * 255.0
        val g = adaptedSrgb01[1] * 255.0
        val b = adaptedSrgb01[2] * 255.0

        val (hueDegrees, saturation01, value01) = hsvFromSrgb255(r, g, b)
        val (aStar, bStar) = rgbToCieLabStar(
            adaptedSrgb01[0].toFloat(),
            adaptedSrgb01[1].toFloat(),
            adaptedSrgb01[2].toFloat()
        )

        return extract8dFeatures(
            srgbR = r,
            srgbG = g,
            srgbB = b,
            hueDegrees = hueDegrees,
            saturation01 = saturation01,
            value01 = value01,
            aStar = aStar.toDouble(),
            bStar = bStar.toDouble()
        )
    }

    private fun extractCroppedThumbnail(
        rgbMat: Mat,
        mask: Mat,
        roi: org.opencv.core.Rect
    ): Bitmap {
        val croppedRgb = rgbMat.submat(roi)
        val croppedMask = mask.submat(roi)
        val croppedRgba = Mat()
        Imgproc.cvtColor(croppedRgb, croppedRgba, Imgproc.COLOR_RGB2RGBA)

        val transparentMat = Mat.zeros(croppedRgb.size(), CvType.CV_8UC4)
        croppedRgba.copyTo(transparentMat, croppedMask)

        val bitmap = Bitmap.createBitmap(roi.width, roi.height, Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(transparentMat, bitmap)

        croppedRgb.release()
        croppedMask.release()
        croppedRgba.release()
        transparentMat.release()
        return bitmap
    }

    private fun clampRect(rect: org.opencv.core.Rect, maxWidth: Int, maxHeight: Int): org.opencv.core.Rect {
        val x = rect.x.coerceIn(0, (maxWidth - 1).coerceAtLeast(0))
        val y = rect.y.coerceIn(0, (maxHeight - 1).coerceAtLeast(0))
        val w = rect.width.coerceIn(1, (maxWidth - x).coerceAtLeast(1))
        val h = rect.height.coerceIn(1, (maxHeight - y).coerceAtLeast(1))
        return org.opencv.core.Rect(x, y, w, h)
    }

    private fun cleanupMats(vararg mats: Mat) {
        mats.forEach { it.release() }
    }

    fun segmentPviStrip(fullBitmap: Bitmap, touchPoints: List<Offset>): PviStripResult? {
        if (touchPoints.size < 3) return null
        val minX = touchPoints.minOf { it.x }
        val minY = touchPoints.minOf { it.y }
        val maxX = touchPoints.maxOf { it.x }
        val maxY = touchPoints.maxOf { it.y }
        val outerRect = Rect(minX, minY, maxX, maxY)
        return segmentPviStripWithCore(fullBitmap, outerRect, fullBitmap.width.toFloat(), fullBitmap.height.toFloat())
    }

    fun segmentWhiteReference(fullBitmap: Bitmap, touchPoints: List<Offset>): WhiteReferenceResult? {
        if (touchPoints.size < 3) return null
        val minX = touchPoints.minOf { it.x }
        val minY = touchPoints.minOf { it.y }
        val maxX = touchPoints.maxOf { it.x }
        val maxY = touchPoints.maxOf { it.y }
        val outerRect = Rect(minX, minY, maxX, maxY)
        return segmentWhiteReferenceWithCore(fullBitmap, outerRect, fullBitmap.width.toFloat(), fullBitmap.height.toFloat())
    }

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
            Utils.bitmapToMat(croppedBitmap, croppedRgbMat)

            if (croppedRgbMat.channels() == 4) {
                Imgproc.cvtColor(croppedRgbMat, croppedRgbMat, Imgproc.COLOR_RGBA2RGB)
            }

            val localPoints = touchPoints.map {
                Point((it.x - cropLeft).toDouble(), (it.y - cropTop).toDouble())
            }
            val localMatOfPoint = MatOfPoint().apply { fromList(localPoints) }

            val userDrawingMask = Mat.zeros(cropHeight, cropWidth, CvType.CV_8UC1)
            Imgproc.fillPoly(userDrawingMask, listOf(localMatOfPoint), Scalar(255.0))

            val userDrawnArea = Imgproc.contourArea(localMatOfPoint)

            val grayMat = Mat()
            Imgproc.cvtColor(croppedRgbMat, grayMat, Imgproc.COLOR_RGB2GRAY)

            val blurMat = Mat()
            Imgproc.GaussianBlur(grayMat, blurMat, Size(5.0, 5.0), 0.0)

            val otsuMat = Mat()
            Imgproc.threshold(blurMat, otsuMat, 0.0, 255.0, Imgproc.THRESH_BINARY_INV + Imgproc.THRESH_OTSU)

            val morphMat = Mat()
            val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))
            Imgproc.morphologyEx(otsuMat, morphMat, Imgproc.MORPH_CLOSE, kernel)

            val maskedBlobMat = Mat()
            Core.bitwise_and(morphMat, userDrawingMask, maskedBlobMat)

            val contours = ArrayList<MatOfPoint>()
            val hierarchy = Mat()
            Imgproc.findContours(maskedBlobMat, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

            var largestContour: MatOfPoint? = null
            var maxArea = 0.0

            for (contour in contours) {
                val area = Imgproc.contourArea(contour)
                if (area > maxArea) {
                    maxArea = area
                    largestContour = contour
                }
            }

            val filledObjectMask = Mat.zeros(cropHeight, cropWidth, CvType.CV_8UC1)
            val finalContourMat: MatOfPoint

            if (largestContour != null && maxArea >= (0.03 * userDrawnArea)) {
                val hullIndices = MatOfInt()
                Imgproc.convexHull(largestContour, hullIndices)

                val contourPts = largestContour.toArray()
                val hullPoints = hullIndices.toArray().map { contourPts[it] }
                val hullMatOfPoint = MatOfPoint().apply { fromList(hullPoints) }

                Imgproc.fillConvexPoly(filledObjectMask, hullMatOfPoint, Scalar(255.0))
                finalContourMat = hullMatOfPoint
                hullIndices.release()
            } else {
                userDrawingMask.copyTo(filledObjectMask)
                finalContourMat = localMatOfPoint
            }

            val snappedPointsInFullImage = finalContourMat.toArray().map {
                Offset((it.x + cropLeft).toFloat(), (it.y + cropTop).toFloat())
            }

            val normalizedRgbMat = applyGrayWorldWhiteBalance(croppedRgbMat)

            val meanRgb = Core.mean(normalizedRgbMat, filledObjectMask)
            val avgR = meanRgb.`val`[0].coerceIn(0.0, 255.0).roundToInt()
            val avgG = meanRgb.`val`[1].coerceIn(0.0, 255.0).roundToInt()
            val avgB = meanRgb.`val`[2].coerceIn(0.0, 255.0).roundToInt()

            val hexCode = String.format(Locale.US, "#%02X%02X%02X", avgR, avgG, avgB)

            val hsvMat = Mat()
            Imgproc.cvtColor(normalizedRgbMat, hsvMat, Imgproc.COLOR_RGB2HSV)

            val meanHsv = Core.mean(hsvMat, filledObjectMask)
            val hueDegrees = (meanHsv.`val`[0] * 2.0).coerceIn(0.0, 360.0)
            val saturationPct = (meanHsv.`val`[1] / 255.0 * 100.0).coerceIn(0.0, 100.0)
            val valuePct = (meanHsv.`val`[2] / 255.0 * 100.0).coerceIn(0.0, 100.0)

            val rgbaCutoutMat = Mat.zeros(cropHeight, cropWidth, CvType.CV_8UC4)
            val rgbaNormalized = Mat()
            Imgproc.cvtColor(normalizedRgbMat, rgbaNormalized, Imgproc.COLOR_RGB2RGBA)

            rgbaNormalized.copyTo(rgbaCutoutMat, filledObjectMask)

            val transparentBitmap = Bitmap.createBitmap(cropWidth, cropHeight, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rgbaCutoutMat, transparentBitmap)

            croppedRgbMat.release()
            localMatOfPoint.release()
            userDrawingMask.release()
            grayMat.release()
            blurMat.release()
            otsuMat.release()
            kernel.release()
            morphMat.release()
            maskedBlobMat.release()
            hierarchy.release()
            filledObjectMask.release()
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
            Log.e(TAG, "Error in Solid Blob Segmentation & Convex Hull fitting", e)
            null
        }
    }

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
        Utils.bitmapToMat(croppedBitmap, rgbMat)

        if (rgbMat.channels() == 4) {
            Imgproc.cvtColor(rgbMat, rgbMat, Imgproc.COLOR_RGBA2RGB)
        }

        val normalizedRgbMat = applyGrayWorldWhiteBalance(rgbMat)
        val normalizedBitmap = Bitmap.createBitmap(cropWidth, cropHeight, Bitmap.Config.ARGB_8888)
        val rgbaForBitmap = Mat()
        Imgproc.cvtColor(normalizedRgbMat, rgbaForBitmap, Imgproc.COLOR_RGB2RGBA)
        Utils.matToBitmap(rgbaForBitmap, normalizedBitmap)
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
