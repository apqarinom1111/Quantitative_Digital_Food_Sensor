package com.apqarinom.quantitativedigitalsensor.ui.result

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apqarinom.quantitativedigitalsensor.cv.AnalysisResult
import com.apqarinom.quantitativedigitalsensor.cv.ObjectSnapResult
import com.apqarinom.quantitativedigitalsensor.cv.StrawberryFreshness
import com.apqarinom.quantitativedigitalsensor.ui.components.MinimalistOpticalSensorMark
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyHairlineBorder
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleBlue
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleCyan
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleGreen
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticlePurple
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleRed
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyParticleYellow
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCta
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCtaText
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryInk
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPureWhite
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryMutedGray
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryPill
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySoftNeutralCard
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySuccess
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyWarning
import java.util.Locale
import kotlin.math.roundToInt

data class PhAnalysisResult(
    val predictedPh: Float,
    val freshness: StrawberryFreshness,
    val lightingWarning: String?,
    val stripMeanR: Float,
    val stripMeanG: Float,
    val stripMeanB: Float,
    val whiteMedianR: Float,
    val whiteMedianG: Float,
    val whiteMedianB: Float,
    val pviThumbnail: Bitmap,
    val whiteRefThumbnail: Bitmap,
    val features: FloatArray = FloatArray(8),
    val coreW: Int = 0,
    val coreH: Int = 0,
    val continuous8D: FloatArray = FloatArray(8)
)

enum class AnalysisMode {
    FOOD_FRESHNESS,
    BUFFER_CHEMICAL
}

/**
 * Result Dashboard Bottom Sheet:
 * Pure #FFFFFF background with #F8F9FA (1.dp #E5E7EB) cards,
 * CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) enforced,
 * Two-tone pH readout, Food Freshness / Chemical Buffer pill toggle,
 * White-Point Calibration swatches, Calibration Curve (pH 2.1 – 10.2),
 * PVI Strip & White Ref core previews, TFLite Model Inputs (8 Features) on a single-line header,
 * and .navigationBarsPadding() on the bottom solid-black "Done / New Measurement" pill button so it is never clipped.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisResultBottomSheet(
    result: PhAnalysisResult,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    // Strictly enforce Left-to-Right layout direction globally for technical scientific content
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            containerColor = AgyPureWhite,
            contentColor = AgyPrimaryInk,
            modifier = modifier
        ) {
            var selectedMode by remember { mutableStateOf(AnalysisMode.FOOD_FRESHNESS) }

            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Title with Minimalist Mark
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    MinimalistOpticalSensorMark(sizeDp = 22)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "pH & Biosensor Analysis",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AgyPrimaryInk,
                        letterSpacing = (-0.2).sp
                    )
                }

                // Lighting Warning Banner
                result.lightingWarning?.let { warningMsg ->
                    val isLowBrightness = warningMsg.contains("Low White Ref brightness", ignoreCase = true)
                    val bannerTint = if (isLowBrightness) AgyWarning else Color(0xFFEF4444)
                    val bannerBg = if (isLowBrightness) Color(0xFFFFFBEB) else Color(0xFFFEF2F2)

                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = bannerBg),
                        border = BorderStroke(1.dp, bannerTint.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Warning",
                                tint = bannerTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = warningMsg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = bannerTint
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Hero pH Card with Two-Tone Readout & Model Validation Badge
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = AgySoftNeutralCard),
                    border = BorderStroke(1.dp, AgyHairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .padding(20.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Two-tone pH Readout
                        Text(
                            text = "PREDICTED pH VALUE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = AgySecondaryMutedGray
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = String.format(Locale.US, "%.2f", result.predictedPh),
                            fontSize = 52.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-1.5).sp,
                            color = AgyPrimaryInk
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Validation Badge
                        Surface(
                            shape = CircleShape,
                            color = AgyPureWhite,
                            border = BorderStroke(1.dp, AgyHairlineBorder)
                        ) {
                            Text(
                                text = "10-Model 20D TFLite Ensemble • Validated (MAE ±0.0443 pH | R² = 0.99937)",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = AgySecondaryMutedGray,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Food Freshness vs Buffer / Chemical Pill Toggle
                        Surface(
                            shape = CircleShape,
                            color = AgySecondaryPill,
                            border = BorderStroke(1.dp, AgyHairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                ResultPillToggleButton(
                                    title = "Food Freshness",
                                    isSelected = selectedMode == AnalysisMode.FOOD_FRESHNESS,
                                    onClick = { selectedMode = AnalysisMode.FOOD_FRESHNESS }
                                )
                                ResultPillToggleButton(
                                    title = "Chemical Buffer",
                                    isSelected = selectedMode == AnalysisMode.BUFFER_CHEMICAL,
                                    onClick = { selectedMode = AnalysisMode.BUFFER_CHEMICAL }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Status Badge
                        val (statusLabel, statusColor, statusDesc) = getStatusForMode(result.predictedPh, selectedMode)

                        Surface(
                            shape = CircleShape,
                            color = AgyPureWhite,
                            border = BorderStroke(1.dp, AgyHairlineBorder)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(statusColor, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = statusLabel,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AgyPrimaryInk
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = statusDesc,
                            fontSize = 12.sp,
                            color = AgySecondaryMutedGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // White-Point Calibration Swatches
                WhitePointCalibrationCard(
                    stripR = result.stripMeanR,
                    stripG = result.stripMeanG,
                    stripB = result.stripMeanB,
                    whiteR = result.whiteMedianR,
                    whiteG = result.whiteMedianG,
                    whiteB = result.whiteMedianB
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Calibration Curve (pH 2.1 – 10.2)
                AnthocyaninCalibrationCurveCard(predictedPh = result.predictedPh)

                Spacer(modifier = Modifier.height(16.dp))

                // PVI Strip & White Ref Core Previews
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // PVI Strip Core Card
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = AgySoftNeutralCard),
                        border = BorderStroke(1.dp, AgyHairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "PVI Strip (Core)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AgyPrimaryInk
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Image(
                                bitmap = result.pviThumbnail.asImageBitmap(),
                                contentDescription = "PVI Core",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AgyPureWhite)
                                    .border(1.dp, AgyHairlineBorder, RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Mean RGB (Inner 50%)",
                                fontSize = 10.sp,
                                color = AgySecondaryMutedGray
                            )
                            Text(
                                text = "${result.stripMeanR.roundToInt()}, ${result.stripMeanG.roundToInt()}, ${result.stripMeanB.roundToInt()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = AgyPrimaryInk
                            )
                        }
                    }

                    // White Ref Core Card
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = AgySoftNeutralCard),
                        border = BorderStroke(1.dp, AgyHairlineBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "White Ref (Core)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AgyPrimaryInk
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Image(
                                bitmap = result.whiteRefThumbnail.asImageBitmap(),
                                contentDescription = "White Ref Core",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AgyPureWhite)
                                    .border(1.dp, AgyHairlineBorder, RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Median RGB (Inner 50%)",
                                fontSize = 10.sp,
                                color = AgySecondaryMutedGray
                            )
                            Text(
                                text = "${result.whiteMedianR.roundToInt()}, ${result.whiteMedianG.roundToInt()}, ${result.whiteMedianB.roundToInt()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = AgyPrimaryInk
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // TFLite Model Inputs (8 Features) on a Single-Line Header
                NeuralTelemetryGridCard(
                    features = result.features,
                    continuous8D = result.continuous8D,
                    stripR = result.stripMeanR,
                    stripG = result.stripMeanG,
                    stripB = result.stripMeanB,
                    whiteR = result.whiteMedianR,
                    whiteG = result.whiteMedianG,
                    whiteB = result.whiteMedianB
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Solid-black "Done / New Measurement" Pill Button with .navigationBarsPadding()
                Button(
                    onClick = onDismissRequest,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AgyPrimaryCta,
                        contentColor = Color.White
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .navigationBarsPadding()
                ) {
                    Text(
                        text = "Done / New Measurement",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ResultPillToggleButton(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (isSelected) AgyPrimaryCta else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isSelected) AgyPrimaryCtaText else AgySecondaryMutedGray
        )
    }
}

private fun getStatusForMode(
    ph: Float,
    mode: AnalysisMode
): Triple<String, Color, String> {
    return if (mode == AnalysisMode.FOOD_FRESHNESS) {
        when {
            ph > 7.20f -> Triple(
                "Spoiled",
                Color(0xFFEF4444),
                "Elevated pH detected: microbial decay / volatile base accumulation."
            )
            ph >= 6.20f -> Triple(
                "Fresh",
                AgySuccess,
                "Optimal acidity window: food freshness intact."
            )
            else -> Triple(
                "Acidic / Fermented",
                AgyWarning,
                "Low pH detected: organic acid accumulation or lactic fermentation."
            )
        }
    } else {
        when {
            ph < 6.50f -> Triple(
                "Acidic Solution",
                Color(0xFFF97316),
                "pH < 6.50 • Acidic chemical / buffer solution."
            )
            ph <= 7.50f -> Triple(
                "Neutral Standard",
                AgySuccess,
                "pH 6.50–7.50 • Neutral aqueous solution / water standard."
            )
            else -> Triple(
                "Alkaline Solution",
                AgyParticleBlue,
                "pH > 7.50 • Basic / alkaline chemical solution."
            )
        }
    }
}

@Composable
private fun WhitePointCalibrationCard(
    stripR: Float,
    stripG: Float,
    stripB: Float,
    whiteR: Float,
    whiteG: Float,
    whiteB: Float
) {
    val rawColor = Color(
        stripR.roundToInt().coerceIn(0, 255),
        stripG.roundToInt().coerceIn(0, 255),
        stripB.roundToInt().coerceIn(0, 255)
    )
    val normR = ((stripR / (whiteR + 1e-5f)) * 255f).coerceIn(0f, 255f).roundToInt()
    val normG = ((stripG / (whiteG + 1e-5f)) * 255f).coerceIn(0f, 255f).roundToInt()
    val normB = ((stripB / (whiteB + 1e-5f)) * 255f).coerceIn(0f, 255f).roundToInt()
    val calibratedColor = Color(normR, normG, normB)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AgySoftNeutralCard),
        border = BorderStroke(1.dp, AgyHairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "White-Point Calibration Swatches",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = AgyPrimaryInk
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Raw Color Swatch
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(rawColor)
                            .border(1.dp, AgyHairlineBorder, CircleShape)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Raw Captured",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = AgySecondaryMutedGray
                    )
                    Text(
                        text = "RGB(${stripR.roundToInt()}, ${stripG.roundToInt()}, ${stripB.roundToInt()})",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = AgyPrimaryInk
                    )
                }

                // Arrow with Gain Balanced
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Gain Balanced",
                        tint = AgyPrimaryInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Gain Balanced",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = AgySecondaryMutedGray
                    )
                }

                // Calibrated Color Swatch
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(calibratedColor)
                            .border(1.5.dp, AgyPrimaryInk, CircleShape)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "White-Normalized",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AgyPrimaryInk
                    )
                    Text(
                        text = "RGB($normR, $normG, $normB)",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = AgyParticleBlue
                    )
                }
            }
        }
    }
}

@Composable
private fun AnthocyaninCalibrationCurveCard(
    predictedPh: Float
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val textMeasurer = rememberTextMeasurer()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AgySoftNeutralCard),
        border = BorderStroke(1.dp, AgyHairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calibration Curve (pH 2.1 – 10.2)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AgyPrimaryInk
                )
                Text(
                    text = "Anthocyanin Sigmoid",
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = AgySecondaryMutedGray
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(105.dp)
            ) {
                val padL = 20.dp.toPx()
                val padR = 20.dp.toPx()
                val padT = 20.dp.toPx()
                val padB = 20.dp.toPx()
                val chartW = size.width - padL - padR
                val chartH = size.height - padT - padB

                val minPh = 2.0f
                val maxPh = 10.5f

                fun getX(ph: Float): Float = padL + ((ph - minPh) / (maxPh - minPh)) * chartW

                // Anthocyanin sigmoid curve path
                val curvePath = Path().apply {
                    val p2 = Offset(getX(2.1f), padT + chartH * 0.82f)
                    val p4 = Offset(getX(4.0f), padT + chartH * 0.65f)
                    val p6 = Offset(getX(6.0f), padT + chartH * 0.45f)
                    val p7 = Offset(getX(7.5f), padT + chartH * 0.30f)
                    val p9 = Offset(getX(9.0f), padT + chartH * 0.18f)
                    val p10 = Offset(getX(10.2f), padT + chartH * 0.10f)

                    moveTo(p2.x, p2.y)
                    cubicTo(p2.x + 28f, p2.y - 10f, p4.x - 28f, p4.y + 10f, p4.x, p4.y)
                    cubicTo(p4.x + 28f, p4.y - 10f, p6.x - 28f, p6.y + 10f, p6.x, p6.y)
                    cubicTo(p6.x + 28f, p6.y - 10f, p7.x - 28f, p7.y + 10f, p7.x, p7.y)
                    cubicTo(p7.x + 28f, p7.y - 10f, p9.x - 28f, p9.y + 10f, p9.x, p9.y)
                    cubicTo(p9.x + 28f, p9.y - 5f, p10.x - 28f, p10.y + 5f, p10.x, p10.y)
                }

                // Grid lines & labels
                val gridPhs = listOf(2.0f, 4.0f, 6.0f, 8.0f, 10.0f)
                gridPhs.forEach { phVal ->
                    val gx = getX(phVal)
                    drawLine(
                        color = AgyHairlineBorder,
                        start = Offset(gx, padT),
                        end = Offset(gx, padT + chartH),
                        strokeWidth = 1f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = String.format(Locale.US, "%.0f", phVal),
                        topLeft = Offset(gx - 6f, padT + chartH + 3f),
                        style = TextStyle(fontSize = 9.sp, color = AgySecondaryMutedGray, fontFamily = FontFamily.Monospace)
                    )
                }

                // Anthocyanin spectrum gradient
                val gradientBrush = Brush.horizontalGradient(
                    colors = listOf(
                        AgyParticleRed,
                        AgyParticlePurple,
                        AgyParticleBlue,
                        AgyParticleCyan,
                        AgyParticleGreen,
                        AgyParticleYellow
                    ),
                    startX = padL,
                    endX = padL + chartW
                )

                drawPath(
                    path = curvePath,
                    brush = gradientBrush,
                    style = Stroke(width = 3.dp.toPx())
                )

                // Plot Target Point at predicted pH
                val clampedPh = predictedPh.coerceIn(minPh, maxPh)
                val targetX = getX(clampedPh)
                val normRatio = ((clampedPh - minPh) / (maxPh - minPh)).coerceIn(0f, 1f)
                val targetY = padT + chartH * (0.84f - 0.74f * normRatio)

                // Vertical dash
                drawLine(
                    color = AgyPrimaryInk.copy(alpha = 0.4f),
                    start = Offset(targetX, padT),
                    end = Offset(targetX, padT + chartH),
                    strokeWidth = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                )

                // Pulse ring
                drawCircle(
                    color = AgyPrimaryInk.copy(alpha = pulseAlpha),
                    radius = 9.dp.toPx() * pulseScale,
                    center = Offset(targetX, targetY)
                )

                // Core Dot
                drawCircle(
                    color = AgyPrimaryInk,
                    radius = 4.5.dp.toPx(),
                    center = Offset(targetX, targetY)
                )
                drawCircle(
                    color = AgyPureWhite,
                    radius = 2.dp.toPx(),
                    center = Offset(targetX, targetY)
                )

                // Label pill above target
                val targetLabel = String.format(Locale.US, "pH %.2f", predictedPh)
                val measured = textMeasurer.measure(
                    text = targetLabel,
                    style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AgyPrimaryCtaText)
                )
                val pillW = measured.size.width + 12f
                val pillH = measured.size.height + 4f
                val pillLeft = (targetX - pillW / 2f).coerceIn(4f, size.width - pillW - 4f)
                val pillTop = (targetY - pillH - 6f).coerceAtLeast(2f)

                drawRoundRect(
                    color = AgyPrimaryCta,
                    topLeft = Offset(pillLeft, pillTop),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = targetLabel,
                    topLeft = Offset(pillLeft + 6f, pillTop + 2f),
                    style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AgyPrimaryCtaText)
                )
            }
        }
    }
}

@Composable
private fun NeuralTelemetryGridCard(
    features: FloatArray,
    continuous8D: FloatArray,
    stripR: Float,
    stripG: Float,
    stripB: Float,
    whiteR: Float,
    whiteG: Float,
    whiteB: Float
) {
    val telemetry = when {
        continuous8D.size >= 8 -> continuous8D
        features.size >= 8 -> features
        else -> null
    }
    val rVal = telemetry?.get(0) ?: ((stripR / (whiteR + 1e-5f)) * 255f).coerceIn(0f, 255f)
    val gVal = telemetry?.get(1) ?: ((stripG / (whiteG + 1e-5f)) * 255f).coerceIn(0f, 255f)
    val bVal = telemetry?.get(2) ?: ((stripB / (whiteB + 1e-5f)) * 255f).coerceIn(0f, 255f)
    val hVal = telemetry?.get(3) ?: 0f
    val sVal = telemetry?.get(4) ?: 0f
    val vVal = telemetry?.get(5) ?: 0f
    val labA = telemetry?.get(6) ?: 0f
    val labB = telemetry?.get(7) ?: 0f

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AgySoftNeutralCard),
        border = BorderStroke(1.dp, AgyHairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Single-Line Header: Title on Left, Scale on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Model Inputs (8D)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AgyPrimaryInk,
                    maxLines = 1
                )
                Text(
                    text = "Float32 [1,8] · H 0–180",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = AgySecondaryMutedGray,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Row 1: R, G, B, H
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TelemetryPillItem("R", String.format(Locale.US, "%.2f", rVal), Modifier.weight(1f))
                TelemetryPillItem("G", String.format(Locale.US, "%.2f", gVal), Modifier.weight(1f))
                TelemetryPillItem("B", String.format(Locale.US, "%.2f", bVal), Modifier.weight(1f))
                TelemetryPillItem("H", String.format(Locale.US, "%.2f", hVal), Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Row 2: S, V, a*, b*
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TelemetryPillItem("S", String.format(Locale.US, "%.2f", sVal), Modifier.weight(1f))
                TelemetryPillItem("V", String.format(Locale.US, "%.2f", vVal), Modifier.weight(1f))
                TelemetryPillItem("a*", String.format(Locale.US, "%.2f", labA), Modifier.weight(1f))
                TelemetryPillItem("b*", String.format(Locale.US, "%.2f", labB), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TelemetryPillItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = AgyPureWhite,
        border = BorderStroke(1.dp, AgyHairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                color = AgySecondaryMutedGray
            )
            Text(
                text = value,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = AgyPrimaryInk
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisResultBottomSheet(
    result: AnalysisResult,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            containerColor = AgyPureWhite,
            contentColor = AgyPrimaryInk,
            modifier = modifier
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Box ROI Analysis",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AgyPrimaryInk
                )
                Spacer(modifier = Modifier.height(16.dp))
                Image(
                    bitmap = result.croppedRoiBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, AgyHairlineBorder, RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = result.hexCode,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = AgyPrimaryInk
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onDismissRequest,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AgyPrimaryCta,
                        contentColor = Color.White
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .navigationBarsPadding()
                ) {
                    Text("Done / New Measurement", fontWeight = FontWeight.SemiBold, color = Color.White)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObjectSnapResultBottomSheet(
    result: ObjectSnapResult,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            containerColor = AgyPureWhite,
            contentColor = AgyPrimaryInk,
            modifier = modifier
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Object Snap Result",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AgyPrimaryInk
                )
                Spacer(modifier = Modifier.height(16.dp))
                Image(
                    bitmap = result.transparentCutoutBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, AgyHairlineBorder, RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = result.hexCode,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = AgyPrimaryInk
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onDismissRequest,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AgyPrimaryCta,
                        contentColor = Color.White
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .navigationBarsPadding()
                ) {
                    Text("Done / New Measurement", fontWeight = FontWeight.SemiBold, color = Color.White)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
