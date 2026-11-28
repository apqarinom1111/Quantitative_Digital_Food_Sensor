package com.apqarinom.quantitativedigitalsensor

import com.apqarinom.quantitativedigitalsensor.cv.OpenCvProcessor
import com.apqarinom.quantitativedigitalsensor.cv.PhModelPredictor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File

class PhModelPredictionTest {

    private fun getModelFile(): File {
        val candidates = listOf(
            File("src/main/assets/ph_model_calibrated.tflite"),
            File("app/src/main/assets/ph_model_calibrated.tflite")
        )
        return candidates.firstOrNull { it.exists() } ?: File("src/main/assets/ph_model_calibrated.tflite")
    }

    private fun newPredictor(modelFile: File = getModelFile()): PhModelPredictor {
        return try {
            PhModelPredictor(modelFile)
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
    fun testAssetModelFileExists() {
        val modelFile = getModelFile()
        assertTrue("ph_model_calibrated.tflite should exist in src/main/assets", modelFile.exists())
        assertTrue("ph_model_calibrated.tflite should be non-empty", modelFile.length() > 1000)
    }

    @Test
    fun testNeutralGrayControlPredictsApprox7Point22() {
        val modelFile = getModelFile()
        val predictor = newPredictor(getModelFile())

        // Neutral gray control strip RGB(221, 217, 215) with standard filter paper white reference
        val features = OpenCvProcessor.extractPhFeatures(
            stripR = 221f,
            stripG = 217f,
            stripB = 215f,
            whiteR = 236f,
            whiteG = 234f,
            whiteB = 232f
        )
        assertEquals("Feature array must have exactly 8 elements", 8, features.size)

        val predictedPh = predictor.predictPh(features)
        println("Predicted pH for neutral gray (221, 217, 215): $predictedPh")

        // Must predict in the expected neutral range ~7.0–7.4 (target ~7.22) and NOT clamp to 1.00
        assertTrue("Neutral gray pH ($predictedPh) must be >= 7.0 and <= 7.4", predictedPh in 7.0f..7.4f)
        assertTrue("Neutral gray pH must not clamp to 1.00", predictedPh > 1.05f)
        predictor.close()
    }

    @Test
    fun testAcidicAndAlkalinePredictionsSpanFullRange() {
        val modelFile = getModelFile()
        val predictor = newPredictor(getModelFile())

        // Acidic anthocyanin strip (reddish/pink hue)
        val acidicFeatures = OpenCvProcessor.extractPhFeatures(
            stripR = 230f,
            stripG = 150f,
            stripB = 170f,
            whiteR = 235f,
            whiteG = 235f,
            whiteB = 235f
        )
        val acidicPh = predictor.predictPh(acidicFeatures)
        println("Predicted pH for acidic sample: $acidicPh")
        assertTrue("Acidic sample pH ($acidicPh) should be < 3.85 (fresh strawberry / acidic window)", acidicPh < 3.85f)
        assertEquals("Fresh", predictor.getStrawberryFreshnessStatus(acidicPh).label)

        // Alkaline anthocyanin strip (greenish hue)
        val alkalineFeatures = OpenCvProcessor.extractPhFeatures(
            stripR = 160f,
            stripG = 200f,
            stripB = 150f,
            whiteR = 235f,
            whiteG = 235f,
            whiteB = 235f
        )
        val alkalinePh = predictor.predictPh(alkalineFeatures)
        println("Predicted pH for alkaline sample: $alkalinePh")
        assertTrue("Alkaline sample pH ($alkalinePh) should be > 7.5", alkalinePh > 7.5f)
        assertEquals("Spoiled", predictor.getStrawberryFreshnessStatus(alkalinePh).label)

        predictor.close()
    }

    @Test
    fun testStrawberryFreshnessThresholds() {
        val predictor = newPredictor(getModelFile())
        assertEquals("Fresh", predictor.getStrawberryFreshnessStatus(3.2f).label)
        assertEquals("Fresh", predictor.getStrawberryFreshnessStatus(3.84f).label)
        assertEquals("Near Spoilage", predictor.getStrawberryFreshnessStatus(3.85f).label)
        assertEquals("Near Spoilage", predictor.getStrawberryFreshnessStatus(4.35f).label)
        assertEquals("Spoiled", predictor.getStrawberryFreshnessStatus(4.36f).label)
        assertEquals("Spoiled", predictor.getStrawberryFreshnessStatus(7.2f).label)
        predictor.close()
    }
}
