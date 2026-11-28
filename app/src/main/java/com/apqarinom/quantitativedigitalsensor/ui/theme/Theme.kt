package com.apqarinom.quantitativedigitalsensor.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val AntigravityLightColorScheme = lightColorScheme(
    primary = AgyPrimaryCta,
    onPrimary = Color.White,
    secondary = AgySecondaryPill,
    onSecondary = AgyPrimaryInk,
    tertiary = AgyParticleBlue,
    onTertiary = Color.White,
    background = AgyPureWhite,
    onBackground = AgyPrimaryInk,
    surface = AgyPureWhite,
    onSurface = AgyPrimaryInk,
    surfaceVariant = AgySoftNeutralCard,
    onSurfaceVariant = AgySecondaryMutedGray,
    outline = AgyHairlineBorder,
    outlineVariant = AgyHairlineBorder
)

@Composable
fun QuantitativeDigitalSensorTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = AntigravityLightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = AgyPureWhite.toArgb()
                window.navigationBarColor = AgyPureWhite.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
