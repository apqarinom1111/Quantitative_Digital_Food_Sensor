package com.apqarinom.quantitativedigitalsensor.ui.roi

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Smart Freehand Drawing ROI Overlay (Post-Capture Object Snapping).
 * Renders over live camera preview or frozen still image bitmap.
 * Captures freehand gesture path and draws fitted object boundary contour.
 */
@Composable
fun SmartDrawingOverlay(
    modifier: Modifier = Modifier,
    frozenBitmap: Bitmap? = null,
    snappedContourPoints: List<Offset>? = null,
    strokeColor: Color = Color(0xFF00E676), // Phosphor green
    onDrawingCompleted: (List<Offset>) -> Unit = {},
    onClearDrawing: () -> Unit = {}
) {
    val pathPoints = remember { mutableStateListOf<Offset>() }
    var isDrawing by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(frozenBitmap) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        pathPoints.clear()
                        onClearDrawing()
                        isDrawing = true
                        pathPoints.add(startOffset)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val newPoint = change.position
                        pathPoints.add(newPoint)
                    },
                    onDragEnd = {
                        isDrawing = false
                        if (pathPoints.size >= 3) {
                            onDrawingCompleted(pathPoints.toList())
                        }
                    },
                    onDragCancel = {
                        isDrawing = false
                    }
                )
            }
    ) {
        // 1. Frozen Still Frame Background (if in Freeze Frame state)
        frozenBitmap?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Frozen Frame Still Image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            // 2. Render Snapped Object Contour Boundary (from OpenCV Canny/Edge Fitting)
            snappedContourPoints?.let { points ->
                if (points.size > 2) {
                    val contourPath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            lineTo(points[i].x, points[i].y)
                        }
                        close()
                    }

                    drawPath(
                        path = contourPath,
                        color = strokeColor,
                        style = Stroke(
                            width = 5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            // 3. Render Active Freehand Drawing Path
            if (pathPoints.size > 1) {
                val userPath = Path().apply {
                    moveTo(pathPoints.first().x, pathPoints.first().y)
                    for (i in 1 until pathPoints.size) {
                        lineTo(pathPoints[i].x, pathPoints[i].y)
                    }
                }

                drawPath(
                    path = userPath,
                    color = strokeColor.copy(alpha = 0.85f),
                    style = Stroke(
                        width = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        // Instructional Text / Clear Button
        if (pathPoints.isNotEmpty() || snappedContourPoints != null) {
            Button(
                onClick = {
                    pathPoints.clear()
                    onClearDrawing()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black.copy(alpha = 0.70f),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 90.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Clear / Redraw",
                    tint = strokeColor
                )
                Text(
                    text = "Clear / Redraw",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        } else {
            val textMsg = if (frozenBitmap != null) {
                "Draw a freehand loop around the smart film on the frozen frame"
            } else {
                "Tap 'Freeze Frame / Capture' to pause and draw around the smart film"
            }

            Text(
                text = textMsg,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 96.dp, start = 32.dp, end = 32.dp)
            )
        }
    }
}
