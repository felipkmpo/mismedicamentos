package com.felipe.mismedicamentos.ui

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

/** Colores para distinguir cada medicamento. */
val MedColors = listOf(
    Color(0xFF0F766E), // verde azulado
    Color(0xFF2563EB), // azul
    Color(0xFF9333EA), // morado
    Color(0xFFDB2777), // rosado
    Color(0xFFEA580C), // naranja
    Color(0xFFCA8A04), // mostaza
    Color(0xFF16A34A), // verde
    Color(0xFF64748B), // gris
)

fun medColor(index: Int): Color = MedColors[((index % MedColors.size) + MedColors.size) % MedColors.size]

private val Light = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF475569),
    tertiary = Color(0xFFB45309),
    background = Color(0xFFF7F9F8),
    surface = Color(0xFFF7F9F8),
    error = Color(0xFFB91C1C),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF115E59),
    onPrimaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    error = Color(0xFFF87171),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
