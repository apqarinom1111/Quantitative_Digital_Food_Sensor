package com.apqarinom.quantitativedigitalsensor.ui.roi

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apqarinom.quantitativedigitalsensor.ui.components.MinimalistOpticalSensorMark
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyHairlineBorder
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleBlue
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleCyan
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleGreen
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticlePurple
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleRed
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleYellow
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryInk
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPureWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 650ms Optical Scan HUD Feedback:
 * Animates a 650ms anthocyanin-gradient laser sweep across both ROIs with subtle
 * HapticFeedbackType.TextHandleMove ticks and a minimal glass status pill:
 * (Burst/Image Lock -> Bradford D65 -> TFLite MLP) before sliding up the results sheet.
 */
@Composable
fun OpticalScanLaserHud(
    pviRect: Rect?,
    whiteRefRect: Rect?,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var statusStage by remember { mutableIntStateOf(0) } // 0: Burst/Image Lock, 1: Bradford D65, 2: TFLite MLP
    val laserProgress = remember { Animatable(0f) }

    val stageLabel = when (statusStage) {
        0 -> "Burst/Image Lock"
        1 -> "Bradford D65"
        else -> "TFLite MLP"
    }

    val stageColor = when (statusStage) {
        0 -> AgyParticleCyan
        1 -> AgyParticlePurple
        else -> AgyParticleGreen
    }

    LaunchedEffect(Unit) {
        // Initial tick
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

        // Stage progression jobs over exactly 650ms:
        // 0..210ms: Stage 0 (Burst/Image Lock)
        // 210..430ms: Stage 1 (Bradford D65)
        // 430..650ms: Stage 2 (TFLite MLP)
        val stageJob = launch {
            delay(210)
            statusStage = 1
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            delay(220)
            statusStage = 2
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }

        // Animate laser sweep smoothly from 0f to 1f over 650ms
        laserProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = LinearEasing)
        )

        stageJob.join()
        delay(10)
        onComplete()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.22f))
    ) {
        // Laser Sweep Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val progress = laserProgress.value

            // Draw laser sweep across PVI ROI
            pviRect?.let { rect ->
                drawAnthocyaninLaserSweep(rect, progress)
            }

            // Draw laser sweep across White Reference ROI
            whiteRefRect?.let { rect ->
                drawAnthocyaninLaserSweep(rect, progress)
            }

            // If neither or both exist, also draw sweeping laser beam across the combined bounding span
            if (pviRect != null && whiteRefRect != null) {
                val combinedLeft = minOf(pviRect.left, whiteRefRect.left)
                val combinedTop = minOf(pviRect.top, whiteRefRect.top)
                val combinedRight = maxOf(pviRect.right, whiteRefRect.right)
                val combinedBottom = maxOf(pviRect.bottom, whiteRefRect.bottom)
                val combinedRect = Rect(combinedLeft, combinedTop, combinedRight, combinedBottom)
                drawAnthocyaninLaserSweep(combinedRect, progress)
            }
        }

        // Minimal Glass Status Pill (matching Google Antigravity aesthetic)
        Surface(
            shape = CircleShape,
            color = AgyPureWhite.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, AgyHairlineBorder),
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 70.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MinimalistOpticalSensorMark(sizeDp = 18)

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(stageColor, CircleShape)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = stageLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AgyPrimaryInk,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }
}

/**
 * Draws a multi-layered anthocyanin-gradient laser beam sweeping vertically across a given rectangle.
 */
private fun DrawScope.drawAnthocyaninLaserSweep(roi: Rect, progress: Float) {
    val laserY = roi.top + (roi.bottom - roi.top) * progress
    val beamHeight = 22.dp.toPx()
    val topGlow = laserY - beamHeight / 2f
    val bottomGlow = laserY + beamHeight / 2f

    val anthocyaninColors = listOf(
        AgyParticleRed.copy(alpha = 0.85f),
        AgyParticlePurple.copy(alpha = 0.85f),
        AgyParticleBlue.copy(alpha = 0.85f),
        AgyParticleCyan.copy(alpha = 0.85f),
        AgyParticleGreen.copy(alpha = 0.85f),
        AgyParticleYellow.copy(alpha = 0.85f)
    )

    // Horizontal anthocyanin rainbow gradient brush
    val horizontalGradient = Brush.horizontalGradient(
        colors = anthocyaninColors,
        startX = roi.left,
        endX = roi.right
    )

    // 1. Soft vertical glow aura
    val verticalGlow = Brush.verticalGradient(
        colors = listOf(
            Color.Transparent,
            AgyParticleCyan.copy(alpha = 0.35f),
            Color.White.copy(alpha = 0.75f),
            AgyParticlePurple.copy(alpha = 0.35f),
            Color.Transparent
        ),
        startY = topGlow,
        endY = bottomGlow
    )

    drawRect(
        brush = verticalGlow,
        topLeft = Offset(roi.left - 8.dp.toPx(), topGlow),
        size = Size(roi.width + 16.dp.toPx(), beamHeight)
    )

    // 2. Focused anthocyanin spectrum beam
    drawRect(
        brush = horizontalGradient,
        topLeft = Offset(roi.left, laserY - 2.dp.toPx()),
        size = Size(roi.width, 4.dp.toPx())
    )

    // 3. Crisp white laser core line
    drawLine(
        color = Color.White,
        start = Offset(roi.left, laserY),
        end = Offset(roi.right, laserY),
        strokeWidth = 1.5.dp.toPx()
    )
}
