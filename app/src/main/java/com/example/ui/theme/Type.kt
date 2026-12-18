package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Static single-weight TTFs preserved for dedicated display/numeric badges without altering
// existing currency/amount scaling rules.
val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal)
)

val ManropeFontFamily = FontFamily(
    Font(R.font.manrope, FontWeight.Normal)
)

val NumericDisplayFontFamily = ManropeFontFamily

// Use Android's native multi-weight optical SansSerif family (Noto Sans Bengali + Roboto)
// for Bengali and UI text so Regular (400), Medium (500), SemiBold (600), and Bold (700)
// render with genuine optical stroke weights and crisp Bengali matras/conjuncts instead of
// synthetic fake-bolding over a Latin-only subset TTF.
val HindSiliguriFamily = FontFamily.SansSerif

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Normal)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

// Elegant luxury editorial serif display font for the "My Reckon" brand wordmark
val BrandLuxurySerifFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.SemiBold),
    Font(R.font.playfair_display, FontWeight.Bold)
)

// Premium tabular-nums numeric display styles for Home balances, spend metrics, and account cards
// (currency/amount scaling rules intentionally kept unchanged)
val NumericHeroBalanceStyle = TextStyle(
    fontFamily = NumericDisplayFontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 30.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.6).sp,
    fontFeatureSettings = "tnum"
)

val NumericSummaryPrimaryStyle = TextStyle(
    fontFamily = NumericDisplayFontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 21.sp,
    lineHeight = 26.sp,
    letterSpacing = (-0.45).sp,
    fontFeatureSettings = "tnum"
)

val NumericSummarySecondaryStyle = TextStyle(
    fontFamily = NumericDisplayFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 15.5.sp,
    lineHeight = 20.sp,
    letterSpacing = (-0.25).sp,
    fontFeatureSettings = "tnum"
)

val NumericInlineMetricStyle = TextStyle(
    fontFamily = NumericDisplayFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 13.5.sp,
    lineHeight = 18.sp,
    letterSpacing = (-0.2).sp,
    fontFeatureSettings = "tnum"
)

val NumericCardBalanceStyle = TextStyle(
    fontFamily = NumericDisplayFontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 26.5.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.5).sp,
    fontFeatureSettings = "tnum"
)

val NumericCompactCardBalanceStyle = TextStyle(
    fontFamily = NumericDisplayFontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 24.5.sp,
    lineHeight = 30.sp,
    letterSpacing = (-0.45).sp,
    fontFeatureSettings = "tnum"
)

val NumericPeekingBadgeStyle = TextStyle(
    fontFamily = NumericDisplayFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 12.5.sp,
    lineHeight = 16.sp,
    letterSpacing = (-0.15).sp,
    fontFeatureSettings = "tnum"
)

fun appTypography(isBangla: Boolean): Typography {
    // Multi-weight optical SansSerif ensures crisp Bengali (Noto Sans Bengali) and English (Roboto)
    // rendering with clear Bold/SemiBold headings vs. comfortable Regular body/helper text.
    val uiFont = FontFamily.SansSerif

    return if (isBangla) {
        // Bengali script needs zero negative letter-spacing (to keep matra connections seamless)
        // and slightly taller line-heights (~1.42x–1.48x) so vowel signs & conjuncts breathe cleanly.
        Typography(
            displayLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 34.sp,
                lineHeight = 44.sp,
                letterSpacing = 0.sp
            ),
            headlineLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                lineHeight = 36.sp,
                letterSpacing = 0.sp
            ),
            headlineMedium = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                lineHeight = 30.sp,
                letterSpacing = 0.sp
            ),
            titleLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 18.5.sp,
                lineHeight = 27.sp,
                letterSpacing = 0.sp
            ),
            titleMedium = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.sp
            ),
            titleSmall = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                lineHeight = 21.sp,
                letterSpacing = 0.sp
            ),
            bodyLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 15.5.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.sp
            ),
            bodyMedium = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                letterSpacing = 0.sp
            ),
            bodySmall = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.sp
            ),
            labelLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.sp
            ),
            labelMedium = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.sp
            ),
            labelSmall = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.sp
            )
        )
    } else {
        Typography(
            displayLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 34.sp,
                lineHeight = 42.sp,
                letterSpacing = (-0.35).sp
            ),
            headlineLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 27.sp,
                lineHeight = 35.sp,
                letterSpacing = (-0.25).sp
            ),
            headlineMedium = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                lineHeight = 29.sp,
                letterSpacing = (-0.15).sp
            ),
            titleLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.1).sp
            ),
            titleMedium = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 23.sp,
                letterSpacing = 0.sp
            ),
            titleSmall = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.sp
            ),
            bodyLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                lineHeight = 22.5.sp,
                letterSpacing = 0.sp
            ),
            bodyMedium = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.sp
            ),
            bodySmall = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 17.5.sp,
                letterSpacing = 0.05.sp
            ),
            labelLarge = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.05.sp
            ),
            labelMedium = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                letterSpacing = 0.1.sp
            ),
            labelSmall = TextStyle(
                fontFamily = uiFont,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 15.5.sp,
                letterSpacing = 0.15.sp
            )
        )
    }
}
