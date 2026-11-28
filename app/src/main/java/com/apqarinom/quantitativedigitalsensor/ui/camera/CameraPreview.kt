package com.apqarinom.quantitativedigitalsensor.ui.camera

import android.graphics.Bitmap
import android.hardware.camera2.CaptureRequest
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.ArrayDeque
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Thread-safe circular ring buffer holding the last 7 live camera frames for Float64 burst averaging.
 */
class BurstFrameBuffer(private val capacity: Int = 7) {
    private val buffer = ArrayDeque<Bitmap>(capacity)
    private val lock = Any()

    fun addFrame(bitmap: Bitmap) {
        synchronized(lock) {
            if (buffer.size >= capacity) {
                buffer.removeFirst()
            }
            buffer.addLast(bitmap)
        }
    }

    fun getSnapshot(): List<Bitmap> {
        synchronized(lock) {
            return buffer.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
    }
}

/**
 * Stateful composable wrapping CameraX PreviewView with Camera2Interop hardware locks:
 * - CONTROL_AE_MODE_ON with -1 step (-0.33 EV) negative exposure compensation
 * - CONTROL_AWB_MODE_DAYLIGHT
 * - COLOR_CORRECTION_MODE_TRANSFORM_MATRIX
 * - EDGE_MODE_OFF
 * - Tap-to-focus / metering
 * - AE_LOCK toggle during capture
 * - Background 7-frame ImageAnalysis circular ring buffer.
 */
@OptIn(ExperimentalCamera2Interop::class)
@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    cameraSelector: CameraSelector = CameraSelector.DEFAULT_BACK_CAMERA,
    scaleType: PreviewView.ScaleType = PreviewView.ScaleType.FILL_CENTER,
    burstBuffer: BurstFrameBuffer = remember { BurstFrameBuffer(7) },
    onPreviewViewCreated: (PreviewView) -> Unit = {},
    onCameraReady: (Camera, (Boolean) -> Unit, ((Offset) -> Unit)) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val previewView = remember {
        PreviewView(context).apply {
            this.scaleType = scaleType
            onPreviewViewCreated(this)
        }
    }

    DisposableEffect(lifecycleOwner, cameraSelector) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor: Executor = ContextCompat.getMainExecutor(context)
        val analysisExecutor = Executors.newSingleThreadExecutor()

        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()

                // 1. Preview with Camera2Interop Hardware Locks & Adaptive Exposure
                val previewBuilder = Preview.Builder()
                val previewExtender = Camera2Interop.Extender(previewBuilder)
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_ON
                )
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION,
                    -1
                )
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AWB_MODE,
                    CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
                )
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.COLOR_CORRECTION_MODE,
                    CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX
                )
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.EDGE_MODE,
                    CaptureRequest.EDGE_MODE_OFF
                )

                val preview = previewBuilder.build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                // 2. ImageAnalysis with 7-Frame Burst Ring Buffer & Hardware Locks
                val analysisBuilder = ImageAnalysis.Builder()
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)

                val analysisExtender = Camera2Interop.Extender(analysisBuilder)
                analysisExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_ON
                )
                analysisExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION,
                    -1
                )
                analysisExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AWB_MODE,
                    CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
                )
                analysisExtender.setCaptureRequestOption(
                    CaptureRequest.COLOR_CORRECTION_MODE,
                    CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX
                )
                analysisExtender.setCaptureRequestOption(
                    CaptureRequest.EDGE_MODE,
                    CaptureRequest.EDGE_MODE_OFF
                )

                val imageAnalysis = analysisBuilder.build()
                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    try {
                        val bmp = imageProxy.toBitmap()
                        val rotation = imageProxy.imageInfo.rotationDegrees
                        val finalBmp = if (rotation != 0) {
                            val matrix = android.graphics.Matrix()
                            matrix.postRotate(rotation.toFloat())
                            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                        } else {
                            bmp
                        }
                        burstBuffer.addFrame(finalBmp)
                    } catch (e: Exception) {
                        Log.e("CameraPreview", "Error buffering burst frame", e)
                    } finally {
                        imageProxy.close()
                    }
                }

                cameraProvider.unbindAll()

                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )

                // Enable camera-agnostic adaptive exposure (-1 step / -0.33 EV compensation)
                try {
                    val exposureState = camera.cameraInfo.exposureState
                    if (exposureState.isExposureCompensationSupported) {
                        val range = exposureState.exposureCompensationRange
                        val targetIndex = (-1).coerceIn(range.lower, range.upper)
                        camera.cameraControl.setExposureCompensationIndex(targetIndex)
                        Log.d("CameraPreview", "Applied adaptive exposure compensation index $targetIndex (step=${exposureState.exposureCompensationStep})")
                    }
                } catch (e: Exception) {
                    Log.w("CameraPreview", "Could not set exposure compensation index on CameraControl", e)
                }

                // AE Lock toggle helper
                val setAeLock: (Boolean) -> Unit = { locked ->
                    try {
                        val camera2Control = Camera2CameraControl.from(camera.cameraControl)
                        val options = CaptureRequestOptions.Builder()
                            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, locked)
                            .build()
                        camera2Control.setCaptureRequestOptions(options)
                        Log.d("CameraPreview", "Hardware AE_LOCK set to: $locked")
                    } catch (e: Exception) {
                        Log.e("CameraPreview", "Error setting AE_LOCK", e)
                    }
                }

                // Tap-to-focus and metering helper
                val tapToFocus: (Offset) -> Unit = { offset ->
                    try {
                        val factory = previewView.meteringPointFactory
                        val point = factory.createPoint(offset.x, offset.y)
                        val action = FocusMeteringAction.Builder(
                            point,
                            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                        ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
                        camera.cameraControl.startFocusAndMetering(action)
                        Log.d("CameraPreview", "Tap-to-focus triggered at ($point.x, $point.y)")
                    } catch (e: Exception) {
                        Log.e("CameraPreview", "Error triggering focus/metering", e)
                    }
                }

                onCameraReady(camera, setAeLock, tapToFocus)

            } catch (exc: Exception) {
                Log.e("CameraPreview", "Camera binding failed", exc)
            }
        }, executor)

        onDispose {
            try {
                analysisExecutor.shutdown()
                val cameraProvider = cameraProviderFuture.get()
                cameraProvider.unbindAll()
            } catch (exc: Exception) {
                Log.e("CameraPreview", "Error unbinding camera on dispose", exc)
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier.fillMaxSize()
    )
}
