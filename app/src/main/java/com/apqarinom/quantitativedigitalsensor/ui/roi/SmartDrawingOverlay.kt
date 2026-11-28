package com.apqarinom.quantitativedigitalsensor.ui.roi

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyHairlineBorder
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleBlue
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleCyan
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleGreen
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryInk
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPureWhite

private val PviAccentColor = AgyParticleGreen          // Step 1: PVI Strip
private val WhiteRefAccentColor = AgyParticleBlue     // Step 2: White Reference

/**
 * 2-Step Smart ROI Overlay with 25% Inset Core Cropping:
 * Matches CameraX PreviewView FILL_CENTER using ContentScale.Crop.
 * Preserves 100% of the 25% Edge-Rejection Core cropping math while styling
 * with Google Antigravity crisp white floating pills & hairline borders.
 */
@Composable
fun SmartDrawingOverlay(
    modifier: Modifier = Modifier,
    currentStep: Int = 1,
    frozenBitmap: Bitmap? = null,
    pviOuterRect: Rect? = null,
    pviCoreRect: Rect? = null,
    whiteRefOuterRect: Rect? = null,
    whiteRefCoreRect: Rect? = null,
    pviContourPoints: List<Offset>? = null,
    whiteRefContourPoints: List<Offset>? = null,
    onBoxCompleted: (outerRect: Rect, displayW: Float, displayH: Float) -> Unit = { _, _, _ -> },
    onDrawingCompleted: (List<Offset>) -> Unit = {},
    onResetOrRedraw: () -> Unit = {},
    onTapToFocus: (Offset) -> Unit = {}
) {
    val textMeasurer = rememberTextMeasurer()

    var dragStartOffset by remember { mutableStateOf<Offset?>(null) }
    var dragCurrentOffset by remember { mutableStateOf<Offset?>(null) }
    var isDragging by remember { mutableStateOf(false) }

    val activeStepColor = if (currentStep == 1) PviAccentColor else WhiteRefAccentColor

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(frozenBitmap, currentStep) {
                if (frozenBitmap != null) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            dragStartOffset = startOffset
                            dragCurrentOffset = startOffset
                            isDragging = true
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragCurrentOffset = change.position
                        },
                        onDragEnd = {
                            isDragging = false
                            val start = dragStartOffset
                            val current = dragCurrentOffset
                            if (start != null && current != null) {
                                val left = minOf(start.x, current.x)
                                val top = minOf(start.y, current.y)
                                val right = maxOf(start.x, current.x)
                                val bottom = maxOf(start.y, current.y)
                                val w = right - left
                                val h = bottom - top

                                if (w >= 20.dp.toPx() && h >= 20.dp.toPx()) {
                                    val outerRect = Rect(left, top, right, bottom)
                                    onBoxCompleted(outerRect, size.width.toFloat(), size.height.toFloat())
                                    onDrawingCompleted(listOf(Offset(left, top), Offset(right, top), Offset(right, bottom), Offset(left, bottom)))
                                }
                            }
                            dragStartOffset = null
                            dragCurrentOffset = null
                        },
                        onDragCancel = {
                            isDragging = false
                            dragStartOffset = null
                            dragCurrentOffset = null
                        }
                    )
                } else {
                    detectTapGestures { offset ->
                        onTapToFocus(offset)
                    }
                }
            }
    ) {
        // 1. Frozen Camera Frame Background (strictly ContentScale.Crop to align with PreviewView FILL_CENTER)
        frozenBitmap?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Frozen Camera Frame",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. High-Precision Crisp ROI Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

            // Step 1: Saved PVI Strip Rectangles
            pviOuterRect?.let { outer ->
                drawRect(
                    color = AgyPureWhite.copy(alpha = 0.15f),
                    topLeft = outer.topLeft,
                    size = outer.size
                )
                drawRect(
                    color = PviAccentColor,
                    topLeft = outer.topLeft,
                    size = outer.size,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCornerBrackets(outer, PviAccentColor, 16.dp.toPx(), 3.dp.toPx())
            }

            pviCoreRect?.let { core ->
                drawRect(
                    color = PviAccentColor,
                    topLeft = core.topLeft,
                    size = core.size,
                    style = Stroke(width = 2.dp.toPx(), pathEffect = dashEffect)
                )
                drawCoreLabel(textMeasurer, core, "PVI Core (50%)", PviAccentColor)
            }

            // Step 2: Saved White Reference Rectangles
            whiteRefOuterRect?.let { outer ->
                drawRect(
                    color = AgyPureWhite.copy(alpha = 0.15f),
                    topLeft = outer.topLeft,
                    size = outer.size
                )
                drawRect(
                    color = WhiteRefAccentColor,
                    topLeft = outer.topLeft,
                    size = outer.size,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCornerBrackets(outer, WhiteRefAccentColor, 16.dp.toPx(), 3.dp.toPx())
            }

            whiteRefCoreRect?.let { core ->
                drawRect(
                    color = WhiteRefAccentColor,
                    topLeft = core.topLeft,
                    size = core.size,
                    style = Stroke(width = 2.dp.toPx(), pathEffect = dashEffect)
                )
                drawCoreLabel(textMeasurer, core, "White Ref Core (50%)", WhiteRefAccentColor)
            }

            // Active Interactive Dragging Box (Preserves 25% Edge-Rejection Core Math)
            if (isDragging && dragStartOffset != null && dragCurrentOffset != null) {
                val start = dragStartOffset!!
                val current = dragCurrentOffset!!
                val left = minOf(start.x, current.x)
                val top = minOf(start.y, current.y)
                val right = maxOf(start.x, current.x)
                val bottom = maxOf(start.y, current.y)
                val w = right - left
                val h = bottom - top

                if (w > 4f && h > 4f) {
                    val outer = Rect(left, top, right, bottom)
                    // Strict 25% edge margin calculation
                    val core = Rect(
                        left + 0.25f * w,
                        top + 0.25f * h,
                        left + 0.75f * w,
                        top + 0.75f * h
                    )

                    // Outer Box
                    drawRect(
                        color = AgyPureWhite.copy(alpha = 0.12f),
                        topLeft = outer.topLeft,
                        size = outer.size
                    )
                    drawRect(
                        color = activeStepColor,
                        topLeft = outer.topLeft,
                        size = outer.size,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCornerBrackets(outer, activeStepColor, 18.dp.toPx(), 3.5.dp.toPx())

                    // 25% Inset Dashed Core
                    drawRect(
                        color = activeStepColor,
                        topLeft = core.topLeft,
                        size = core.size,
                        style = Stroke(width = 2.dp.toPx(), pathEffect = dashEffect)
                    )
                    drawCoreLabel(textMeasurer, core, "25% Edge-Rejection Core", activeStepColor)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCornerBrackets(
    rect: Rect,
    color: Color,
    bracketLen: Float,
    thickness: Float
) {
    val bLen = minOf(bracketLen, rect.width / 3f, rect.height / 3f)

    // Top-Left
    drawLine(color, Offset(rect.left, rect.top), Offset(rect.left + bLen, rect.top), thickness)
    drawLine(color, Offset(rect.left, rect.top), Offset(rect.left, rect.top + bLen), thickness)

    // Top-Right
    drawLine(color, Offset(rect.right, rect.top), Offset(rect.right - bLen, rect.top), thickness)
    drawLine(color, Offset(rect.right, rect.top), Offset(rect.right, rect.top + bLen), thickness)

    // Bottom-Left
    drawLine(color, Offset(rect.left, rect.bottom), Offset(rect.left + bLen, rect.bottom), thickness)
    drawLine(color, Offset(rect.left, rect.bottom), Offset(rect.left, rect.bottom - bLen), thickness)

    // Bottom-Right
    drawLine(color, Offset(rect.right, rect.bottom), Offset(rect.right - bLen, rect.bottom), thickness)
    drawLine(color, Offset(rect.right, rect.bottom), Offset(rect.right, rect.bottom - bLen), thickness)
}

/**
 * Renders a crisp Google Antigravity white floating pill label for the inner core.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCoreLabel(
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    coreRect: Rect,
    label: String,
    accentColor: Color
) {
    val measured = textMeasurer.measure(
        text = label,
        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = AgyPrimaryInk)
    )
    val pillW = measured.size.width + 20f
    val pillH = measured.size.height + 10f

    val pillTop = (coreRect.top - pillH - 6f).coerceAtLeast(10f)
    val pillLeft = (coreRect.left + (coreRect.width - pillW) / 2f).coerceAtLeast(10f)

    // Crisp White Floating Pill
    drawRoundRect(
        color = AgyPureWhite.copy(alpha = 0.95f),
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(999f, 999f)
    )
    // 1dp Hairline Border
    drawRoundRect(
        color = AgyHairlineBorder,
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(999f, 999f),
        style = Stroke(width = 1.dp.toPx())
    )
    // Dot indicator
    drawCircle(
        color = accentColor,
        radius = 3.dp.toPx(),
        center = Offset(pillLeft + 10f, pillTop + pillH / 2f)
    )
    // Text
    drawText(
        textMeasurer = textMeasurer,
        text = label,
        topLeft = Offset(pillLeft + 17f, pillTop + 5f),
        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = AgyPrimaryInk)
    )
}
