package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Derived light & dark palette tokens calculated from any user-chosen seed color
 * with WCAG 2.1 luminance-based contrast guarantees.
 */
data class DerivedSeedPalette(
    val seed: Color,
    val lightPrimary: Color,
    val lightSecondary: Color,
    val lightCanvasTint: Color,
    val darkPrimary: Color,
    val darkSecondary: Color,
    val previewGradient: List<Color>
)

/**
 * Pure WCAG 2.1 relative-luminance & contrast-ratio utility used globally across themes,
 * cards, badges, buttons, navigation bars, and custom user colors.
 */
object ThemeContrastEngine {

    private val DarkInk = Color(0xFF0B1220)
    private val LightInk = Color(0xFFFFFFFF)

    /**
     * Exact WCAG 2.1 relative luminance in range [0.0, 1.0].
     */
    fun relativeLuminance(color: Color): Double {
        fun channel(c: Float): Double {
            val v = c.toDouble().coerceIn(0.0, 1.0)
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    /**
     * Exact WCAG 2.1 contrast ratio in range [1.0, 21.0].
     */
    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Composites a potentially semi-transparent [foreground] over an opaque [backdrop].
     */
    fun compositeOver(foreground: Color, backdrop: Color): Color {
        val alpha = foreground.alpha.coerceIn(0f, 1f)
        if (alpha >= 0.999f) return foreground.copy(alpha = 1f)
        val inv = 1f - alpha
        return Color(
            red = (foreground.red * alpha + backdrop.red * inv).coerceIn(0f, 1f),
            green = (foreground.green * alpha + backdrop.green * inv).coerceIn(0f, 1f),
            blue = (foreground.blue * alpha + backdrop.blue * inv).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    /**
     * Picks the highest-contrast foreground ink ([preferDark] or [preferLight]) for any [background].
     */
    fun bestOnColor(
        background: Color,
        backdrop: Color = Color.White,
        preferDark: Color = DarkInk,
        preferLight: Color = LightInk
    ): Color {
        val opaqueBg = compositeOver(background, backdrop)
        val darkRatio = contrastRatio(preferDark, opaqueBg)
        val lightRatio = contrastRatio(preferLight, opaqueBg)
        return if (darkRatio >= lightRatio) preferDark else preferLight
    }

    /**
     * Adjusts an accent color's lightness toward white (in dark mode) or dark ink (in light mode)
     * until it satisfies [minContrast] against [surface], preserving hue and character.
     */
    fun ensureReadableAccent(
        accent: Color,
        surface: Color,
        isDark: Boolean,
        minContrast: Double = 4.5
    ): Color {
        val opaqueAccent = accent.copy(alpha = 1f)
        val opaqueSurface = surface.copy(alpha = 1f)
        if (contrastRatio(opaqueAccent, opaqueSurface) >= minContrast) {
            return opaqueAccent
        }

        val target = if (isDark) LightInk else DarkInk
        var low = 0f
        var high = 1f
        var best = target

        repeat(16) {
            val mid = (low + high) * 0.5f
            val candidate = lerp(opaqueAccent, target, mid)
            if (contrastRatio(candidate, opaqueSurface) >= minContrast) {
                best = candidate
                high = mid
            } else {
                low = mid
            }
        }
        return best
    }

    /**
     * Convenience overload that infers whether [surface] is dark from its relative luminance.
     */
    fun ensureReadableAccent(
        accent: Color,
        surface: Color,
        minRatio: Double = 4.5
    ): Color = ensureReadableAccent(
        accent = accent,
        surface = surface,
        isDark = relativeLuminance(surface) < 0.25,
        minContrast = minRatio
    )

    /**
     * Builds a complete, harmonious, auto-contrasted Light & Dark palette from any arbitrary seed color.
     */
    fun derivePaletteFromSeed(seedColor: Color): DerivedSeedPalette {
        val opaqueSeed = seedColor.copy(alpha = 1f)
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(opaqueSeed.toArgb(), hsv)
        val hue = hsv[0]
        val sat = hsv[1].coerceIn(0.18f, 0.92f)

        val secondaryHue = (hue + 26f) % 360f
        val rawLightPrimary = opaqueSeed
        val rawLightSecondary = Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(secondaryHue, (sat * 0.85f).coerceIn(0.20f, 0.90f), 0.72f)
            )
        )
        val lightPrimary = ensureReadableAccent(
            accent = rawLightPrimary,
            surface = Color.White,
            isDark = false,
            minContrast = 4.6
        )
        val lightSecondary = ensureReadableAccent(
            accent = rawLightSecondary,
            surface = Color.White,
            isDark = false,
            minContrast = 3.8
        )
        val lightCanvasTint = lerp(opaqueSeed, Color.White, 0.89f)

        val rawDarkPrimary = Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(hue, (sat * 0.86f).coerceIn(0.22f, 0.88f), 0.86f)
            )
        )
        val rawDarkSecondary = Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(secondaryHue, (sat * 0.78f).coerceIn(0.20f, 0.85f), 0.92f)
            )
        )
        val darkPrimary = ensureReadableAccent(
            accent = rawDarkPrimary,
            surface = DarkSurfaceGlass,
            isDark = true,
            minContrast = 5.0
        )
        val darkSecondary = ensureReadableAccent(
            accent = rawDarkSecondary,
            surface = DarkSurfaceGlass,
            isDark = true,
            minContrast = 4.8
        )

        val deepStop = lerp(opaqueSeed, DarkInk, 0.28f)
        val brightStop = lerp(opaqueSeed, LightInk, 0.24f)

        return DerivedSeedPalette(
            seed = opaqueSeed,
            lightPrimary = lightPrimary,
            lightSecondary = lightSecondary,
            lightCanvasTint = lightCanvasTint,
            darkPrimary = darkPrimary,
            darkSecondary = darkSecondary,
            previewGradient = listOf(deepStop, opaqueSeed, brightStop)
        )
    }
}
