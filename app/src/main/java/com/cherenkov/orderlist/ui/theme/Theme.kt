package com.cherenkov.orderlist.ui.theme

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

private val BrandBlue = Color(0xFF1B5E9B)
private val BrandBlueDark = Color(0xFF8FC3F0)
private val BrandTeal = Color(0xFF00695C)
private val BrandTealDark = Color(0xFF6FD3C2)

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    secondary = BrandTeal,
)

private val DarkColors = darkColorScheme(
    primary = BrandBlueDark,
    secondary = BrandTealDark,
)

@Composable
fun OrderListTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
