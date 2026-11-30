package ir.jaroo.ui.theme

import ir.jaroo.R
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Bundled Persian typeface so the UI never falls back to a Latin-first font. */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

private fun text(
    size: Int,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: Int = (size * 1.45).toInt()
) = TextStyle(
    fontFamily = Vazirmatn,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp
)

val Typography = Typography(
    displayLarge = text(52, FontWeight.Bold, 60),
    displayMedium = text(42, FontWeight.Bold, 50),
    displaySmall = text(34, FontWeight.Bold, 42),
    headlineLarge = text(30, FontWeight.Bold, 38),
    headlineMedium = text(26, FontWeight.Bold, 34),
    headlineSmall = text(22, FontWeight.Medium, 30),
    titleLarge = text(20, FontWeight.Medium, 28),
    titleMedium = text(16, FontWeight.Medium, 24),
    titleSmall = text(14, FontWeight.Medium, 20),
    bodyLarge = text(16),
    bodyMedium = text(14),
    bodySmall = text(12),
    labelLarge = text(14, FontWeight.Medium),
    labelMedium = text(12, FontWeight.Medium),
    labelSmall = text(11, FontWeight.Medium)
)
