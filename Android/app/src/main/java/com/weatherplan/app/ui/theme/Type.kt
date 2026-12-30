package com.weatherplan.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.weatherplan.app.R

/**
 * Inter (Open Font License, see licenses/Inter-OFL.txt), one variable font file for every weight.
 * Android 7.x can't apply weight variations, so it draws Inter at its regular weight there.
 */
@OptIn(ExperimentalTextApi::class) // variable-font weights; stable in practice since Compose 1.3
private fun inter(weight: FontWeight) = Font(
    R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

private val AppFont = FontFamily(inter(FontWeight.Normal), inter(FontWeight.Medium))

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) =
    TextStyle(fontFamily = AppFont, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp)

// Two weights only (Normal, Medium); big type and tight tracking for headings.
val Typography = Typography(
    displayMedium = style(56, 60, FontWeight.Normal, -1.5),   // the temperature on the Near you card
    headlineLarge = style(32, 38, FontWeight.Medium, -0.5),
    headlineMedium = style(28, 34, FontWeight.Medium, -0.4),
    headlineSmall = style(24, 30, FontWeight.Medium, -0.25),
    titleLarge = style(20, 26, FontWeight.Medium),
    titleMedium = style(16, 22, FontWeight.Medium),
    bodyLarge = style(16, 24),
    bodyMedium = style(14, 20),
    bodySmall = style(12, 16),
    labelLarge = style(13, 18, FontWeight.Medium, 0.2),
    labelMedium = style(12, 16, FontWeight.Medium, 0.2),
    labelSmall = style(11, 14, FontWeight.Medium, 0.3)
)
