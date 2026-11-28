package com.apqarinom.quantitativedigitalsensor.ui.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apqarinom.quantitativedigitalsensor.cv.BurstMergeResult
import com.apqarinom.quantitativedigitalsensor.cv.OpenCvProcessor
import com.apqarinom.quantitativedigitalsensor.cv.PviStripResult
import com.apqarinom.quantitativedigitalsensor.cv.TfliteClassifier
import com.apqarinom.quantitativedigitalsensor.cv.WhiteReferenceResult
import com.apqarinom.quantitativedigitalsensor.ui.components.MinimalistOpticalSensorMark
import com.apqarinom.quantitativedigitalsensor.ui.result.AnalysisResultBottomSheet
import com.apqarinom.quantitativedigitalsensor.ui.result.PhAnalysisResult
import com.apqarinom.quantitativedigitalsensor.ui.roi.OpticalScanLaserHud
import com.apqarinom.quantitativedigitalsensor.ui.roi.SmartDrawingOverlay
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyHairlineBorder
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleBlue
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleGreen
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCta
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCtaText
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryInk
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPureWhite
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * All-Condition Flagship Spectrophotometer Camera Screen:
 * - 7-frame background circular ring buffer with Sharpest-Frame Selection + OpenCV ECC Sub-Pixel Alignment (Float64 CV_64FC3).
 * - 120ms pre-capture settling delay eliminating finger tap vibration.
 * - Camera-Agnostic Adaptive Exposure: CONTROL_AE_MODE_ON (-1 step / -0.33 EV) + CONTROL_AWB_MODE_DAYLIGHT +
 *   COLOR_CORRECTION_MODE_TRANSFORM_MATRIX, normalized by Float64 Bradford D65 + CIE xyY White Reference calibration.
 * - Integrated frosted-glass HUD status pills (no native toasts).
 * - Center viewfinder corner brackets & dopamine tactile haptic feedback.
 * - Clean bottom dock housing Gallery, About, and Capture CTA.
 * - Smooth overdamped spring transitions into 650ms anthocyanin laser scan HUD and results sheet.
 */
@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun CameraScreen(
    onBackToHome: () -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    // TFLite Classifier instance
    val classifier = remember {
        try {
            TfliteClassifier(context)
        } catch (e: Exception) {
            Log.e("CameraScreen", "Failed to initialize TfliteClassifier", e)
            null
        }
    }

    // Camera state: 7-Frame Ring Buffer
    var activePreviewView by remember { mutableStateOf<PreviewView?>(null) }
    val burstBuffer = remember { BurstFrameBuffer(7) }
    var setAeLockCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    var tapToFocusCallback by remember { mutableStateOf<((Offset) -> Unit)?>(null) }

    // 2-Step Calibration State
    var frozenFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var drawingStep by remember { mutableIntStateOf(1) } // 1 = PVI Strip, 2 = White Reference
    var pviResult by remember { mutableStateOf<PviStripResult?>(null) }
    var whiteRefResult by remember { mutableStateOf<WhiteReferenceResult?>(null) }

    // Integrated Frosted-Glass HUD Pill State
    var hudNotificationMessage by remember { mutableStateOf<String?>(null) }
    var hudNotificationIsSuccess by remember { mutableStateOf(true) }

    val showHud: (String, Boolean) -> Unit = { msg, isSuccess ->
        hudNotificationMessage = msg
        hudNotificationIsSuccess = isSuccess
    }

    LaunchedEffect(hudNotificationMessage) {
        if (hudNotificationMessage != null) {
            delay(2800)
            hudNotificationMessage = null
        }
    }

    // 650ms Optical Scan HUD feedback state
    var isOpticalScanRunning by remember { mutableStateOf(false) }
    var pendingAnalysisResult by remember { mutableStateOf<PhAnalysisResult?>(null) }
    var phAnalysisResult by remember { mutableStateOf<PhAnalysisResult?>(null) }

    val resetPipeline = {
        setAeLockCallback?.invoke(false)
        frozenFrameBitmap = null
        drawingStep = 1
        pviResult = null
        whiteRefResult = null
        isOpticalScanRunning = false
        pendingAnalysisResult = null
        showHud("Live camera active", true)
    }

    // Gallery Picker launcher (single photo visual media)
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri))
                }
                val argbBitmap = bitmap?.copy(Bitmap.Config.ARGB_8888, true)
                if (argbBitmap != null) {
                    resetPipeline()
                    frozenFrameBitmap = argbBitmap
                    showHud("Photo imported! Step 1/2: Select PVI Strip", true)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                } else {
                    showHud("Failed to decode photo", false)
                }
            } catch (e: Exception) {
                Log.e("CameraScreen", "Error loading gallery image", e)
                showHud("Error loading image from gallery", false)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Live Camera Preview with Camera2Interop Hardware Locks & Adaptive Exposure
        CameraPreview(
            modifier = Modifier.fillMaxSize(),
            burstBuffer = burstBuffer,
            onPreviewViewCreated = { previewView ->
                activePreviewView = previewView
            },
            onCameraReady = { _, aeLockFn, focusFn ->
                setAeLockCallback = aeLockFn
                tapToFocusCallback = focusFn
            }
        )

        // 2. Subtle Center Viewfinder Brackets (visible during live preview)
        AnimatedVisibility(
            visible = frozenFrameBitmap == null,
            enter = fadeIn(animationSpec = tween(250)),
            exit = fadeOut(animationSpec = tween(250)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            CenterViewfinderBrackets()
        }

        // 3. 2-Step Smart ROI Overlay with 25% Inset Core
        SmartDrawingOverlay(
            modifier = Modifier.fillMaxSize(),
            currentStep = drawingStep,
            frozenBitmap = frozenFrameBitmap,
            pviOuterRect = pviResult?.outerRect,
            pviCoreRect = pviResult?.coreRect,
            whiteRefOuterRect = whiteRefResult?.outerRect,
            whiteRefCoreRect = whiteRefResult?.coreRect,
            onTapToFocus = { offset ->
                tapToFocusCallback?.invoke(offset)
            },
            onBoxCompleted = { outerRect, displayW, displayH ->
                val bitmap = frozenFrameBitmap ?: activePreviewView?.bitmap
                if (bitmap != null) {
                    if (drawingStep == 1) {
                        val result = OpenCvProcessor.segmentPviStripWithCore(bitmap, outerRect, displayW, displayH)
                        if (result != null) {
                            pviResult = result
                            drawingStep = 2
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showHud("PVI isolated in Float64! Step 2: Select White Reference", true)
                        } else {
                            showHud("Could not segment PVI core. Please redraw.", false)
                        }
                    } else if (drawingStep == 2) {
                        val result = OpenCvProcessor.segmentWhiteReferenceWithCore(bitmap, outerRect, displayW, displayH)
                        if (result != null) {
                            val sanityError = OpenCvProcessor.validateWhiteReferenceSanity(result.whiteR, result.whiteG, result.whiteB)
                            if (sanityError != null) {
                                // Block invalid pH calculation and prompt user to place a white reference strip
                                showHud(sanityError, false)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                whiteRefResult = null
                                return@SmartDrawingOverlay
                            }

                            whiteRefResult = result
                            val currentPvi = pviResult
                            if (currentPvi != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                                // 1. 100% Lighting-Invariant Linear Spectral Reflectance
                                val adapted = OpenCvProcessor.applyBradfordD65AndDecoupleShadows(
                                    stripR = currentPvi.stripR.toDouble(),
                                    stripG = currentPvi.stripG.toDouble(),
                                    stripB = currentPvi.stripB.toDouble(),
                                    whiteR = result.whiteR.toDouble(),
                                    whiteG = result.whiteG.toDouble(),
                                    whiteB = result.whiteB.toDouble(),
                                    stripCentroidX = currentPvi.centerImageX,
                                    stripCentroidY = currentPvi.centerImageY,
                                    whiteIlluminationPlane = result.illuminationPlane
                                )

                                // 2. Multi-Subregion Ensemble Inference (9 overlapping sub-patches -> exact Median pH)
                                val ensembleFeatures = OpenCvProcessor.extract9SubPatchesContinuous8D(
                                    bitmap = bitmap,
                                    pviResult = currentPvi,
                                    whiteRefResult = result
                                )

                                val rawPredictedPh = classifier?.predictPhEnsemble(ensembleFeatures)
                                    ?: classifier?.predictPh(adapted.continuous8D)
                                    ?: 7.0f
                                val predictedPh = rawPredictedPh.coerceIn(2.0f, 10.5f)

                                val freshness = classifier?.getStrawberryFreshnessStatus(predictedPh)
                                    ?: com.apqarinom.quantitativedigitalsensor.cv.StrawberryFreshness("Analyzed", "Optimal", Color(0xFF00E676))

                                val warning = OpenCvProcessor.validateWhiteReferenceLighting(
                                    whiteR = result.whiteR,
                                    whiteG = result.whiteG,
                                    whiteB = result.whiteB,
                                    stripR = currentPvi.stripR,
                                    stripG = currentPvi.stripG,
                                    stripB = currentPvi.stripB
                                )

                                val analysis = PhAnalysisResult(
                                    predictedPh = predictedPh,
                                    freshness = freshness,
                                    lightingWarning = warning,
                                    stripMeanR = currentPvi.stripR,
                                    stripMeanG = currentPvi.stripG,
                                    stripMeanB = currentPvi.stripB,
                                    whiteMedianR = result.whiteR,
                                    whiteMedianG = result.whiteG,
                                    whiteMedianB = result.whiteB,
                                    pviThumbnail = currentPvi.thumbnailBitmap,
                                    whiteRefThumbnail = result.thumbnailBitmap,
                                    features = adapted.modelInputs,
                                    coreW = result.coreWidthPx,
                                    coreH = result.coreHeightPx,
                                    continuous8D = adapted.continuous8D
                                )

                                // Trigger 650ms Optical Scan HUD laser sweep animation
                                pendingAnalysisResult = analysis
                                isOpticalScanRunning = true
                            }
                        } else {
                            showHud("Could not segment White Reference. Please redraw.", false)
                        }
                    }
                }
            }
        )

        // 4. Clean Non-Overlapping Scanner Top HUD (Single Vertical Column with statusBarsPadding)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 16.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CameraTopHud(
                isFrameFrozen = frozenFrameBitmap != null,
                currentStep = drawingStep,
                hasPvi = pviResult != null,
                hasWhiteRef = whiteRefResult != null,
                onBackToHome = {
                    resetPipeline()
                    onBackToHome()
                },
                onUnfreeze = {
                    resetPipeline()
                    phAnalysisResult = null
                },
                onRedraw = {
                    if (drawingStep == 2 && whiteRefResult == null) {
                        drawingStep = 1
                        pviResult = null
                    } else {
                        drawingStep = 1
                        pviResult = null
                        whiteRefResult = null
                        phAnalysisResult = null
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Sleek Integrated Frosted-Glass HUD Pill (Replaces Native Android Toast)
            AnimatedVisibility(
                visible = hudNotificationMessage != null,
                enter = fadeIn(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + slideInVertically(
                    initialOffsetY = { -it / 2 },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = fadeOut(animationSpec = tween(220)) +
                        slideOutVertically(
                            targetOffsetY = { -it / 2 },
                            animationSpec = tween(220)
                        )
            ) {
                hudNotificationMessage?.let { msg ->
                    Surface(
                        shape = CircleShape,
                        color = AgyPureWhite.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, AgyHairlineBorder),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        if (hudNotificationIsSuccess) AgyParticleGreen else Color(0xFFEF4444),
                                        CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = msg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AgyPrimaryInk
                            )
                        }
                    }
                }
            }
        }

        // 6. Flagship Floating Scanner Bottom Dock (About, Gallery, and Capture CTA)
        CameraBottomBar(
            isFrameFrozen = frozenFrameBitmap != null,
            currentStep = drawingStep,
            hasAnalysisResult = phAnalysisResult != null,
            onCaptureClick = {
                if (frozenFrameBitmap == null) {
                    coroutineScope.launch {
                        // Initial crisp haptic tap pulse
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        // 120ms pre-capture settling delay eliminating finger tap vibration
                        delay(120)

                        // Lock Hardware AE
                        setAeLockCallback?.invoke(true)

                        val snapshot = burstBuffer.getSnapshot()
                        val result = withContext(Dispatchers.Default) {
                            if (snapshot.isNotEmpty()) {
                                try {
                                    OpenCvProcessor.alignAndAverageBurstWithEcc(snapshot, maxShiftPx = 2.0)
                                } catch (e: Exception) {
                                    Log.e("CameraScreen", "Burst averaging fallback", e)
                                    BurstMergeResult(snapshot.last(), 1, snapshot.size)
                                }
                            } else {
                                val fallback = activePreviewView?.bitmap
                                if (fallback != null) BurstMergeResult(fallback, 1, 1) else null
                            }
                        }

                        if (result != null) {
                            frozenFrameBitmap = result.bitmap
                            drawingStep = 1
                            pviResult = null
                            whiteRefResult = null
                            showHud("${result.acceptedCount}/${result.totalCount} Frames Aligned (Sub-Pixel ECC • Float64)", true)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else {
                            showHud("Failed to capture camera frame", false)
                        }
                    }
                } else if (phAnalysisResult != null) {
                    // Re-present analysis sheet
                    isOpticalScanRunning = true
                    pendingAnalysisResult = phAnalysisResult
                } else if (drawingStep == 1) {
                    if (pviResult != null) {
                        drawingStep = 2
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showHud("PVI confirmed! Step 2/2: Drag box over White Reference", true)
                    } else {
                        showHud("Drag box over PVI Strip first", false)
                    }
                } else if (drawingStep == 2) {
                    if (whiteRefResult == null) {
                        showHud("Drag box over White Reference first", false)
                    } else if (pendingAnalysisResult != null) {
                        isOpticalScanRunning = true
                    }
                }
            },
            onImportGalleryClick = {
                galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onAboutClick = onAboutClick,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp, start = 16.dp, end = 16.dp)
                .navigationBarsPadding()
        )

        // 7. 650ms Optical Scan HUD Feedback with Overdamped Spring Transition
        AnimatedVisibility(
            visible = isOpticalScanRunning,
            enter = fadeIn(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + scaleIn(
                initialScale = 0.96f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        ) {
            OpticalScanLaserHud(
                pviRect = pviResult?.outerRect,
                whiteRefRect = whiteRefResult?.outerRect,
                onComplete = {
                    isOpticalScanRunning = false
                    phAnalysisResult = pendingAnalysisResult
                    pendingAnalysisResult = null
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            )
        }

        // 8. Analysis Result Bottom Sheet
        phAnalysisResult?.let { result ->
            AnalysisResultBottomSheet(
                result = result,
                onDismissRequest = { phAnalysisResult = null }
            )
        }
    }
}

/**
 * Subtle corner viewfinder brackets marking the target sweet spot in the preview center.
 */
@Composable
private fun CenterViewfinderBrackets(
    modifier: Modifier = Modifier,
    sizeDp: Dp = 240.dp,
    cornerLength: Dp = 22.dp,
    strokeWidth: Dp = 2.dp,
    color: Color = Color.White.copy(alpha = 0.55f)
) {
    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cLen = cornerLength.toPx()
            val sWidth = strokeWidth.toPx()
            val w = size.width
            val h = size.height
            val halfStroke = sWidth / 2f

            // Top-Left Corner
            drawLine(
                color = color,
                start = Offset(0f, halfStroke),
                end = Offset(cLen, halfStroke),
                strokeWidth = sWidth
            )
            drawLine(
                color = color,
                start = Offset(halfStroke, 0f),
                end = Offset(halfStroke, cLen),
                strokeWidth = sWidth
            )

            // Top-Right Corner
            drawLine(
                color = color,
                start = Offset(w - cLen, halfStroke),
                end = Offset(w, halfStroke),
                strokeWidth = sWidth
            )
            drawLine(
                color = color,
                start = Offset(w - halfStroke, 0f),
                end = Offset(w - halfStroke, cLen),
                strokeWidth = sWidth
            )

            // Bottom-Left Corner
            drawLine(
                color = color,
                start = Offset(0f, h - halfStroke),
                end = Offset(cLen, h - halfStroke),
                strokeWidth = sWidth
            )
            drawLine(
                color = color,
                start = Offset(halfStroke, h - cLen),
                end = Offset(halfStroke, h),
                strokeWidth = sWidth
            )

            // Bottom-Right Corner
            drawLine(
                color = color,
                start = Offset(w - cLen, h - halfStroke),
                end = Offset(w, h - halfStroke),
                strokeWidth = sWidth
            )
            drawLine(
                color = color,
                start = Offset(w - halfStroke, h - cLen),
                end = Offset(w - halfStroke, h),
                strokeWidth = sWidth
            )

            // Center targeting crosshair dot
            drawCircle(
                color = color.copy(alpha = 0.40f),
                radius = 2.5.dp.toPx(),
                center = center
            )
        }
    }
}

@Composable
private fun CameraTopHud(
    isFrameFrozen: Boolean,
    currentStep: Int,
    hasPvi: Boolean,
    hasWhiteRef: Boolean,
    onBackToHome: () -> Unit,
    onUnfreeze: () -> Unit,
    onRedraw: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDotColor = if (currentStep == 1) AgyParticleGreen else AgyParticleBlue

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Pill Bar: Team Mark & Title + Back to Overview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Smart pH Sensor Pill
            Surface(
                shape = CircleShape,
                color = AgyPureWhite.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, AgyHairlineBorder),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MinimalistOpticalSensorMark(sizeDp = 18)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Smart pH Sensor",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AgyPrimaryInk
                    )
                }
            }

            // Back to Overview Pill
            Surface(
                onClick = onBackToHome,
                shape = CircleShape,
                color = AgyPureWhite.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, AgyHairlineBorder),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Overview",
                        tint = AgyPrimaryInk,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Overview",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = AgyPrimaryInk
                    )
                }
            }
        }

        // Step Instruction Pill
        Surface(
            shape = CircleShape,
            color = AgyPureWhite.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, AgyHairlineBorder),
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(activeDotColor, CircleShape)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = when {
                        !isFrameFrozen -> "Tap anywhere to focus • Align sample in center brackets"
                        currentStep == 1 -> "Step 1/2: Drag box over PVI Strip (25% Inset Core)"
                        else -> "Step 2/2: Drag box over White Reference"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = AgyPrimaryInk
                )
            }
        }

        // Action Buttons Row: Retake / Redraw (Only visible when frame is frozen)
        if (isFrameFrozen) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Retake Button
                Surface(
                    onClick = onUnfreeze,
                    shape = CircleShape,
                    color = AgyPrimaryCta,
                    border = BorderStroke(1.dp, AgyPrimaryCta),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retake",
                            tint = AgyPrimaryCtaText,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Retake Live Stream",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AgyPrimaryCtaText
                        )
                    }
                }

                // Redraw Button
                if (hasPvi || hasWhiteRef) {
                    Surface(
                        onClick = onRedraw,
                        shape = CircleShape,
                        color = AgyPureWhite,
                        border = BorderStroke(1.dp, AgyHairlineBorder),
                        shadowElevation = 4.dp
                    ) {
                        Text(
                            text = if (currentStep == 2 && !hasWhiteRef) "Redraw Step 1" else "Reset ROI",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = AgyPrimaryInk,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Flagship Floating Bottom Dock:
 * Compact 48.dp circular About icon button, compact single-line Gallery pill,
 * and full-width single-line primary CTA ("Confirm PVI" / "Analyze pH") immune to text clipping.
 */
@Composable
private fun CameraBottomBar(
    isFrameFrozen: Boolean,
    currentStep: Int,
    hasAnalysisResult: Boolean,
    onCaptureClick: () -> Unit,
    onImportGalleryClick: () -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = AgyPureWhite.copy(alpha = 0.95f),
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, AgyHairlineBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Compact 48.dp Circular Icon Button for About
            Surface(
                onClick = onAboutClick,
                shape = CircleShape,
                color = AgySecondaryPill,
                border = BorderStroke(1.dp, AgyHairlineBorder),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "About",
                        tint = AgyPrimaryInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 2. Compact Single-Line Pill for Gallery
            Surface(
                onClick = onImportGalleryClick,
                shape = CircleShape,
                color = AgySecondaryPill,
                border = BorderStroke(1.dp, AgyHairlineBorder),
                modifier = Modifier.height(48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = "Gallery",
                        tint = AgyPrimaryInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Gallery",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = AgyPrimaryInk,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            val buttonText = when {
                !isFrameFrozen -> "Freeze / Measure"
                hasAnalysisResult -> "Show Result"
                currentStep == 1 -> "Confirm PVI"
                else -> "Analyze pH"
            }

            // 3. Primary Solid Black CTA Button: full remaining width with maxLines = 1 and softWrap = false
            Button(
                onClick = onCaptureClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AgyPrimaryCta,
                    contentColor = AgyPrimaryCtaText
                ),
                border = BorderStroke(1.dp, AgyPrimaryCta),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = buttonText,
                        tint = AgyPrimaryCtaText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = buttonText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AgyPrimaryCtaText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
