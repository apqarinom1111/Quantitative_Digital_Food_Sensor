package com.apqarinom.quantitativedigitalsensor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Minimalist optical sensor mark:
 * 4-spectral calibration dots inspired by Google Antigravity & spectrophotometric optics.
 * Colors: Google Cobalt Blue, Electric Purple, Coral Red, and Emerald Green.
 */
@Composable
fun MinimalistOpticalSensorMark(
    modifier: Modifier = Modifier,
    sizeDp: Int = 18
) {
    Canvas(modifier = modifier.size(sizeDp.dp)) {
        val w = size.width
        val h = size.height
        val r = w * 0.17f
        val cx = w / 2f
        val cy = h / 2f
        val d = w * 0.28f

        // Top: Cobalt Blue
        drawCircle(Color(0xFF2563EB), radius = r, center = Offset(cx, cy - d))
        // Right: Electric Purple
        drawCircle(Color(0xFF8B5CF6), radius = r, center = Offset(cx + d, cy))
        // Bottom: Coral Red
        drawCircle(Color(0xFFEA4335), radius = r, center = Offset(cx, cy + d))
        // Left: Emerald Green
        drawCircle(Color(0xFF10B981), radius = r, center = Offset(cx - d, cy))
    }
}

/**
 * Top Navbar (AntigravityNavbar.kt) — Pinned at top with .statusBarsPadding():
 * - Pure #FFFFFF background, NO border or pill box around the brand name.
 * - Left: Minimalist 4-dot spectrum icon + Team 17203 (17.sp, SemiBold, #111827).
 * - Right: Solid black Scan pill (#000000 background, explicit Color.White text).
 * - Sub-bar announcement strip right below navbar: Tiny solid black NEW pill (Color.White text) + Anthocyanin Optical Biosensor • 63 Lab Samples → (12.sp, #374151).
 */
@Composable
fun StickyTopNavbar(
    modifier: Modifier = Modifier,
    onScanClick: () -> Unit = {},
    onAboutClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFFFFFFF))
            .statusBarsPadding()
    ) {
        // Main Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Minimalist 4-dot spectrum icon + Smart pH Sensor (17.sp, SemiBold, #111827)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onAboutClick)
            ) {
                MinimalistOpticalSensorMark(sizeDp = 18)
                Spacer(modifier = Modifier.width(9.dp))
                Text(
                    text = "Smart pH Sensor",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF111827),
                    letterSpacing = (-0.3).sp
                )
            }

            // Right: Dual Action Pills (Secondary "About" + Primary "Scan") exactly matching Google Antigravity
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Secondary Pill: "About" (matching "Open web app" style)
                Surface(
                    onClick = onAboutClick,
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFFE5E7EB)),
                    contentColor = Color(0xFF111827)
                ) {
                    Text(
                        text = "About",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF111827),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }

                // Primary Pill: "Scan" (matching "Download" solid black pill)
                Surface(
                    onClick = onScanClick,
                    shape = CircleShape,
                    color = Color(0xFF000000),
                    contentColor = Color.White
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Scan",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Sub-bar announcement strip right below navbar
        var isAnnouncementDismissed by remember { mutableStateOf(false) }
        if (!isAnnouncementDismissed) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 0.5.dp,
                        color = Color(0xFFE5E7EB)
                    )
                    .background(Color(0xFFFFFFFF))
                    .padding(vertical = 7.dp, horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.width(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onAboutClick)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFF000000),
                            contentColor = Color.White
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .background(Color(0xFFEA4335), CircleShape)
                                )
                                Text(
                                    text = "NEW",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Anthocyanin Optical Biosensor • 63 Lab Samples →",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF374151),
                            maxLines = 1
                        )
                    }

                    Text(
                        text = "✕",
                        fontSize = 12.sp,
                        color = Color(0xFF9CA3AF),
                        modifier = Modifier
                            .clickable { isAnnouncementDismissed = true }
                            .padding(4.dp)
                    )
                }
            }
        }
    }
}
