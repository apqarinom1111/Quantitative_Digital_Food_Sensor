package com.apqarinom.quantitativedigitalsensor.ui.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.apqarinom.quantitativedigitalsensor.ui.components.MinimalistOpticalSensorMark
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyHairlineBorder
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCta
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryCtaText
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPrimaryInk
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgyPureWhite
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryMutedGray
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySecondaryPill
import com.apqarinom.quantitativedigitalsensor.ui.theme.AgySoftNeutralCard

/**
 * About Screen Dialog displaying project and team information
 * styled with Google Antigravity light editorial design system.
 */
@Composable
fun AboutDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    Dialog(onDismissRequest = onDismissRequest) {
        AboutCard(
            onDismiss = onDismissRequest,
            modifier = modifier
        )
    }
}

@Composable
fun AboutCard(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = AgyPureWhite
        ),
        border = BorderStroke(1.dp, AgyHairlineBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Minimalist Sensor Mark
            MinimalistOpticalSensorMark(sizeDp = 44)

            Spacer(modifier = Modifier.height(14.dp))

            // Two-tone headline
            Text(
                text = "Smart pH Biosensor",
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = AgyPrimaryInk,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Anthocyanin Optical AI • Team 17203",
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                color = AgySecondaryMutedGray,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Team ID Badge Pill
            Surface(
                shape = CircleShape,
                color = AgySoftNeutralCard,
                border = BorderStroke(1.dp, AgyHairlineBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Group,
                        contentDescription = null,
                        tint = AgyPrimaryInk,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Team 17203",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AgyPrimaryInk
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = AgyHairlineBorder)
            Spacer(modifier = Modifier.height(12.dp))

            // Model Architecture & Validation Metrics Section
            Text(
                text = "Model Architecture & Validation Metrics",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = AgyPrimaryInk,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AgySoftNeutralCard,
                border = BorderStroke(1.dp, AgyHairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AgyPureWhite,
                            border = BorderStroke(1.dp, AgyHairlineBorder)
                        ) {
                            Text(
                                text = "Validation MAE: ±0.0443 pH",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AgyPrimaryInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = AgyPureWhite,
                            border = BorderStroke(1.dp, AgyHairlineBorder)
                        ) {
                            Text(
                                text = "R² Score: 0.99937",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AgyPrimaryInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Pipeline: 10-Model 20D Spectrophotometric TFLite Ensemble + Bradford D65 Adaptation (Linear White Ref = 0.450346, 9-Subpatch Median)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = AgySecondaryMutedGray,
                        lineHeight = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = AgyHairlineBorder)
            Spacer(modifier = Modifier.height(16.dp))

            // Team Members Section
            Text(
                text = "Project Contributors",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = AgyPrimaryInk,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(10.dp))

            val teamMembers = listOf(
                "Mazen Wael",
                "Abdelrahim Youssef",
                "Youssef Amr",
                "Ahmed Mohamed"
            )

            teamMembers.forEach { member ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AgySoftNeutralCard,
                    border = BorderStroke(1.dp, AgyHairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(AgySecondaryPill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = AgySecondaryMutedGray,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = member,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = AgyPrimaryInk
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Solid black pill button with explicit Color.White text
            Button(
                onClick = onDismiss,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AgyPrimaryCta,
                    contentColor = androidx.compose.ui.graphics.Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = "Close",
                    color = androidx.compose.ui.graphics.Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
