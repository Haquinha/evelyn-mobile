package br.luigi.evelyn.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Serifa nos títulos (grimório), sem serifa no texto (leitura). Fontes do sistema: zero peso no APK.
private fun titulo(tamanho: Int, linha: Int, peso: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = FontFamily.Serif, fontWeight = peso, fontSize = tamanho.sp, lineHeight = linha.sp)

private fun texto(tamanho: Int, linha: Int, peso: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = peso, fontSize = tamanho.sp, lineHeight = linha.sp)

val EvelynTipografia = Typography(
    displayLarge = titulo(48, 56),
    displayMedium = titulo(40, 48),
    headlineLarge = titulo(32, 40),
    headlineMedium = titulo(24, 32),
    titleLarge = titulo(22, 28),
    titleMedium = titulo(16, 24, FontWeight.SemiBold),
    bodyLarge = texto(16, 24),
    bodyMedium = texto(14, 20),
    bodySmall = texto(12, 16),
    labelLarge = texto(14, 20, FontWeight.Medium),
    labelMedium = texto(12, 16, FontWeight.Medium),
    labelSmall = texto(11, 16, FontWeight.Medium)
)
