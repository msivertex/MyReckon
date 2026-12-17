package com.example.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AppColourTheme

@Immutable
data class CrystalColors(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasMid: Color,
    val canvasBottom: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val assetGreen: Color,
    val assetGreenBg: Color,
    val liabilityRed: Color,
    val liabilityRedBg: Color,
    val warningAmber: Color,
    val warningAmberBg: Color,
    val navBarBackground: Color,
    val mutedText: Color,
    val numericInk: Color,
    val bdtNumericInk: Color,
    val kwdNumericInk: Color
) {
    fun amountColorForCurrency(currencyCode: String, defaultColor: Color = numericInk): Color = when {
        currencyCode.equals("KWD", ignoreCase = true) -> kwdNumericInk
        currencyCode.equals("BDT", ignoreCase = true) -> bdtNumericInk
        else -> defaultColor
    }
}

private fun resolveThemeTokens(
    colourTheme: AppColourTheme,
    customThemeColorArgb: Long
): DerivedSeedPalette {
    return if (colourTheme == AppColourTheme.CUSTOM) {
        ThemeContrastEngine.derivePaletteFromSeed(Color(customThemeColorArgb.toInt()))
    } else {
        DerivedSeedPalette(
            seed = colourTheme.lightPrimary,
            lightPrimary = ThemeContrastEngine.ensureReadableAccent(
                accent = colourTheme.lightPrimary,
                surface = Color.White,
                isDark = false,
                minContrast = 4.5
            ),
            lightSecondary = ThemeContrastEngine.ensureReadableAccent(
                accent = colourTheme.lightSecondary,
                surface = Color.White,
                isDark = false,
                minContrast = 3.6
            ),
            lightCanvasTint = colourTheme.lightCanvasTint,
            darkPrimary = ThemeContrastEngine.ensureReadableAccent(
                accent = colourTheme.darkPrimary,
                surface = DarkSurfaceGlass,
                isDark = true,
                minContrast = 4.8
            ),
            darkSecondary = ThemeContrastEngine.ensureReadableAccent(
                accent = colourTheme.darkSecondary,
                surface = DarkSurfaceGlass,
                isDark = true,
                minContrast = 4.5
            ),
            previewGradient = colourTheme.previewGradient
        )
    }
}

/**
 * Single source of truth for the solid root/window canvas color matching [AmarHisabTheme],
 * shared with [com.example.data.local.StartupThemeCache] and [com.example.MainActivity]
 * so the native Activity window and Compose frame 0 match pixel-for-pixel with zero flash.
 */
fun resolveThemeCanvasColor(
    darkTheme: Boolean,
    colourTheme: AppColourTheme = AppColourTheme.SKY_CYAN,
    customThemeColorArgb: Long = 0xFF0284C7L
): Color {
    if (darkTheme) return DarkCanvasMid
    val tokens = resolveThemeTokens(colourTheme, customThemeColorArgb)
    return if (colourTheme == AppColourTheme.SKY_CYAN) {
        LightCanvasMid
    } else {
        lerp(tokens.lightCanvasTint, Color.White, 0.45f)
    }
}

private fun buildLightCrystalColors(
    colourTheme: AppColourTheme,
    tokens: DerivedSeedPalette
): CrystalColors {
    val tint = tokens.lightCanvasTint
    return CrystalColors(
        isDark = false,
        canvasTop = if (colourTheme == AppColourTheme.SKY_CYAN) LightCanvasTop else tint,
        canvasMid = if (colourTheme == AppColourTheme.SKY_CYAN) LightCanvasMid else lerp(tint, Color.White, 0.45f),
        canvasBottom = if (colourTheme == AppColourTheme.SKY_CYAN) LightCanvasBottom else lerp(tint, Color.White, 0.78f),
        glassSurface = Color.White.copy(alpha = 0.76f),
        glassSurfaceElevated = Color.White.copy(alpha = 0.92f),
        glassBorder = lerp(tokens.lightPrimary, Color.White, 0.80f),
        glassHighlight = tokens.lightSecondary.copy(alpha = 0.24f),
        orbPrimary = tokens.lightPrimary.copy(alpha = 0.14f),
        orbSecondary = tokens.lightSecondary.copy(alpha = 0.18f),
        assetGreen = Color(0xFF047857),
        assetGreenBg = Color(0xFFD1FAE5),
        liabilityRed = Color(0xFFBE123C),
        liabilityRedBg = Color(0xFFFFE4E6),
        warningAmber = Color(0xFFB45309),
        warningAmberBg = Color(0xFFFEF3C7),
        navBarBackground = Color.White.copy(alpha = 0.92f),
        mutedText = Color(0xFF475569),
        numericInk = CharcoalSlateInk,
        bdtNumericInk = BdtPureBlackInk,
        kwdNumericInk = KwdDarkBlueLight
    )
}

private fun buildDarkCrystalColors(tokens: DerivedSeedPalette): CrystalColors {
    val navTint = lerp(Color(0xFF0E1525), tokens.darkPrimary, 0.06f)
    return CrystalColors(
        isDark = true,
        canvasTop = DarkCanvasTop,
        canvasMid = DarkCanvasMid,
        canvasBottom = DarkCanvasBottom,
        glassSurface = DarkSurfaceGlass,
        glassSurfaceElevated = DarkSurfaceElevated,
        glassBorder = Color.White.copy(alpha = 0.14f),
        glassHighlight = tokens.darkPrimary.copy(alpha = 0.10f),
        orbPrimary = Color.Transparent,
        orbSecondary = Color.Transparent,
        assetGreen = Color(0xFF34D399),
        assetGreenBg = Color(0xFF0A2920),
        liabilityRed = Color(0xFFFB7185),
        liabilityRedBg = Color(0xFF2D1219),
        warningAmber = Color(0xFFFBBF24),
        warningAmberBg = Color(0xFF2E2009),
        navBarBackground = navTint,
        mutedText = Color(0xFFB4C2D4),
        numericInk = CrispDarkNumericInk,
        bdtNumericInk = CrispDarkNumericInk,
        kwdNumericInk = KwdDarkBlueDark
    )
}

private val DefaultLightCrystalColors = buildLightCrystalColors(
    AppColourTheme.SKY_CYAN,
    resolveThemeTokens(AppColourTheme.SKY_CYAN, 0xFF0284C7L)
)

val LocalCrystalColors = staticCompositionLocalOf { DefaultLightCrystalColors }

private fun buildLightColorScheme(
    colourTheme: AppColourTheme,
    tokens: DerivedSeedPalette
) = run {
    val primary = tokens.lightPrimary
    val secondary = tokens.lightSecondary
    val primaryContainer = lerp(primary, Color.White, 0.80f)
    val secondaryContainer = lerp(secondary, Color.White, 0.82f)
    val bg = if (colourTheme == AppColourTheme.SKY_CYAN) LightCanvasMid else lerp(tokens.lightCanvasTint, Color.White, 0.45f)
    val surfaceVar = if (colourTheme == AppColourTheme.SKY_CYAN) Color(0xFFE6F4FA) else lerp(tokens.lightCanvasTint, Color.White, 0.30f)

    lightColorScheme(
        primary = primary,
        onPrimary = ThemeContrastEngine.bestOnColor(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = ThemeContrastEngine.bestOnColor(primaryContainer, preferDark = DeepOcean),
        secondary = secondary,
        onSecondary = ThemeContrastEngine.bestOnColor(secondary, preferDark = DeepOcean),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = ThemeContrastEngine.bestOnColor(secondaryContainer, preferDark = DeepOcean),
        tertiary = IceMint,
        onTertiary = ThemeContrastEngine.bestOnColor(IceMint, preferDark = DeepOcean),
        background = bg,
        onBackground = DeepOcean,
        surface = Color.White,
        onSurface = DeepOcean,
        surfaceVariant = surfaceVar,
        onSurfaceVariant = Color(0xFF334155),
        outline = lerp(primary, Color.White, 0.62f),
        outlineVariant = Color(0xFFCBD5E1),
        error = Color(0xFFBE123C),
        onError = Color.White
    )
}

private fun buildDarkColorScheme(tokens: DerivedSeedPalette) = run {
    val primary = tokens.darkPrimary
    val secondary = tokens.darkSecondary
    val primaryContainer = lerp(primary, Color(0xFF0B0F19), 0.74f)
    val secondaryContainer = lerp(secondary, Color(0xFF0B0F19), 0.74f)

    darkColorScheme(
        primary = primary,
        onPrimary = ThemeContrastEngine.bestOnColor(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = ThemeContrastEngine.bestOnColor(primaryContainer),
        secondary = secondary,
        onSecondary = ThemeContrastEngine.bestOnColor(secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = ThemeContrastEngine.bestOnColor(secondaryContainer),
        tertiary = IceMint,
        onTertiary = ThemeContrastEngine.bestOnColor(IceMint),
        background = DarkCanvasMid,
        onBackground = DarkTextPrimary,
        surface = DarkSurfaceGlass,
        onSurface = DarkTextPrimary,
        surfaceVariant = DarkSurfaceElevated,
        onSurfaceVariant = Color(0xFFCBD5E1),
        surfaceDim = DarkCanvasTop,
        surfaceBright = Color(0xFF1B2233),
        surfaceContainerLowest = DarkCanvasTop,
        surfaceContainerLow = Color(0xFF0E131E),
        surfaceContainer = DarkSurfaceGlass,
        surfaceContainerHigh = DarkSurfaceElevated,
        surfaceContainerHighest = Color(0xFF1D2434),
        outline = Color(0xFF475569),
        outlineVariant = Color(0xFF232C3F),
        inverseSurface = DarkTextOffWhite,
        inverseOnSurface = Color(0xFF0B0F19),
        error = Color(0xFFFB7185),
        onError = ThemeContrastEngine.bestOnColor(Color(0xFFFB7185))
    )
}

private val CrystalShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AmarHisabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colourTheme: AppColourTheme = AppColourTheme.SKY_CYAN,
    customThemeColorArgb: Long = 0xFF0284C7L,
    isBangla: Boolean = false,
    isRtl: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = resolveThemeTokens(colourTheme, customThemeColorArgb)
    val colorScheme = if (darkTheme) buildDarkColorScheme(tokens) else buildLightColorScheme(colourTheme, tokens)
    val crystalColors = if (darkTheme) buildDarkCrystalColors(tokens) else buildLightCrystalColors(colourTheme, tokens)
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.setBackgroundDrawable(ColorDrawable(colorScheme.background.toArgb()))
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalCrystalColors provides crystalColors,
        LocalContentColor provides colorScheme.onBackground,
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = appTypography(isBangla),
            shapes = CrystalShapes,
            content = content
        )
    }
}
