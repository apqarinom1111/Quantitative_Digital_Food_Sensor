package com.apqarinom.quantitativedigitalsensor.ui.roi

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apqarinom.quantitativedigitalsensor.cv.OpenCvProcessor

/**
 * Smart Freehand Drawing ROI Overlay.
 * Allows the user to draw a freehand path over the pH film on the live camera stream.
 * Automatically snaps the rough freehand contour to a tight bounding rectangular ROI using OpenCV.
 */
@Composable
fun SmartDrawingOverlay(
    modifier: Modifier = Modifier,
    strokeColor: Color = Color(0xFF00E676), // Phosphor green
    scrimColor: Color = Color.Black.copy(alpha = 0.50f),
    onRoiBoundsChanged: (Rect?) -> Unit = {}
) {
    val pathPoints = remember { mutableStateListOf<Offset>() }
    var isDrawing by remember { mutableStateOf(false) }
    var snappedRoiRect by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        pathPoints.clear()
                        snappedRoiRect = null
                        onRoiBoundsChanged(null)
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
                            val snapped = OpenCvProcessor.snapContourToRoi(
                                drawingPoints = pathPoints.toList(),
                                viewWidth = size.width.toFloat(),
                                viewHeight = size.height.toFloat()
                            )
                            snappedRoiRect = snapped
                            onRoiBoundsChanged(snapped)
                        }
                    },
                    onDragCancel = {
                        isDrawing = false
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            // 1. Draw Scrim Mask if ROI is snapped
            snappedRoiRect?.let { roi ->
                val maskPath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, canvasWidth, canvasHeight))
                    addRoundRect(
                        RoundRect(
                            rect = roi,
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                    )
                }
                drawPath(path = maskPath, color = scrimColor)

                // Draw Snapped Bounding Box Outline
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(roi.left, roi.top),
                    size = Size(roi.width, roi.height),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(width = 4.dp.toPx())
                )
            }

            // 2. Draw Active Freehand Drawing Path
            if (pathPoints.size > 1) {
                val path = Path().apply {
                    moveTo(pathPoints.first().x, pathPoints.first().y)
                    for (i in 1 until pathPoints.size) {
                        lineTo(pathPoints[i].x, pathPoints[i].y)
                    }
                }

                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(
                        width = 5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        // Instructional Text or Clear Button
        if (pathPoints.isNotEmpty()) {
            Button(
                onClick = {
                    pathPoints.clear()
                    snappedRoiRect = null
                    onRoiBoundsChanged(null)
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
                    contentDescription = "Clear Drawing",
                    tint = strokeColor
                )
                Text(
                    text = "Clear Drawing",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        } else {
            Text(
                text = "Draw a freehand circle around the smart film",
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
