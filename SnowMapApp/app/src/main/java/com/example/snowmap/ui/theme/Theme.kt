package com.example.snowmap.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val HeaderGray = Color(0xFF505050)

/** Dark in day and night, so the snow colours always sit on the same background. */
private val MapColorScheme = darkColorScheme(
    primary = Color(0xFFE0A21B),
    onPrimary = Color(0xFF201600),
    secondaryContainer = Color(0xFFB57F00),
    onSecondaryContainer = Color.White,
    background = HeaderGray,
    surface = HeaderGray,
    surfaceContainerLow = Color(0xFF454545),
    surfaceContainerHigh = Color(0xFF454545),
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFD0D0D0)
)

@Composable
fun SnowMapTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = HeaderGray.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = MapColorScheme,
        typography = Typography,
        content = content
    )
}
