package com.apqarinom.quantitativedigitalsensor.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.KeyboardTab
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardCommandKey
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apqarinom.quantitativedigitalsensor.ui.particles.AntigravityParticleCanvas
import com.apqarinom.quantitativedigitalsensor.ui.particles.ParticleMorphTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * 1. Hero Section (Screenshot 1 & ref-page):
 * Pure Open #FFFFFF Space, ZERO Cards:
 * Centered vertically in the viewport over the live particle ring:
 *   1. Brand Mark Above Title (NO border/pill): Small 4-dot spectrum icon + Smart pH Sensor (16.sp, Medium, #111827).
 *   2. Staggered Word-by-Word Typewriter Reveal Headline (#000000, 34.sp, Bold, -1.2.sp letter spacing):
 *      "Measure" "acidity" "with"
 *      "neural" "optical" "precision" + Blinking Cursor
 *   3. Exact Dual Pill Buttons (Centered side-by-side):
 *      - Left pill: How it works (#F3F4F6 background, #111827 text).
 *      - Right pill: Start Scan (#000000 solid black background, explicit Color.White text & camera icon).
 */
@Composable
fun AntigravityHeroSection(
    onStartScanClick: () -> Unit,
    onHowItWorksClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val line1Words = remember { listOf("Measure", "acidity", "with") }
    val line2Words = remember { listOf("neural", "optical", "precision") }
    val totalWords = line1Words.size + line2Words.size

    val wordAlphas = remember { List(totalWords) { Animatable(0f) } }
    val wordYOffsets = remember { List(totalWords) { Animatable(16f) } }
    val cursorAlpha = remember { Animatable(1f) }
    val buttonsAlpha = remember { Animatable(0f) }

    // Staggered word-by-word typewriter entrance
    LaunchedEffect(Unit) {
        for (i in 0 until totalWords) {
            launch {
                delay(i * 115L + 100L)
                launch {
                    wordAlphas[i].animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
                    )
                }
                wordYOffsets[i].animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
                )
            }
        }
        delay(totalWords * 115L + 150L)
        buttonsAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
    }

    // Blinking typewriter cursor
    LaunchedEffect(Unit) {
        cursorAlpha.animateTo(
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 530, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(540.dp)
            .background(Color(0xFFFFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        // Live continuous 60fps hero radial ring with micro-dust
        AntigravityParticleCanvas(
            modifier = Modifier.matchParentSize(),
            morphTarget = ParticleMorphTarget.HERO_RING,
            isInteractiveTouchEnabled = true
        )

        // Centered vertically in the viewport over the live particle ring
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Brand Mark Above Title (NO border/pill): Small 4-dot spectrum icon + Smart pH Sensor (16.sp, Medium, #111827)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                MinimalistOpticalSensorMark(sizeDp = 18)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Smart pH Sensor",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF111827)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2. Word-by-word Typewriter Headline: Line 1
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                line1Words.forEachIndexed { idx, word ->
                    Text(
                        text = word,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF000000),
                        letterSpacing = (-1.2).sp,
                        modifier = Modifier
                            .alpha(wordAlphas[idx].value)
                            .offset(y = wordYOffsets[idx].value.dp)
                    )
                    if (idx < line1Words.lastIndex) {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Line 2 + Blinking Typewriter Cursor
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                line2Words.forEachIndexed { idx, word ->
                    val globalIdx = line1Words.size + idx
                    Text(
                        text = word,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF000000),
                        letterSpacing = (-1.2).sp,
                        modifier = Modifier
                            .alpha(wordAlphas[globalIdx].value)
                            .offset(y = wordYOffsets[globalIdx].value.dp)
                    )
                    if (idx < line2Words.lastIndex) {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }

                // Typewriter cursor
                Box(
                    modifier = Modifier
                        .padding(start = 5.dp)
                        .width(3.dp)
                        .height(30.dp)
                        .alpha(cursorAlpha.value)
                        .background(Color(0xFF111827))
                )
            }

            Spacer(modifier = Modifier.height(30.dp))

            // 3. Exact Dual Pill Buttons (Centered side-by-side)
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(buttonsAlpha.value)
            ) {
                // Left pill: How it works (#F3F4F6 background, #111827 text)
                Surface(
                    onClick = onHowItWorksClick,
                    shape = CircleShape,
                    color = Color(0xFFF3F4F6),
                    border = BorderStroke(0.8.dp, Color(0xFFE5E7EB)),
                    contentColor = Color(0xFF111827),
                    modifier = Modifier.height(44.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "How it works",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF111827)
                        )
                    }
                }

                // Right pill: Start Scan (#000000 solid black background, explicit Color.White text & camera icon)
                Surface(
                    onClick = onStartScanClick,
                    shape = CircleShape,
                    color = Color(0xFF000000),
                    contentColor = Color.White,
                    modifier = Modifier.height(44.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Start Scan",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Start Scan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * 2. Middle Scroll Section (Screenshot 2 & 01_index.html):
 * - Horizontal undulating wave of circular icon badges floating in continuous motion.
 * - Scroll-scrubbed KineticHeading editorial statement revealing word-by-word.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AntigravityFloatingIconWaveSection(
    scrollProgress: Float = 1f,
    modifier: Modifier = Modifier
) {
    var frameNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { frameNanos = it }
        }
    }

    val time = (frameNanos / 1_000_000_000.0).toFloat()
    val scrollState = rememberScrollState()

    val icons = remember {
        listOf(
            Icons.Default.AccountTree,
            null, // 4-dot spectrum mark
            Icons.Default.Publish,
            Icons.Default.Folder,
            Icons.Default.Code,
            Icons.Default.ViewInAr,
            Icons.AutoMirrored.Filled.KeyboardTab,
            Icons.Default.AutoAwesome,
            Icons.AutoMirrored.Filled.KeyboardReturn,
            Icons.Default.KeyboardCommandKey,
            Icons.Default.GridView,
            Icons.Default.CheckCircleOutline,
            Icons.Default.StarRate,
            Icons.Default.DataObject
        )
    }

    val statementWords = remember {
        "Smart pH Sensor is our optical intelligence platform, allowing anyone to measure acidity with neural precision.".split(" ")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFFFFFFF))
            .padding(vertical = 48.dp)
    ) {
        // Continuous Undulating Wave of Floating Circular Icon Badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icons.forEachIndexed { i, icon ->
                val waveOffset = sin(time * 1.8f + i * 0.45f) * 16f
                FloatingIconBadge(
                    icon = icon,
                    offsetY = waveOffset
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        // Large Editorial Statement with Scroll-Triggered Word Scrub (KineticHeading)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                // Wrap text with word-by-word opacity scrubbing
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val numWords = statementWords.size
                    statementWords.forEachIndexed { j, word ->
                        val wordStart = j.toFloat() / numWords.toFloat()
                        val wordEnd = (j + 1).toFloat() / numWords.toFloat()
                        val wordAlpha = when {
                            scrollProgress <= wordStart -> 0.18f
                            scrollProgress >= wordEnd -> 1.0f
                            else -> 0.18f + 0.82f * ((scrollProgress - wordStart) / (wordEnd - wordStart))
                        }
                        val wordY = if (wordAlpha < 0.9f) 3.dp * (1f - wordAlpha) else 0.dp

                        Text(
                            text = word,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF000000).copy(alpha = wordAlpha),
                            lineHeight = 38.sp,
                            letterSpacing = (-0.6).sp,
                            modifier = Modifier.offset(y = wordY)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingIconBadge(
    icon: ImageVector?,
    offsetY: Float
) {
    Surface(
        shape = CircleShape,
        color = Color(0xFFF9FAFB),
        border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
        modifier = Modifier
            .offset(y = offsetY.dp)
            .size(54.dp),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier.padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF1F2937),
                    modifier = Modifier.size(24.dp)
                )
            } else {
                MinimalistOpticalSensorMark(sizeDp = 22)
            }
        }
    }
}

/**
 * 3. Dual-Column Code Brackets { } Section (Screenshot 3 & ref-page):
 * BOTH columns side-by-side on the open canvas (zero cards, zero gray boxes):
 * - Left column framed by scroll-morphing { } code brackets:
 *   Badge: "Available at no charge" | Header: "For developers" | Subhead: "Achieve new heights" | Button: "Download"
 * - Right column:
 *   Badge: "Now Available!" | Header: "For organizations" | Subhead: "Level up your entire team" | Button: "Read More"
 * Surrounded by subtle drifting background specks across the open canvas.
 */
@Composable
fun AntigravityDualColumnBracketsSection(
    scrollProgress: Float = 1f,
    onDownloadClick: () -> Unit,
    onReadMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val revealAlpha = (scrollProgress * 1.5f).coerceIn(0.15f, 1f)
    val revealY = (24f * (1f - scrollProgress.coerceIn(0f, 1f))).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFFFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        // Framed by morphing { } blue micro-dots
        AntigravityParticleCanvas(
            modifier = Modifier.matchParentSize(),
            morphTarget = ParticleMorphTarget.BRACKETS,
            isInteractiveTouchEnabled = false
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 60.dp)
                .alpha(revealAlpha)
                .offset(y = revealY),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(56.dp)
        ) {
            // Left Column Block: For developers (Framed by { })
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Badge Pill: Available at no charge
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xEEFFFFFF),
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB))
                ) {
                    Text(
                        text = "Available at no charge",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4B5563),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "For developers",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF000000),
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Achieve new heights",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xFF4B5563),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "White-Point Calibration & real-time edge OpenCV color normalization under any ambient illuminant.",
                    fontSize = 13.5.sp,
                    color = Color(0xFF6B7280),
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    onClick = onDownloadClick,
                    shape = CircleShape,
                    color = Color(0xFF000000),
                    contentColor = Color.White,
                    modifier = Modifier.height(42.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 26.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Download",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            // Right Column Block: For organizations
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Badge Pill: Now Available!
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xEEFFFFFF),
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB))
                ) {
                    Text(
                        text = "Now Available!",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4B5563),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "For organizations",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF000000),
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Level up your entire team",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xFF4B5563),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "10-Model 20D Spectrophotometric TFLite Ensemble validated at ±0.0443 pH MAE and R² = 0.99937.",
                    fontSize = 13.5.sp,
                    color = Color(0xFF6B7280),
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    onClick = onReadMoreClick,
                    shape = CircleShape,
                    color = Color(0xFFF3F4F6),
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                    contentColor = Color(0xFF111827),
                    modifier = Modifier.height(42.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 26.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Read More",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF111827)
                        )
                    }
                }
            }
        }
    }
}

/** Backwards-compatibility aliases */
@Composable
fun AntigravitySectionWhitePointCalibration(modifier: Modifier = Modifier) {
    AntigravityDualColumnBracketsSection(onDownloadClick = {}, onReadMoreClick = {}, modifier = modifier)
}

@Composable
fun AntigravitySectionLoocvValidated(modifier: Modifier = Modifier) {
    Box(modifier = modifier)
}
