package com.apqarinom.quantitativedigitalsensor.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.apqarinom.quantitativedigitalsensor.cv.AnalysisResult
import com.apqarinom.quantitativedigitalsensor.cv.ObjectSnapResult
import com.apqarinom.quantitativedigitalsensor.cv.OpenCvProcessor
import com.apqarinom.quantitativedigitalsensor.ui.about.AboutDialog
import com.apqarinom.quantitativedigitalsensor.ui.camera.CameraPreview
import com.apqarinom.quantitativedigitalsensor.ui.result.AnalysisResultBottomSheet
import com.apqarinom.quantitativedigitalsensor.ui.result.ObjectSnapResultBottomSheet
import com.apqarinom.quantitativedigitalsensor.ui.roi.RoiOverlay
import com.apqarinom.quantitativedigitalsensor.ui.roi.SmartDrawingOverlay

/**
 * MainScreen Composable: Handles camera permissions, CameraX live preview,
 * Post-Capture Freehand Object Snapping (Freeze Frame First Flow),
 * OpenCV Canny edge contour segmentation, color analysis, and results display.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Initialize OpenCV on launch
    LaunchedEffect(Unit) {
        OpenCvProcessor.initOpenCV()
    }

    // State tracking camera permission status
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    // Permission launcher
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (!isGranted) {
            Toast.makeText(context, "Camera permission is required to analyze pH sensor film", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    // Active PreviewView & ROI State
    var activePreviewView by remember { mutableStateOf<PreviewView?>(null) }
    var activeBoxRoiRect by remember { mutableStateOf<Rect?>(null) }

    // Primary Default Mode: Smart Freehand Object Snapping (true) vs Standard Box ROI (false)
    var isSmartDrawingMode by remember { mutableStateOf(true) }

    // Freeze Frame State
    var frozenFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var objectSnapResult by remember { mutableStateOf<ObjectSnapResult?>(null) }

    // Dialog & Box Result States
    var showAboutDialog by remember { mutableStateOf(false) }
    var boxAnalysisResult by remember { mutableStateOf<AnalysisResult?>(null) }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            // 1. Live Camera Preview filling the screen
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                onPreviewViewCreated = { previewView ->
                    activePreviewView = previewView
                }
            )

            // 2. ROI Overlay based on active mode
            if (isSmartDrawingMode) {
                SmartDrawingOverlay(
                    modifier = Modifier.fillMaxSize(),
                    frozenBitmap = frozenFrameBitmap,
                    snappedContourPoints = objectSnapResult?.snappedContourPoints,
                    onDrawingCompleted = { points ->
                        val bitmap = frozenFrameBitmap ?: activePreviewView?.bitmap
                        if (bitmap != null) {
                            val snapResult = OpenCvProcessor.snapAndAnalyzeObject(bitmap, points)
                            if (snapResult != null) {
                                objectSnapResult = snapResult
                                Toast.makeText(context, "Object contour snapped!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Could not detect object contour", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onClearDrawing = {
                        objectSnapResult = null
                    }
                )
            } else {
                RoiOverlay(
                    modifier = Modifier.fillMaxSize(),
                    onRoiBoundsChanged = { rect ->
                        activeBoxRoiRect = rect
                    }
                )
            }

            // 3. Top Title Banner & Mode Switcher
            TopBarHeader(
                isSmartDrawingMode = isSmartDrawingMode,
                isFrameFrozen = frozenFrameBitmap != null,
                onToggleMode = {
                    isSmartDrawingMode = !isSmartDrawingMode
                    frozenFrameBitmap = null
                    objectSnapResult = null
                    activeBoxRoiRect = null
                },
                onUnfreezeFrame = {
                    frozenFrameBitmap = null
                    objectSnapResult = null
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
            )

            // 4. Bottom Control Bar
            BottomControlBar(
                isSmartDrawingMode = isSmartDrawingMode,
                isFrameFrozen = frozenFrameBitmap != null,
                hasSnapResult = objectSnapResult != null,
                onCaptureClick = {
                    if (isSmartDrawingMode) {
                        if (frozenFrameBitmap == null) {
                            // Freeze Current Camera Frame First
                            val bitmap = activePreviewView?.bitmap
                            if (bitmap != null) {
                                frozenFrameBitmap = bitmap
                                Toast.makeText(context, "Frame frozen! Draw a loop around the smart film", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Failed to capture camera frame", Toast.LENGTH_SHORT).show()
                            }
                        } else if (objectSnapResult != null) {
                            // Result sheet opens via objectSnapResult state
                        } else {
                            Toast.makeText(context, "Please draw a loop around the smart film", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        // Standard Box ROI Capture
                        val bitmap = activePreviewView?.bitmap
                        val roi = activeBoxRoiRect
                        if (bitmap != null && roi != null) {
                            val result = OpenCvProcessor.processFrame(bitmap, roi)
                            if (result != null) {
                                boxAnalysisResult = result
                            } else {
                                Toast.makeText(context, "Failed to analyze frame", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, "Ensure ROI box is placed over target", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onAboutClick = {
                    showAboutDialog = true
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp, start = 20.dp, end = 20.dp)
            )
        } else {
            // Permission Rationale Content
            CameraPermissionRationale(
                onRequestPermission = {
                    launcher.launch(Manifest.permission.CAMERA)
                },
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // About Dialog Screen
        if (showAboutDialog) {
            AboutDialog(
                onDismissRequest = { showAboutDialog = false }
            )
        }

        // Object Snap Result Bottom Sheet
        objectSnapResult?.let { snapResult ->
            ObjectSnapResultBottomSheet(
                result = snapResult,
                onDismissRequest = {
                    // Reset object result so user can draw again or unfreeze
                    objectSnapResult = null
                }
            )
        }

        // Standard Box Analysis Result Bottom Sheet
        boxAnalysisResult?.let { result ->
            AnalysisResultBottomSheet(
                result = result,
                onDismissRequest = {
                    boxAnalysisResult = null
                }
            )
        }
    }
}

@Composable
private fun TopBarHeader(
    isSmartDrawingMode: Boolean,
    isFrameFrozen: Boolean,
    onToggleMode: () -> Unit,
    onUnfreezeFrame: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // App Title Banner
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Black.copy(alpha = 0.65f),
            contentColor = Color.White
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(Color(0xFF00E676), CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Smart pH Sensor • Team 17203",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ROI Mode Toggle Switcher or Unfreeze Button
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = 0.75f),
            contentColor = Color.White
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFrameFrozen) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFFF5252))
                            .clickable { onUnfreezeFrame() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Unfreeze / Retake",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Retake Live Stream",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            )
                        }
                    }
                } else {
                    ModeToggleChip(
                        label = "Smart Freehand ROI",
                        icon = Icons.Default.Gesture,
                        isSelected = isSmartDrawingMode,
                        onClick = { if (!isSmartDrawingMode) onToggleMode() }
                    )
                    ModeToggleChip(
                        label = "Box ROI",
                        icon = Icons.Default.CropSquare,
                        isSelected = !isSmartDrawingMode,
                        onClick = { if (isSmartDrawingMode) onToggleMode() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val activeColor = Color(0xFF00E676)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) activeColor else Color.White.copy(alpha = 0.15f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) Color.Black else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (isSelected) Color.Black else Color.White
                )
            )
        }
    }
}

@Composable
private fun BottomControlBar(
    isSmartDrawingMode: Boolean,
    isFrameFrozen: Boolean,
    hasSnapResult: Boolean,
    onCaptureClick: () -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = Color.Black.copy(alpha = 0.75f),
        tonalElevation = 8.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Navigation / About Screen Button
            OutlinedButton(
                onClick = onAboutClick,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "About Project",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "About", fontSize = 14.sp)
            }

            // Dynamic Action Button Text
            val buttonText = when {
                !isSmartDrawingMode -> "Capture / Analyze Frame"
                !isFrameFrozen -> "Freeze Frame / Capture"
                hasSnapResult -> "Analyze Snapped Object"
                else -> "Draw Around Object First"
            }

            // Capture / Analyze Frame Action Button
            Button(
                onClick = onCaptureClick,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00E676),
                    contentColor = Color.Black
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = buttonText,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buttonText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionRationale(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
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
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Camera Permission Needed",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "To measure pH values from the red cabbage smart film, the app requires access to your device's camera.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onRequestPermission,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Grant Camera Permission")
            }
        }
    }
}
