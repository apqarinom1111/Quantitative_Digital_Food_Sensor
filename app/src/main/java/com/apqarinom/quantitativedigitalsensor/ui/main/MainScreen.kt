package com.apqarinom.quantitativedigitalsensor.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.apqarinom.quantitativedigitalsensor.cv.AnalysisResult
import com.apqarinom.quantitativedigitalsensor.cv.OpenCvProcessor
import com.apqarinom.quantitativedigitalsensor.cv.PhModelPredictor
import com.apqarinom.quantitativedigitalsensor.cv.PviStripResult
import com.apqarinom.quantitativedigitalsensor.cv.WhiteReferenceResult
import com.apqarinom.quantitativedigitalsensor.ui.about.AboutDialog
import com.apqarinom.quantitativedigitalsensor.ui.camera.CameraPreview
import com.apqarinom.quantitativedigitalsensor.ui.camera.CameraScreen
import com.apqarinom.quantitativedigitalsensor.ui.components.AntigravityDualColumnBracketsSection
import com.apqarinom.quantitativedigitalsensor.ui.components.AntigravityFloatingIconWaveSection
import com.apqarinom.quantitativedigitalsensor.ui.components.AntigravityHeroSection
import com.apqarinom.quantitativedigitalsensor.ui.components.MinimalistOpticalSensorMark
import com.apqarinom.quantitativedigitalsensor.ui.components.StickyTopNavbar
import com.apqarinom.quantitativedigitalsensor.ui.particles.AntigravityParticleCanvas
import com.apqarinom.quantitativedigitalsensor.ui.particles.ParticleMorphTarget
import com.apqarinom.quantitativedigitalsensor.ui.result.AnalysisResultBottomSheet
import com.apqarinom.quantitativedigitalsensor.ui.result.PhAnalysisResult
import com.apqarinom.quantitativedigitalsensor.ui.roi.RoiOverlay
import com.apqarinom.quantitativedigitalsensor.ui.roi.SmartDrawingOverlay
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyHairlineBorder
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleBlue
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleCyan
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleGreen
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticlePurple
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCta
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCtaText
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryInk
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPureWhite
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryMutedGray
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryPill
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySoftNeutralCard
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Strictly enforce Left-to-Right layout direction globally
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        // Initialize OpenCV
        LaunchedEffect(Unit) {
            OpenCvProcessor.initOpenCV()
        }

        // Initialize TFLite Predictor
        val predictor = remember {
            try {
                PhModelPredictor(context)
            } catch (e: Exception) {
                null
            }
        }

        DisposableEffect(predictor) {
            onDispose {
                predictor?.close()
            }
        }

        // Camera permission state
        var hasCameraPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            )
        }

        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            hasCameraPermission = isGranted
            if (!isGranted) {
                Toast.makeText(context, "Camera permission is required to analyze pH sensor film", Toast.LENGTH_LONG).show()
            }
        }

        // View Mode: Editorial Landing vs Active Camera Scanner HUD
        var isScannerActive by remember { mutableStateOf(false) }

        // Camera & ROI state
        var activePreviewView by remember { mutableStateOf<PreviewView?>(null) }
        var activeBoxRoiRect by remember { mutableStateOf<Rect?>(null) }
        var isSmartDrawingMode by remember { mutableStateOf(true) }

        // 2-Step Calibration State
        var frozenFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }
        var drawingStep by remember { mutableIntStateOf(1) } // 1 = PVI Strip, 2 = White Reference
        var pviResult by remember { mutableStateOf<PviStripResult?>(null) }
        var whiteRefResult by remember { mutableStateOf<WhiteReferenceResult?>(null) }

        // Scientific AI Pipeline Animation State (1.6s)
        var isPipelineRunning by remember { mutableStateOf(false) }
        var pipelinePendingResult by remember { mutableStateOf<PhAnalysisResult?>(null) }
        var phAnalysisResult by remember { mutableStateOf<PhAnalysisResult?>(null) }

        // Dialogs
        var showAboutDialog by remember { mutableStateOf(false) }
        var boxAnalysisResult by remember { mutableStateOf<AnalysisResult?>(null) }

        val reset2StepPipeline = {
            frozenFrameBitmap = null
            drawingStep = 1
            pviResult = null
            whiteRefResult = null
            isPipelineRunning = false
        }

        // Handle back button when scanner is active
        BackHandler(enabled = isScannerActive) {
            isScannerActive = false
            reset2StepPipeline()
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(AgyPureWhite)
        ) {
            if (!isScannerActive) {
                // =========================================================
                // 1. GOOGLE ANTIGRAVITY REPEATING EDITORIAL SECTIONS
                // =========================================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                ) {
                    // Sticky Top Navbar
                    StickyTopNavbar(
                        onScanClick = {
                            if (!hasCameraPermission) {
                                launcher.launch(Manifest.permission.CAMERA)
                            }
                            isScannerActive = true
                        },
                        onAboutClick = { showAboutDialog = true }
                    )

                    // Hero Section: Brand Mark Above Title, Bold 2-Line Headline & Dual Pills
                    AntigravityHeroSection(
                        onStartScanClick = {
                            if (!hasCameraPermission) {
                                launcher.launch(Manifest.permission.CAMERA)
                            }
                            isScannerActive = true
                        },
                        onHowItWorksClick = {
                            coroutineScope.launch {
                                scrollState.animateScrollTo(640)
                            }
                        }
                    )

                    val scrollOffset = scrollState.value.toFloat()
                    val statementScrollProgress = ((scrollOffset - 140f) / 380f).coerceIn(0f, 1f)
                    val bracketsScrollProgress = ((scrollOffset - 380f) / 420f).coerceIn(0f, 1f)

                    // Middle Scroll Section: Horizontal undulating wave of circular icon badges + Editorial statement
                    AntigravityFloatingIconWaveSection(
                        scrollProgress = statementScrollProgress
                    )

                    Spacer(modifier = Modifier.height(64.dp))

                    // Dual-Column Code Brackets { } Section: BOTH columns on the open canvas
                    AntigravityDualColumnBracketsSection(
                        scrollProgress = bracketsScrollProgress,
                        onDownloadClick = {
                            if (!hasCameraPermission) {
                                launcher.launch(Manifest.permission.CAMERA)
                            }
                            isScannerActive = true
                        },
                        onReadMoreClick = {
                            showAboutDialog = true
                        }
                    )

                    Spacer(modifier = Modifier.height(96.dp))
                }
            } else {
                // =========================================================
                // 2. ALL-CONDITION SCIENTIFIC SPECTROPHOTOMETER CAMERA SCREEN
                // =========================================================
                if (hasCameraPermission) {
                    CameraScreen(
                        onBackToHome = {
                            isScannerActive = false
                            reset2StepPipeline()
                        },
                        onAboutClick = { showAboutDialog = true }
                    )
                } else {
                    CameraPermissionRationaleCard(
                        onRequestPermission = { launcher.launch(Manifest.permission.CAMERA) },
                        onBackToHome = { isScannerActive = false },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            // =========================================================
            // 3. AI PROCESSING OVERLAY (1.6s After Capture)
            // =========================================================
            AnimatedVisibility(
                visible = isPipelineRunning,
                enter = fadeIn(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(200))
            ) {
                pipelinePendingResult?.let { res ->
                    AiPipelineProcessingOverlay(
                        pviR = res.stripMeanR,
                        pviG = res.stripMeanG,
                        pviB = res.stripMeanB,
                        whiteR = res.whiteMedianR,
                        whiteG = res.whiteMedianG,
                        whiteB = res.whiteMedianB,
                        features = res.features,
                        predictedPh = res.predictedPh,
                        coreW = res.coreW,
                        coreH = res.coreH,
                        onComplete = {
                            isPipelineRunning = false
                            phAnalysisResult = pipelinePendingResult
                            pipelinePendingResult = null
                        }
                    )
                }
            }

            // About Dialog
            if (showAboutDialog) {
                AboutDialog(onDismissRequest = { showAboutDialog = false })
            }

            // Result Bottom Sheet (PhAnalysisResult)
            phAnalysisResult?.let { result ->
                AnalysisResultBottomSheet(
                    result = result,
                    onDismissRequest = { phAnalysisResult = null }
                )
            }

            // Box Result Sheet
            boxAnalysisResult?.let { result ->
                AnalysisResultBottomSheet(
                    result = result,
                    onDismissRequest = { boxAnalysisResult = null }
                )
            }
        }
    }
}

/**
 * Crisp White Floating Scanner Top HUD matching Google Antigravity navbar style.
 */
@Composable
private fun FloatingScannerTopHud(
    isSmartDrawingMode: Boolean,
    isFrameFrozen: Boolean,
    currentStep: Int,
    hasPvi: Boolean,
    hasWhiteRef: Boolean,
    onBackToHome: () -> Unit,
    onToggleMode: () -> Unit,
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
                        !isFrameFrozen -> "Tap 'Freeze Frame' to isolate core & measure"
                        currentStep == 1 -> "Step 1/2: Drag box over PVI Strip (25% Inset Core)"
                        else -> "Step 2/2: Drag box over White Reference"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = AgyPrimaryInk
                )
            }
        }

        // Action Buttons Row: Retake / Redraw / Mode Switcher
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isFrameFrozen) {
                // Retake Button: Solid Black Pill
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

                // Redraw Button: Crisp White Pill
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
            } else {
                ScannerModeChip(
                    label = "2-Step Core ROI",
                    icon = Icons.Default.Gesture,
                    isSelected = isSmartDrawingMode,
                    onClick = { if (!isSmartDrawingMode) onToggleMode() }
                )
                ScannerModeChip(
                    label = "Box ROI",
                    icon = Icons.Default.CropSquare,
                    isSelected = !isSmartDrawingMode,
                    onClick = { if (isSmartDrawingMode) onToggleMode() }
                )
            }
        }
    }
}

@Composable
private fun ScannerModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isSelected) AgyPrimaryCta else AgyPureWhite.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, if (isSelected) AgyPrimaryCta else AgyHairlineBorder),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) AgyPrimaryCtaText else AgyPrimaryInk,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) AgyPrimaryCtaText else AgyPrimaryInk
            )
        }
    }
}

/**
 * Crisp Floating Scanner Bottom Control Bar.
 */
@Composable
private fun FloatingScannerBottomBar(
    isSmartDrawingMode: Boolean,
    isFrameFrozen: Boolean,
    currentStep: Int,
    hasAnalysisResult: Boolean,
    onCaptureClick: () -> Unit,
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
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // About Secondary Pill
            Surface(
                onClick = onAboutClick,
                shape = CircleShape,
                color = AgySecondaryPill,
                border = BorderStroke(1.dp, AgyHairlineBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "About",
                        tint = AgyPrimaryInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "About",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = AgyPrimaryInk
                    )
                }
            }

            val buttonText = when {
                !isSmartDrawingMode -> "Capture / Analyze Frame"
                !isFrameFrozen -> "Freeze Frame / Measure"
                hasAnalysisResult -> "Show Analysis Result"
                currentStep == 1 -> "Select PVI Strip (Step 1)"
                else -> "Select White Ref (Step 2)"
            }

            // Primary Solid Black CTA Pill Button
            Button(
                onClick = onCaptureClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AgyPrimaryCta,
                    contentColor = AgyPrimaryCtaText
                ),
                border = BorderStroke(1.dp, AgyPrimaryCta),
                modifier = Modifier.height(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = buttonText,
                    tint = AgyPrimaryCtaText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buttonText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AgyPrimaryCtaText
                )
            }
        }
    }
}

/**
 * AI Processing Overlay (1.6s after capture):
 * All particles rapidly converge into a tight pulsing ring around the 4 live pipeline checkmarks:
 * 1. ROI Core Crop
 * 2. White Calibration
 * 3. 8D OpenCV Space
 * 4. TFLite Inference
 */
@Composable
private fun AiPipelineProcessingOverlay(
    pviR: Float,
    pviG: Float,
    pviB: Float,
    whiteR: Float,
    whiteG: Float,
    whiteB: Float,
    features: FloatArray,
    predictedPh: Float,
    coreW: Int,
    coreH: Int,
    onComplete: () -> Unit
) {
    var stage by remember { mutableIntStateOf(0) }

    // Exactly 1.6s total: 4 stages x 400ms = 1600ms
    LaunchedEffect(Unit) {
        delay(380)
        stage = 1
        delay(400)
        stage = 2
        delay(400)
        stage = 3
        delay(400)
        stage = 4
        delay(20)
        onComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AgyPureWhite.copy(alpha = 0.94f)),
        contentAlignment = Alignment.Center
    ) {
        // System B Canvas with AI_SPINNER: tight spinning ring during 1.6s analysis
        AntigravityParticleCanvas(
            modifier = Modifier.matchParentSize(),
            morphTarget = ParticleMorphTarget.AI_SPINNER,
            isInteractiveTouchEnabled = false
        )

        // Editorial Pipeline Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = AgyPureWhite),
            border = BorderStroke(1.dp, AgyHairlineBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header with Minimalist Sensor Mark
                MinimalistOpticalSensorMark(sizeDp = 28)

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "AI Biosensor Processing Pipeline",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AgyPrimaryInk,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Real-time Quantitative Analysis • Anthocyanin Optical AI",
                    fontSize = 11.5.sp,
                    color = AgySecondaryMutedGray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Checkmark 1: ROI Core Crop
                PipelineStepRow(
                    stepNumber = "1",
                    title = "ROI Core Crop",
                    subtitle = "Foil/edge rejection • 50% Center Core Isolated",
                    telemetry = "Core: ${coreW}×${coreH} px • Margin: 25%",
                    isDone = stage >= 1,
                    isActive = stage == 0
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Checkmark 2: White Calibration
                val normR = if (features.isNotEmpty()) features[0] else (pviR / (whiteR + 1e-5f))
                val normG = if (features.size > 1) features[1] else (pviG / (whiteG + 1e-5f))
                val normB = if (features.size > 2) features[2] else (pviB / (whiteB + 1e-5f))
                PipelineStepRow(
                    stepNumber = "2",
                    title = "White-Point Calibration",
                    subtitle = "(Strip_RGB / White_RGB) Gain Normalization",
                    telemetry = "Norm RGB: ${String.format(Locale.US, "%.3f, %.3f, %.3f", normR, normG, normB)}",
                    isDone = stage >= 2,
                    isActive = stage == 1
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Checkmark 3: 8D Feature Space
                val rChroma = if (features.size > 3) features[3] else 0f
                val labACv = if (features.size > 6) features[6] else 0f
                val labBCv = if (features.size > 7) features[7] else 0f
                PipelineStepRow(
                    stepNumber = "3",
                    title = "8D Feature Space",
                    subtitle = "RGB + Chromaticity [r,g,b] + CIE Lab [a*, b*]",
                    telemetry = "CIE Lab a*=${String.format(Locale.US, "%.2f", labACv)}, b*=${String.format(Locale.US, "%.2f", labBCv)}",
                    isDone = stage >= 3,
                    isActive = stage == 2
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Checkmark 4: TFLite Inference
                PipelineStepRow(
                    stepNumber = "4",
                    title = "TFLite Inference",
                    subtitle = "10-Model 20D Ensemble (MAE ±0.0443 pH | R² = 0.99937)",
                    telemetry = "Predicted Acidity: pH ${String.format(Locale.US, "%.2f", predictedPh)}",
                    isDone = stage >= 4,
                    isActive = stage == 3
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Mini Neural Network Canvas
                MiniNeuralNetworkDiagramLight(isActive = stage >= 3)
            }
        }
    }
}

@Composable
private fun PipelineStepRow(
    stepNumber: String,
    title: String,
    subtitle: String,
    telemetry: String,
    isDone: Boolean,
    isActive: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Status Checkmark / Spinner / Number
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                isDone -> {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Done",
                        tint = AgySuccess,
                        modifier = Modifier.size(22.dp)
                    )
                }
                isActive -> {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = AgyPrimaryInk,
                        modifier = Modifier.size(16.dp)
                    )
                }
                else -> {
                    Surface(
                        shape = CircleShape,
                        color = AgySecondaryPill,
                        border = BorderStroke(1.dp, AgyHairlineBorder),
                        modifier = Modifier.size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = stepNumber,
                                style = TextStyle(fontSize = 10.sp, color = AgySecondaryMutedGray)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDone || isActive) AgyPrimaryInk else AgySecondaryMutedGray
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = AgySecondaryMutedGray
            )
            if (isDone || isActive) {
                Text(
                    text = telemetry,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    color = if (isDone) AgySuccess else AgyParticleBlue
                )
            }
        }
    }
}

@Composable
private fun MiniNeuralNetworkDiagramLight(isActive: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "nnPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        val layerX = listOf(
            size.width * 0.12f,
            size.width * 0.38f,
            size.width * 0.65f,
            size.width * 0.88f
        )
        val layerNodeCounts = listOf(8, 6, 4, 1)

        val nodePositions = layerNodeCounts.mapIndexed { layerIdx, count ->
            val lx = layerX[layerIdx]
            val spacing = size.height / (count + 1)
            (1..count).map { nodeIdx ->
                Offset(lx, spacing * nodeIdx)
            }
        }

        // Draw connections
        for (i in 0 until nodePositions.size - 1) {
            val currLayer = nodePositions[i]
            val nextLayer = nodePositions[i + 1]
            for (p1 in currLayer) {
                for (p2 in nextLayer) {
                    val lineColor = if (isActive) {
                        AgyParticleBlue.copy(alpha = 0.12f * pulseAlpha)
                    } else {
                        AgyHairlineBorder.copy(alpha = 0.4f)
                    }
                    drawLine(lineColor, p1, p2, strokeWidth = 1f)
                }
            }
        }

        // Draw nodes
        nodePositions.forEachIndexed { layerIdx, nodes ->
            val nodeColor = when (layerIdx) {
                0 -> AgyParticleBlue
                3 -> AgySuccess
                else -> AgyParticlePurple
            }
            nodes.forEach { pt ->
                drawCircle(
                    color = if (isActive) nodeColor else AgyHairlineBorder,
                    radius = if (layerIdx == 3) 4.5.dp.toPx() else 3.dp.toPx(),
                    center = pt
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionRationaleCard(
    onRequestPermission: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = AgyPureWhite),
        border = BorderStroke(1.dp, AgyHairlineBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
            .padding(24.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.PhotoCamera,
                contentDescription = null,
                tint = AgyPrimaryInk,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Camera Permission Required",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = AgyPrimaryInk,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "To measure pH reflectance from the red cabbage sensor film, the app needs access to your device's camera.",
                fontSize = 13.sp,
                color = AgySecondaryMutedGray,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRequestPermission,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AgyPrimaryCta,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Text(
                    text = "Grant Camera Permission",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                onClick = onBackToHome,
                shape = CircleShape,
                color = AgySecondaryPill,
                border = BorderStroke(1.dp, AgyHairlineBorder),
                modifier = Modifier.fillMaxWidth().height(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Return to Overview",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = AgyPrimaryInk
                    )
                }
            }
        }
    }
}
