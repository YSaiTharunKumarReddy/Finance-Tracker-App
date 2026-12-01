package com.upitracker.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val CreditGreen = Color(0xFF1E8E5A)
val CreditGreenDark = Color(0xFF6FE0A8)

// Brand colours: deep ink and plum with a gold accent, used for the hero card in both themes.
val HeroInk = Color(0xFF14141B)
val HeroPlum = Color(0xFF2E2745)
val HeroGold = Color(0xFFE9C46A)
val HeroMint = Color(0xFF6FE0A8)

private val Light = lightColorScheme(
    primary = Color(0xFF1F1B2E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E1F5),
    onPrimaryContainer = Color(0xFF1F1B2E),
    secondary = Color(0xFF1E8E5A),
    tertiary = Color(0xFFB7862A),
    tertiaryContainer = Color(0xFFFFF0CF),
    onTertiaryContainer = Color(0xFF3B2A00),
    background = Color(0xFFF4F2EE),
    surface = Color(0xFFF4F2EE),
    surfaceVariant = Color(0xFFE8E5DF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFAF7),
    surfaceContainer = Color(0xFFEFECE6),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE7E1F5),
    onSecondaryContainer = Color(0xFF1F1B2E),
    outlineVariant = Color(0xFFDAD6CE),
    error = Color(0xFFD1453B),
)

private val Dark = darkColorScheme(
    primary = HeroGold,
    onPrimary = Color(0xFF231A00),
    primaryContainer = Color(0xFF3A3020),
    onPrimaryContainer = Color(0xFFFBE7B5),
    secondary = HeroMint,
    tertiary = Color(0xFFFFB37A),
    tertiaryContainer = Color(0xFF3A2A1C),
    onTertiaryContainer = Color(0xFFFFDCC2),
    background = Color(0xFF0B0B0F),
    surface = Color(0xFF0B0B0F),
    surfaceVariant = Color(0xFF1F1F27),
    surfaceContainerLowest = Color(0xFF07070A),
    surfaceContainerLow = Color(0xFF111117),
    surfaceContainer = Color(0xFF15151C),
    surfaceContainerHigh = Color(0xFF1A1A22),
    surfaceContainerHighest = Color(0xFF1C1C25),
    secondaryContainer = Color(0xFF2E2745),
    onSecondaryContainer = Color(0xFFEDE6FF),
    outlineVariant = Color(0xFF2C2C36),
    error = Color(0xFFFF6B6B),
)

/** Fixed brand palette (no wallpaper colours) so the app looks the same on every phone. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

@Composable
fun creditColor(): Color = if (isSystemInDarkTheme()) CreditGreenDark else CreditGreen
