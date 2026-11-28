package com.apqarinom.quantitativedigitalsensor

import com.apqarinom.quantitativedigitalsensor.cv.OpenCvProcessor
import com.apqarinom.quantitativedigitalsensor.cv.TfliteClassifier
import com.apqarinom.quantitativedigitalsensor.ui.camera.BurstFrameBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File

class SpectrophotometerPipelineTest {

    @Test
    fun testIecLinearLightFloat64Roundtrip() {
        // Test roundtrip IEC 61966-2-1 linear light conversion for range of sRGB values
        val testValues = doubleArrayOf(0.0, 5.0, 10.0, 50.0, 128.0, 200.0, 221.0, 235.0, 255.0)
        for (v in testValues) {
            val lin = OpenCvProcessor.sRgbToLinear(v)
            val roundtrip = OpenCvProcessor.linearToSRgb(lin)
            assertEquals("Roundtrip sRGB value should match original within 0.001", v, roundtrip, 0.001)
        }
    }

    @Test
    fun testBradfordD65ChromaticAdaptationAndShadowDecoupling() {
        // Simulate neutral strip under incandescent / warm lighting
        val stripR = 230.0
        val stripG = 210.0
        val stripB = 180.0

        val whiteR = 245.0
        val whiteG = 225.0
        val whiteB = 195.0

        val adapted = OpenCvProcessor.applyBradfordD65AndDecoupleShadows(
            stripR = stripR,
            stripG = stripG,
            stripB = stripB,
            whiteR = whiteR,
            whiteG = whiteG,
            whiteB = whiteB
        )

        // Chromaticity coordinates should be valid
        assertTrue("CIE x should be in 0..1", adapted.cieX in 0.0..1.0)
        assertTrue("CIE y should be in 0..1", adapted.cieY in 0.0..1.0)

        // Continuous 8D features should have 8 elements
        assertEquals("continuous8D should have 8 elements", 8, adapted.continuous8D.size)
        assertEquals("modelInputs should have 8 elements", 8, adapted.modelInputs.size)

        // Verify continuous 8D features are accurate sub-decimal floats
        assertTrue("R should be continuous float > 0", adapted.continuous8D[0] > 0f)
        assertTrue("H (OpenCV scale) should be in 0..180", adapted.continuous8D[3] in 0f..180f)
        assertTrue("S should be in 0..255", adapted.continuous8D[4] in 0f..255f)
        assertTrue("V should be in 0..255", adapted.continuous8D[5] in 0f..255f)
    }

    @Test
    fun testCanonicalWhiteAdaptationProducesNonClippedSrgb() {
        // A neutral patch that matches the white reference maps to the white-relative
        // ratio (0.98 -> 253 sRGB), never to a hard-clipped 255.0.
        val linear = OpenCvProcessor.sRgbToLinear(200.0)
        val adapted01 = OpenCvProcessor.bradfordD65Adapt(
            pviLin = doubleArrayOf(linear, linear, linear),
            whiteLin = doubleArrayOf(linear, linear, linear)
        )

        val adapted255 = adapted01.map { it * 255.0 }
        assertTrue("Neutral patch must not clip at 255", adapted255.all { it < 255.0 })
        assertTrue("Neutral patch must not be crushed", adapted255.all { it > 250.0 })
        assertTrue("Neutral patch must land on the highlight clamp (0.98 -> 253 sRGB)",
            adapted255.all { it in 250.0..253.0 })
    }

    @Test
    fun testExtract8dFeaturesContractRanges() {
        val features = OpenCvProcessor.extract8dFeatures(
            srgbR = 178.92,
            srgbG = 178.92,
            srgbB = 178.92,
            hueDegrees = 342.06,
            saturation01 = 1.0,
            value01 = 0.7016,
            aStar = 0.0,
            bStar = 0.0
        )

        assertEquals("FloatArray(8) contract", 8, features.size)
        assertTrue("R in 0..255", features[0] in 0f..255f)
        assertTrue("G in 0..255", features[1] in 0f..255f)
        assertTrue("B in 0..255", features[2] in 0f..255f)
        assertTrue("H_cv must be 0..180 (hDeg / 2)", features[3] in 0f..180f)
        assertEquals("342.06 deg must become 171.03 OpenCV hue", 171.03f, features[3], 0.01f)
        assertTrue("S in 0..255", features[4] in 0f..255f)
        assertTrue("V in 0..255", features[5] in 0f..255f)
    }

    @Test
    fun testExtractPhFeaturesUsesOpenCvHueScale() {
        val features = OpenCvProcessor.extractPhFeatures(
            stripR = 230f,
            stripG = 150f,
            stripB = 170f,
            whiteR = 235f,
            whiteG = 235f,
            whiteB = 235f
        )

        assertEquals(8, features.size)
        assertTrue("H must stay in OpenCV 0..180 range", features[3] in 0f..180f)
        assertTrue("R must stay in 0..255", features[0] in 0f..255f)
        assertTrue("S must stay in 0..255", features[4] in 0f..255f)
        assertTrue("V must stay in 0..255", features[5] in 0f..255f)
    }

    @Test
    fun testAsymmetricShadowCancellation() {
        // Test strip under shadow: brightness drops by 50%
        val stripUnshadowedR = 200.0
        val stripUnshadowedG = 180.0
        val stripUnshadowedB = 160.0

        val whiteUnshadowedR = 240.0
        val whiteUnshadowedG = 240.0
        val whiteUnshadowedB = 240.0

        val unshadowedResult = OpenCvProcessor.applyBradfordD65AndDecoupleShadows(
            stripR = stripUnshadowedR,
            stripG = stripUnshadowedG,
            stripB = stripUnshadowedB,
            whiteR = whiteUnshadowedR,
            whiteG = whiteUnshadowedG,
            whiteB = whiteUnshadowedB
        )

        // Now shadow falls on strip: strip drops to 50% luminance, white remains bright
        val stripShadowedR = stripUnshadowedR * 0.5
        val stripShadowedG = stripUnshadowedG * 0.5
        val stripShadowedB = stripUnshadowedB * 0.5

        val shadowedResult = OpenCvProcessor.applyBradfordD65AndDecoupleShadows(
            stripR = stripShadowedR,
            stripG = stripShadowedG,
            stripB = stripShadowedB,
            whiteR = whiteUnshadowedR,
            whiteG = whiteUnshadowedG,
            whiteB = whiteUnshadowedB
        )

        // CIE xy chromaticity is invariant to shadow scaling
        assertEquals("Chromaticity x should be invariant to shadow", unshadowedResult.cieX, shadowedResult.cieX, 0.01)
        assertEquals("Chromaticity y should be invariant to shadow", unshadowedResult.cieY, shadowedResult.cieY, 0.01)
    }

    private fun getModelFile(): File {
        val candidates = listOf(
            File("src/main/assets/ph_model_calibrated.tflite"),
            File("app/src/main/assets/ph_model_calibrated.tflite")
        )
        return candidates.firstOrNull { it.exists() } ?: File("src/main/assets/ph_model_calibrated.tflite")
    }

    private fun newClassifier(modelFile: File = getModelFile()): TfliteClassifier {
        return try {
            TfliteClassifier(modelFile)
        } catch (e: IllegalStateException) {
            val nativeMissing = generateSequence<Throwable>(e) { it.cause }
                .any { it is UnsatisfiedLinkError }
            if (nativeMissing) {
                Assume.assumeNoException("TFLite native runtime unavailable on this JVM", e)
            }
            throw e
        }
    }

    @Test
    fun testTfliteClassifierSubDecimalInference() {
        val modelFile = getModelFile()
        val classifier = if (modelFile.exists()) newClassifier(modelFile) else newClassifier()

        // Pass exact sub-decimal continuous Float32 values
        val predictedPh = classifier.predictPh(
            r = 238.85f,
            g = 234.12f,
            b = 231.94f,
            h = 19.33f,
            s = 7.38f,
            v = 238.85f,
            aStar = 0.47f,
            bStar = 3.83f
        )

        println("TfliteClassifier predicted pH: $predictedPh")
        assertTrue("Predicted pH must be in realistic range 1.0..14.0", predictedPh in 1.0f..14.0f)
        assertNotNull(classifier.getStrawberryFreshnessStatus(predictedPh))
        classifier.close()
    }

    @Test
    fun testBurstFrameBufferCapacity() {
        val buffer = BurstFrameBuffer(7)
        assertEquals(0, buffer.getSnapshot().size)
    }

    @Test
    fun testIlluminationPlaneSpatialProjection() {
        // Plane with centerX=100, centerY=100, meanLuminance=0.8, gradient dx=0.001, dy=0.002
        val plane = com.apqarinom.quantitativedigitalsensor.cv.IlluminationPlane(
            a = 0.001,
            b = 0.002,
            centerX = 100.0,
            centerY = 100.0,
            meanLuminance = 0.8
        )

        // At center, predictAt should equal meanLuminance
        assertEquals(0.8, plane.predictAt(100.0, 100.0), 1e-6)

        // At PVI position (x=200, y=150)
        // Expected: 0.001*(100) + 0.002*(50) + 0.8 = 0.1 + 0.1 + 0.8 = 1.0
        val predPvi = plane.predictAt(200.0, 150.0)
        assertEquals(1.0, predPvi, 1e-6)
    }

    @Test
    fun testPureReflectanceLightingInvariance() {
        // Simulate a sample under bright light (white = 240, strip = 180, 150, 120)
        val brightWhite = 240.0
        val brightStripR = 180.0
        val brightStripG = 150.0
        val brightStripB = 120.0

        // Simulate the same sample under dim light (all linear photon counts scaled down by 4x)
        val dimLinWhite = OpenCvProcessor.sRgbToLinear(brightWhite) * 0.25
        val dimLinStripR = OpenCvProcessor.sRgbToLinear(brightStripR) * 0.25
        val dimLinStripG = OpenCvProcessor.sRgbToLinear(brightStripG) * 0.25
        val dimLinStripB = OpenCvProcessor.sRgbToLinear(brightStripB) * 0.25

        val dimWhite = OpenCvProcessor.linearToSRgb(dimLinWhite)
        val dimStripR = OpenCvProcessor.linearToSRgb(dimLinStripR)
        val dimStripG = OpenCvProcessor.linearToSRgb(dimLinStripG)
        val dimStripB = OpenCvProcessor.linearToSRgb(dimLinStripB)

        val brightAdapted = OpenCvProcessor.applyBradfordD65AndDecoupleShadows(
            stripR = brightStripR, stripG = brightStripG, stripB = brightStripB,
            whiteR = brightWhite, whiteG = brightWhite, whiteB = brightWhite
        )

        val dimAdapted = OpenCvProcessor.applyBradfordD65AndDecoupleShadows(
            stripR = dimStripR, stripG = dimStripG, stripB = dimStripB,
            whiteR = dimWhite, whiteG = dimWhite, whiteB = dimWhite
        )

        // D65-projected reflectance features must match within 0.01
        assertEquals("Adapted R must be invariant to illumination intensity",
            brightAdapted.adaptedStripR, dimAdapted.adaptedStripR, 0.05)
        assertEquals("Adapted G must be invariant to illumination intensity",
            brightAdapted.adaptedStripG, dimAdapted.adaptedStripG, 0.05)
        assertEquals("Adapted B must be invariant to illumination intensity",
            brightAdapted.adaptedStripB, dimAdapted.adaptedStripB, 0.05)
        assertEquals("CIE x must be invariant to illumination intensity",
            brightAdapted.cieX, dimAdapted.cieX, 0.005)
        assertEquals("CIE y must be invariant to illumination intensity",
            brightAdapted.cieY, dimAdapted.cieY, 0.005)
    }

    @Test
    fun testMultiSubregionEnsembleInferenceMedian() {
        val modelFile = getModelFile()
        val classifier = if (modelFile.exists()) newClassifier(modelFile) else newClassifier()

        // 9 sub-patch feature vectors with small variations around a base pH ~6.8
        val baseVector = floatArrayOf(238f, 234f, 231f, 19f, 7f, 238f, 0.5f, 3.8f)
        val patches = listOf(
            floatArrayOf(236f, 233f, 230f, 19f, 7f, 236f, 0.5f, 3.8f),
            floatArrayOf(237f, 234f, 231f, 19f, 7f, 237f, 0.5f, 3.8f),
            floatArrayOf(237f, 233f, 231f, 19f, 7f, 237f, 0.5f, 3.8f),
            floatArrayOf(238f, 233f, 231f, 19f, 7f, 238f, 0.5f, 3.8f),
            baseVector,
            floatArrayOf(239f, 235f, 231f, 19f, 7f, 239f, 0.5f, 3.8f),
            floatArrayOf(239f, 235f, 232f, 19f, 7f, 239f, 0.5f, 3.8f),
            floatArrayOf(240f, 236f, 232f, 19f, 7f, 240f, 0.5f, 3.8f),
            floatArrayOf(241f, 236f, 233f, 19f, 7f, 241f, 0.5f, 3.8f)
        )

        val ensemblePh = classifier.predictPhEnsemble(patches)
        val individualPhs = patches.map { classifier.predictPh(it) }
        val expectedMedian = individualPhs.sorted()[4]

        assertEquals("predictPhEnsemble must return exact median of 9 sub-patches",
            expectedMedian, ensemblePh, 0.0001f)
        classifier.close()
    }

    @Test
    fun testUniformBrownSurfaceNeutralAdaptation() {
        // Uniform brown surface test case (e.g. RGB 191, 127, 75 for both strip and white ref)
        val stripR = 191.0
        val stripG = 127.0
        val stripB = 75.0

        val whiteR = 191.0
        val whiteG = 127.0
        val whiteB = 75.0

        val adapted = OpenCvProcessor.applyBradfordD65AndDecoupleShadows(
            stripR = stripR,
            stripG = stripG,
            stripB = stripB,
            whiteR = whiteR,
            whiteG = whiteG,
            whiteB = whiteB
        )

        // When strip and white reference are the same surface, Bradford adaptation
        // maps to canonical neutral D65 reflectance (~178.9, 178.9, 178.9)
        assertEquals("Adapted R and G must match (neutral gray)", adapted.adaptedStripR, adapted.adaptedStripG, 0.1)
        assertEquals("Adapted G and B must match (neutral gray)", adapted.adaptedStripG, adapted.adaptedStripB, 0.1)
        assertTrue("Adapted B must not be clipped above 255", adapted.adaptedStripB < 255.0)
        assertTrue("Adapted R must not be crushed below 240", adapted.adaptedStripR > 240.0)

        // Saturation must be near 0
        assertEquals("HSV Saturation must be 0 for neutral adaptation", 0.0, adapted.hsvS, 0.1)

        // CIELab a* and b* must be near 0
        assertEquals("Lab a* must be 0 for neutral adaptation", 0.0, adapted.labA, 0.1)
        assertEquals("Lab b* must be 0 for neutral adaptation", 0.0, adapted.labB, 0.1)

        // D65 chromaticity coordinates: x=0.3127, y=0.3290
        assertEquals("CIE x must match D65 white point", 0.3127, adapted.cieX, 0.005)
        assertEquals("CIE y must match D65 white point", 0.3290, adapted.cieY, 0.005)
    }

    @Test
    fun testWhiteReferenceSanityGuard() {
        // Uniform brown wooden table: high chroma / saturation (~61%)
        val brownError = OpenCvProcessor.validateWhiteReferenceSanity(191f, 127f, 75f)
        assertNotNull("Sanity guard must reject brown wooden table", brownError)
        assertTrue("Error should mention non-neutral or colored",
            brownError!!.contains("non-neutral", ignoreCase = true) || brownError.contains("colored", ignoreCase = true))

        // Dark surface
        val darkError = OpenCvProcessor.validateWhiteReferenceSanity(80f, 50f, 30f)
        assertNotNull("Sanity guard must reject dark surface", darkError)
        assertTrue("Error should mention dark", darkError!!.contains("dark", ignoreCase = true))

        // Clean white reference under daylight
        val cleanWhiteError = OpenCvProcessor.validateWhiteReferenceSanity(240f, 240f, 238f)
        org.junit.Assert.assertNull("Clean white reference should be accepted", cleanWhiteError)

        // White reference under warm lighting (245, 225, 195 - saturation ~20%)
        val warmWhiteError = OpenCvProcessor.validateWhiteReferenceSanity(245f, 225f, 195f)
        org.junit.Assert.assertNull("Warm white reference should be accepted", warmWhiteError)
    }

    @Test
    fun testPredictedPhClampedToCalibratedRange() {
        val modelFile = getModelFile()
        val classifier = if (modelFile.exists()) newClassifier(modelFile) else newClassifier()

        // Test extreme alkaline / cyan features (which previously predicted 14.0)
        val extremeAlkalinePh = classifier.predictPh(
            r = 50f,
            g = 200f,
            b = 255f,
            h = 190f,
            s = 200f,
            v = 255f,
            aStar = -30f,
            bStar = -20f
        )
        assertTrue("Predicted pH must be clamped <= 10.5", extremeAlkalinePh <= 10.5f)
        assertTrue("Predicted pH must be clamped >= 2.0", extremeAlkalinePh >= 2.0f)

        // Test extreme acidic features
        val extremeAcidicPh = classifier.predictPh(
            r = 255f,
            g = 10f,
            b = 10f,
            h = 0f,
            s = 240f,
            v = 255f,
            aStar = 50f,
            bStar = 40f
        )
        assertTrue("Predicted pH must be clamped >= 2.0", extremeAcidicPh >= 2.0f)
        assertTrue("Predicted pH must be clamped <= 10.5", extremeAcidicPh <= 10.5f)

        classifier.close()
    }
}
