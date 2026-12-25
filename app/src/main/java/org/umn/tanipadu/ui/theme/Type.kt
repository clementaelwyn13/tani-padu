package org.umn.tanipadu.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.umn.tanipadu.R

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = spacing.sp,
)

val TaniTypography = Typography(
    displayLarge = style(40, 48, FontWeight.Bold, -0.5),
    displayMedium = style(34, 40, FontWeight.Bold, -0.5),
    displaySmall = style(28, 34, FontWeight.Bold, -0.25),
    headlineLarge = style(26, 32, FontWeight.Bold, -0.25),
    headlineMedium = style(22, 28, FontWeight.Bold, -0.2),
    headlineSmall = style(20, 26, FontWeight.SemiBold, -0.2),
    titleLarge = style(17, 25, FontWeight.SemiBold),
    titleMedium = style(15, 22, FontWeight.SemiBold),
    titleSmall = style(14, 21, FontWeight.SemiBold),
    bodyLarge = style(15, 24, FontWeight.Normal),
    bodyMedium = style(14, 22, FontWeight.Normal),
    bodySmall = style(12, 18, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 17, FontWeight.Medium),
    labelSmall = style(11, 15, FontWeight.Medium, 0.2),
)

val PriceLarge = style(24, 30, FontWeight.Bold, -0.25)
val SellerBody = style(16, 22, FontWeight.Normal)

fun TextStyle.angka(): TextStyle = copy(fontFeatureSettings = "tnum")
