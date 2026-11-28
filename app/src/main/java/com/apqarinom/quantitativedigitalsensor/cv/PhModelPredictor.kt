package com.apqarinom.quantitativedigitalsensor.cv

import android.content.Context
import androidx.compose.ui.graphics.Color
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

data class StrawberryFreshness(
    val label: String,
    val description: String,
    val color: Color
)

/**
 * Single source of truth for `ph_model_calibrated.tflite` inference.
 *
 * The model graph already contains the `SpectrophotometricFeatureLayer` (20 engineered
 * features) and the z-score standardisation constants, so the raw `FloatArray(8)`
 * `[R, G, B, H_cv(0..180), S_cv(0..255), V_cv(0..255), a*, b*]` is passed directly to
 * the interpreter with no external normalisation.
 *
 * There is deliberately no legacy Base64-weight fallback: if the asset cannot be
 * loaded, construction fails loudly with an [IllegalStateException] instead of running
 * mismatched obsolete weights.
 */
class PhModelPredictor : AutoCloseable {

    private val interpreter: Interpreter

    constructor(context: Context) {
        interpreter = loadFromAsset(context)
    }

    constructor(modelFile: File) {
        interpreter = loadFromFile(modelFile)
    }

    constructor(modelBuffer: ByteBuffer) {
        interpreter = createInterpreter(modelBuffer, "in-memory ByteBuffer")
    }

    constructor() {
        val candidates = listOf(
            File("src/main/assets/$MODEL_ASSET_NAME"),
            File("app/src/main/assets/$MODEL_ASSET_NAME"),
            File("../app/src/main/assets/$MODEL_ASSET_NAME")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: throw IllegalStateException(
                "Could not locate $MODEL_ASSET_NAME. Expected it in app/src/main/assets/."
            )
        interpreter = loadFromFile(file)
    }

    /**
     * Runs inference with the exact 8-element Float32 feature vector
     * `[R, G, B, H_cv, S_cv, V_cv, a*, b*]` on the `[1, 8]` input tensor and reads the
     * scalar `[1, 1]` pH output. No Kotlin-side standardisation is applied.
     */
    fun predictPh(features: FloatArray): Float {
        require(features.size == 8) {
            "Expected exactly 8 features, but received ${features.size}"
        }
        val input = Array(1) { features }
        val output = Array(1) { FloatArray(1) }
        interpreter.run(input, output)
        return output[0][0].coerceIn(2.0f, 10.5f)
    }

    fun getStrawberryFreshnessStatus(ph: Float): StrawberryFreshness {
        return when {
            ph < 3.85f -> StrawberryFreshness(
                label = "Fresh",
                description = "Optimal acidity and freshness. Strawberry quality is intact.",
                color = Color(0xFF00E676)
            )
            ph <= 4.35f -> StrawberryFreshness(
                label = "Near Spoilage",
                description = "Acidity declining. Early deterioration detected; consume soon.",
                color = Color(0xFFFFB300)
            )
            else -> StrawberryFreshness(
                label = "Spoiled",
                description = "Elevated pH detected. Microbial spoilage or decay present.",
                color = Color(0xFFFF5252)
            )
        }
    }

    override fun close() {
        interpreter.close()
    }

    companion object {
        const val MODEL_ASSET_NAME = "ph_model_calibrated.tflite"
        private const val TAG = "PhModelPredictor"

        private fun createInterpreter(buffer: ByteBuffer, source: String): Interpreter = try {
            Interpreter(buffer)
        } catch (t: Throwable) {
            throw IllegalStateException(
                "Failed to initialise the TFLite interpreter from $source. " +
                    "Verify that $MODEL_ASSET_NAME is a valid TFLite model and is packaged " +
                    "uncompressed (androidResources { noCompress += \"tflite\" }).",
                t
            )
        }

        private fun loadFromAsset(context: Context): Interpreter {
            val assetDescriptor = try {
                context.assets.openFd(MODEL_ASSET_NAME)
            } catch (t: Throwable) {
                throw IllegalStateException(
                    "Missing model asset assets/$MODEL_ASSET_NAME. " +
                        "Ensure it is stored uncompressed in app/src/main/assets/.",
                    t
                )
            }
            return try {
                FileInputStream(assetDescriptor.fileDescriptor).use { inputStream ->
                    val modelBuffer: MappedByteBuffer = inputStream.channel.map(
                        FileChannel.MapMode.READ_ONLY,
                        assetDescriptor.startOffset,
                        assetDescriptor.declaredLength
                    )
                    createInterpreter(modelBuffer, "assets/$MODEL_ASSET_NAME")
                }
            } catch (e: IllegalStateException) {
                throw e
            } catch (t: Throwable) {
                throw IllegalStateException(
                    "Failed to memory-map assets/$MODEL_ASSET_NAME.", t
                )
            } finally {
                assetDescriptor.close()
            }
        }

        private fun loadFromFile(modelFile: File): Interpreter {
            if (!modelFile.exists()) {
                throw IllegalStateException("Model file not found: ${modelFile.absolutePath}")
            }
            return try {
                FileInputStream(modelFile).use { inputStream ->
                    val modelBuffer: MappedByteBuffer = inputStream.channel.map(
                        FileChannel.MapMode.READ_ONLY,
                        0,
                        modelFile.length()
                    )
                    createInterpreter(modelBuffer, modelFile.absolutePath)
                }
            } catch (e: IllegalStateException) {
                throw e
            } catch (t: Throwable) {
                throw IllegalStateException(
                    "Failed to memory-map ${modelFile.absolutePath}", t
                )
            }
        }
    }
}
