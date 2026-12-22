package com.phoneproof.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Verdict colours. A word and an icon always go with them, so colour is never the only signal. */
@Immutable
data class VerdictColors(val passed: Color, val warning: Color, val failed: Color, val neutral: Color)

private val LightVerdicts = VerdictColors(
    passed = Color(0xFF0B7A3B),
    warning = Color(0xFF855400),
    failed = Color(0xFFB3261E),
    neutral = Color(0xFF58605B),
)

private val DarkVerdicts = VerdictColors(
    passed = Color(0xFF7BD99F),
    warning = Color(0xFFF0BF5C),
    failed = Color(0xFFFFB4AB),
    neutral = Color(0xFFAAB3AD),
)

val LocalVerdictColors = staticCompositionLocalOf { LightVerdicts }

// The green, ink and panel greys match the PDF report, so the two look like one product.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B7A3B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8EFE0),
    onPrimaryContainer = Color(0xFF06381B),
    background = Color.White,
    onBackground = Color(0xFF1A1A1A),
    surface = Color.White,
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFF1F3F1),
    onSurfaceVariant = Color(0xFF58605B),
    surfaceContainerHigh = Color(0xFFF1F3F1),
    surfaceContainerHighest = Color(0xFFE4E8E5),
    outline = Color(0xFF747C77),
    outlineVariant = Color(0xFFDDE1DE),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BD99F),
    onPrimary = Color(0xFF00391A),
    primaryContainer = Color(0xFF17492C),
    onPrimaryContainer = Color(0xFFC6F0D4),
    background = Color(0xFF101411),
    onBackground = Color(0xFFE6EAE7),
    surface = Color(0xFF101411),
    onSurface = Color(0xFFE6EAE7),
    surfaceVariant = Color(0xFF1D2320),
    onSurfaceVariant = Color(0xFFAAB3AD),
    surfaceContainerHigh = Color(0xFF1D2320),
    surfaceContainerHighest = Color(0xFF2C3330),
    outline = Color(0xFF8A938D),
    outlineVariant = Color(0xFF343B37),
)

@Composable
fun PhoneProofTheme(isDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalVerdictColors provides if (isDark) DarkVerdicts else LightVerdicts) {
        MaterialTheme(colorScheme = if (isDark) DarkColors else LightColors, content = content)
    }
}
