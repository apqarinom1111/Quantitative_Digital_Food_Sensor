package com.apqarinom.quantitativedigitalsensor.ui.roi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyHairlineBorder
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleBlue
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCta
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryInk
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPureWhite
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryMutedGray
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryPill
import kotlin.math.roundToInt

/**
 * Interactive Composable ROI (Region of Interest) Overlay.
 * Styled with Google Antigravity crisp white floating pills & hairline borders.
 */
@Composable
fun RoiOverlay(
    modifier: Modifier = Modifier,
    roiWidthFraction: Float = 0.70f,
    roiAspectRatio: Float = 1.0f,
    scrimColor: Color = Color.Black.copy(alpha = 0.45f),
    borderColor: Color = AgyPrimaryInk,
    cornerLengthDp: Dp = 24.dp,
    strokeWidthDp: Dp = 2.5.dp,
    onRoiBoundsChanged: (Rect) -> Unit = {},
) {
    var scaleFactor by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var currentAspectRatio by remember { mutableFloatStateOf(roiAspectRatio) }

    val density = LocalDensity.current
    var currentRoiRect by remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scaleFactor = (scaleFactor * zoom).coerceIn(0.4f, 1.8f)
                    panOffset += pan
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            val baseWidth = canvasWidth * roiWidthFraction * scaleFactor
            val baseHeight = baseWidth / currentAspectRatio

            val maxAllowedWidth = canvasWidth * 0.95f
            val maxAllowedHeight = canvasHeight * 0.85f

            val clampedWidth: Float
            val clampedHeight: Float

            if (baseWidth > maxAllowedWidth || baseHeight > maxAllowedHeight) {
                val scaleW = maxAllowedWidth / baseWidth
                val scaleH = maxAllowedHeight / baseHeight
                val limitingScale = minOf(scaleW, scaleH)
                clampedWidth = baseWidth * limitingScale
                clampedHeight = baseHeight * limitingScale
            } else {
                clampedWidth = baseWidth.coerceAtLeast(100f)
                clampedHeight = baseHeight.coerceAtLeast(100f)
            }

            val maxPanX = (canvasWidth - clampedWidth) / 2f
            val maxPanY = (canvasHeight - clampedHeight) / 2f
            val clampedPanX = panOffset.x.coerceIn(-maxPanX, maxPanX)
            val clampedPanY = panOffset.y.coerceIn(-maxPanY, maxPanY)

            val left = (canvasWidth - clampedWidth) / 2f + clampedPanX
            val top = (canvasHeight - clampedHeight) / 2f + clampedPanY
            val right = left + clampedWidth
            val bottom = top + clampedHeight

            val computedRect = Rect(left, top, right, bottom)
            if (currentRoiRect != computedRect) {
                currentRoiRect = computedRect
                onRoiBoundsChanged(computedRect)
            }

            val cornerRadiusPx = with(density) { 16.dp.toPx() }
            val path = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, canvasWidth, canvasHeight))
                addRoundRect(
                    RoundRect(
                        rect = computedRect,
                        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
                    )
                )
            }
            drawPath(path = path, color = scrimColor)

            drawRoundRect(
                color = AgyPureWhite.copy(alpha = 0.8f),
                topLeft = Offset(left, top),
                size = Size(clampedWidth, clampedHeight),
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                style = Stroke(width = strokeWidthDp.toPx())
            )

            val cornerLengthPx = with(density) { cornerLengthDp.toPx() }
            val cornerStrokePx = with(density) { (strokeWidthDp + 1.5.dp).toPx() }

            // Top-Left
            drawLine(AgyPureWhite, Offset(left, top + cornerLengthPx), Offset(left, top), cornerStrokePx, StrokeCap.Round)
            drawLine(AgyPureWhite, Offset(left, top), Offset(left + cornerLengthPx, top), cornerStrokePx, StrokeCap.Round)

            // Top-Right
            drawLine(AgyPureWhite, Offset(right - cornerLengthPx, top), Offset(right, top), cornerStrokePx, StrokeCap.Round)
            drawLine(AgyPureWhite, Offset(right, top), Offset(right, top + cornerLengthPx), cornerStrokePx, StrokeCap.Round)

            // Bottom-Left
            drawLine(AgyPureWhite, Offset(left, bottom - cornerLengthPx), Offset(left, bottom), cornerStrokePx, StrokeCap.Round)
            drawLine(AgyPureWhite, Offset(left, bottom), Offset(left + cornerLengthPx, bottom), cornerStrokePx, StrokeCap.Round)

            // Bottom-Right
            drawLine(AgyPureWhite, Offset(right - cornerLengthPx, bottom), Offset(right, bottom), cornerStrokePx, StrokeCap.Round)
            drawLine(AgyPureWhite, Offset(right, bottom), Offset(right, bottom - cornerLengthPx), cornerStrokePx, StrokeCap.Round)
        }

        // Ratio Selector Bar
        AspectRatioSelectorBar(
            selectedRatio = currentAspectRatio,
            onRatioSelected = { newRatio ->
                currentAspectRatio = newRatio
                scaleFactor = 1.0f
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 100.dp)
        )

        // Corner resize handle
        if (currentRoiRect != Rect.Zero) {
            val handleSizeDp = 36.dp
            val handleSizePx = with(density) { handleSizeDp.toPx() }

            Surface(
                shape = CircleShape,
                color = AgyPureWhite,
                border = BorderStroke(1.dp, AgyHairlineBorder),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (currentRoiRect.right - handleSizePx / 2f).roundToInt(),
                            y = (currentRoiRect.bottom - handleSizePx / 2f).roundToInt()
                        )
                    }
                    .size(handleSizeDp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val currentWidth = currentRoiRect.width
                            val currentHeight = currentRoiRect.height
                            val newWidth = (currentWidth + dragAmount.x * 2f).coerceIn(120f, 1200f)
                            val newHeight = (currentHeight + dragAmount.y * 2f).coerceIn(80f, 1200f)
                            currentAspectRatio = (newWidth / newHeight).coerceIn(0.25f, 4.0f)
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = "Resize Aspect Ratio Handle",
                        tint = AgyPrimaryInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Instructional Label
        if (currentRoiRect != Rect.Zero) {
            val labelPaddingPx = with(density) { 38.dp.toPx() }
            val labelY = (currentRoiRect.top - labelPaddingPx).coerceAtLeast(with(density) { 120.dp.toPx() })

            Surface(
                shape = CircleShape,
                color = AgyPureWhite.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, AgyHairlineBorder),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (currentRoiRect.center.x - with(density) { 140.dp.toPx() }).roundToInt(),
                            y = labelY.roundToInt()
                        )
                    }
                    .widthIn(max = 280.dp)
            ) {
                Text(
                    text = "Position Smart Film Inside ROI Box",
                    color = AgyPrimaryInk,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun AspectRatioSelectorBar(
    selectedRatio: Float,
    onRatioSelected: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = remember {
        listOf(
            "1:1" to 1.0f,
            "4:3" to (4f / 3f),
            "16:9" to (16f / 9f),
            "3:4" to (3f / 4f)
        )
    }

    Surface(
        shape = CircleShape,
        color = AgyPureWhite.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, AgyHairlineBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ratio:",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = AgySecondaryMutedGray
                ),
                modifier = Modifier.padding(start = 6.dp, end = 2.dp)
            )

            presets.forEach { (label, ratio) ->
                val isSelected = kotlin.math.abs(selectedRatio - ratio) < 0.05f
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isSelected) AgyPrimaryCta else AgySecondaryPill)
                        .border(1.dp, if (isSelected) AgyPrimaryCta else AgyHairlineBorder, CircleShape)
                        .clickable { onRatioSelected(ratio) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) AgyPureWhite else AgyPrimaryInk
                        )
                    )
                }
            }
        }
    }
}
