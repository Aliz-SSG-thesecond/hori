package com.hori.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF000000)
private val Paper = Color(0xFFFFFFFF)
private val Muted = Color(0xFF8E8E8E)
private val Surface = Color(0xFF101010)
private val SurfaceHigh = Color(0xFF1C1C1C)
private val Hairline = Color(0xFF2A2A2A)

/**
 * One dark scheme for the whole app. Reels are always dark, and onboarding /
 * settings share it so route changes never flash a different background.
 */
private val HoriColors = darkColorScheme(
    primary = Paper,
    onPrimary = Ink,
    primaryContainer = SurfaceHigh,
    onPrimaryContainer = Paper,
    secondary = Muted,
    onSecondary = Ink,
    background = Ink,
    onBackground = Paper,
    surface = Surface,
    onSurface = Paper,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = Muted,
    outline = Hairline,
    outlineVariant = Hairline,
    error = Color(0xFFFF5A5F),
)

@Composable
fun HoriTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HoriColors,
        typography = Typography(),
        content = content,
    )
}
