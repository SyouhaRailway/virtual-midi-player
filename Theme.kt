package com.example.virtualmidiplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBg = Color(0xFF090B10)
val StudioSurface = Color(0xFF121620)
val StudioSurfaceElevated = Color(0xFF191F2E)
val StudioBorder = Color(0xFF252D40)

val AccentCyan = Color(0xFF22D3EE)
val AccentViolet = Color(0xFFA78BFA)
val AccentEmerald = Color(0xFF10B981)
val AccentAmber = Color(0xFFF59E0B)
val AccentRose = Color(0xFFF43F5E)

val TextPrimary = Color(0xFFF3F6FC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

private val StudioColorScheme = darkColorScheme(
    primary = AccentCyan,
    secondary = AccentViolet,
    tertiary = AccentEmerald,
    background = StudioBg,
    surface = StudioSurface,
    surfaceVariant = StudioSurfaceElevated,
    onPrimary = Color(0xFF041016),
    onSecondary = Color(0xFF160B2E),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = StudioBorder
)

@Composable
fun VirtualMidiPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColorScheme,
        content = content
    )
}
