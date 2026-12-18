package com.seupacote.dynamicisland.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4CF0B0),
    onPrimary = Color(0xFF00382A),
    secondary = Color(0xFFFF8FB1),
    tertiary = Color(0xFFFFD54F),
    background = Color(0xFF0B0F1A),
    surface = Color(0xFF0B0F1A),
    surfaceContainer = Color(0xFF151B2B),
    surfaceContainerHigh = Color(0xFF1C2336),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF00876A),
    secondary = Color(0xFFB4235A),
    tertiary = Color(0xFF7A5900),
)

@Composable
fun IslandTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
