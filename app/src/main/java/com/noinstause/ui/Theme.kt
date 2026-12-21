package com.noinstause.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Mesma identidade do ícone: violeta sobre fundo quase preto
private val DarkColors = darkColorScheme(
    primary = Color(0xFFB69CFF),
    onPrimary = Color(0xFF21114A),
    primaryContainer = Color(0xFF2E2550),
    onPrimaryContainer = Color(0xFFE6DDFF),
    background = Color(0xFF0F0E17),
    onBackground = Color(0xFFECEAF4),
    surface = Color(0xFF0F0E17),
    onSurface = Color(0xFFECEAF4),
    surfaceContainer = Color(0xFF1A1826),
    surfaceVariant = Color(0xFF24212F),
    onSurfaceVariant = Color(0xFFA9A4BC),
    outlineVariant = Color(0xFF2E2B3B),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF3B1E24),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF6D4DE0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E1FF),
    onPrimaryContainer = Color(0xFF21114A),
    background = Color(0xFFF7F5FC),
    onBackground = Color(0xFF1B1A22),
    surface = Color(0xFFF7F5FC),
    onSurface = Color(0xFF1B1A22),
    surfaceContainer = Color.White,
    surfaceVariant = Color(0xFFEDE9F7),
    onSurfaceVariant = Color(0xFF5F5A70),
    outlineVariant = Color(0xFFE3DEEF),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFE4E1),
    onErrorContainer = Color(0xFF410002),
)

/** Cor de "ativo" (não existe no esquema do Material). */
val ActiveGreen @Composable get() = if (isSystemInDarkTheme()) Color(0xFF7EE0B0) else Color(0xFF1E8E5A)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}
