package com.upitracker.app.ui.theme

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

val CreditGreen = Color(0xFF2E7D32)
val CreditGreenDark = Color(0xFF81C784)

private val Light = lightColorScheme(primary = Color(0xFF1B5E20), secondary = Color(0xFF00695C))
private val Dark = darkColorScheme(primary = Color(0xFFA5D6A7), secondary = Color(0xFF80CBC4))

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun creditColor(): Color = if (isSystemInDarkTheme()) CreditGreenDark else CreditGreen
