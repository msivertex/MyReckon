package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.data.model.CardPatternTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders any of the 15 serialized dynamic card background vector patterns over any active
 * base card color. Zero patterns are locked to fixed opaque colors: highlights, shadows,
 * mesh tints, and hairlines adapt automatically to [baseCardColor] and [isLightSurface].
 */
@Composable
fun CardPatternOverlay(
    pattern: CardPatternTheme,
    isLightSurface: Boolean,
    modifier: Modifier = Modifier,
    baseCardColor: Color? = null
) {
    val lineInk = if (isLightSurface) Color(0xFF0F172A) else Color.White
    val accentInk = deriveAdaptiveAccentInk(baseCardColor, isLightSurface, hueShift = 22f)
    val secondaryInk = deriveAdaptiveAccentInk(baseCardColor, isLightSurface, hueShift = -26f)
    val coolMeshInk = deriveAdaptiveCoolMeshInk(baseCardColor, isLightSurface)
    val shadowInk = if (isLightSurface) Color(0xFF0F172A) else Color.Black

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (pattern) {
            CardPatternTheme.FACETED_LOW_POLY_MESH ->
                drawFacetedLowPolyMesh(w, h, lineInk, accentInk, shadowInk, isLightSurface)
            CardPatternTheme.DIAGONAL_LIGHT_RAYS ->
                drawDiagonalLightRays(w, h, lineInk, accentInk, isLightSurface)
            CardPatternTheme.CLASSIC_GUILLOCHE ->
                drawClassicGuilloche(w, h, lineInk, accentInk, isLightSurface)
            CardPatternTheme.MODERN_ABSTRACT_WAVES ->
                drawAbstractWaves(w, h, lineInk, accentInk, isLightSurface)
            CardPatternTheme.GEOMETRIC_POLY ->
                drawGeometricPoly(w, h, lineInk, accentInk, isLightSurface)
            CardPatternTheme.MINIMAL_MATTE_GRADIENT ->
                drawMinimalMatte(w, h, lineInk, shadowInk, isLightSurface)
            CardPatternTheme.DYNAMIC_TECH_GRID ->
                drawTechGrid(w, h, lineInk, accentInk, isLightSurface)
            CardPatternTheme.CONCENTRIC_WAVE_ARCS ->
                drawConcentricWaveArcs(w, h, lineInk, accentInk, isLightSurface)
            CardPatternTheme.TURQUOISE_WAVE_MESH ->
                drawTurquoiseWaveMesh(w, h, lineInk, coolMeshInk, accentInk, isLightSurface)
            CardPatternTheme.FROSTED_GLASS_LAYERS ->
                drawFrostedGlassLayers(w, h, lineInk, accentInk, shadowInk, isLightSurface)
            CardPatternTheme.TOPOGRAPHIC_CONTOUR_WAVES ->
                drawTopographicContourWaves(w, h, lineInk, accentInk, isLightSurface)
            CardPatternTheme.PRISM_LIGHT_BEAMS ->
                drawPrismLightBeams(w, h, lineInk, accentInk, secondaryInk, isLightSurface)
            CardPatternTheme.AURORA_MESH_GRADIENT ->
                drawAuroraMeshGradient(w, h, lineInk, accentInk, secondaryInk, coolMeshInk, isLightSurface)
            CardPatternTheme.DOT_MATRIX_GRID ->
                drawDotMatrixGrid(w, h, lineInk, accentInk, isLightSurface)
            CardPatternTheme.BRUSHED_METALLIC_SHEEN ->
                drawBrushedMetallicSheen(w, h, lineInk, shadowInk, isLightSurface)
        }
    }
}

/**
 * Derives an analogous tonal highlight/accent color directly from the active card color so
 * patterns blend naturally with any user-selected color instead of hardcoding fixed hues.
 */
private fun deriveAdaptiveAccentInk(
    baseCardColor: Color?,
    isLightSurface: Boolean,
    hueShift: Float
): Color {
    if (baseCardColor == null) {
        return if (isLightSurface) Color(0xFF1E3A8A) else Color(0xFFE2E8F0)
    }
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(baseCardColor.toArgb(), hsv)
    val shiftedHue = (hsv[0] + hueShift + 360f) % 360f
    return if (isLightSurface) {
        val sat = (hsv[1].coerceAtLeast(0.28f) * 0.95f).coerceIn(0.22f, 0.80f)
        val value = (hsv[2] * 0.42f).coerceIn(0.16f, 0.46f)
        Color(android.graphics.Color.HSVToColor(floatArrayOf(shiftedHue, sat, value)))
    } else {
        val sat = (hsv[1] * 0.45f).coerceIn(0.08f, 0.50f)
        val value = 0.98f
        Color(android.graphics.Color.HSVToColor(floatArrayOf(shiftedHue, sat, value)))
    }
}

/**
 * Derives a subtle cool-shifted mesh sheen harmonized with the active base card color.
 * Keeps the card's chosen color dominant while imparting a refined wave-mesh shimmer.
 */
private fun deriveAdaptiveCoolMeshInk(
    baseCardColor: Color?,
    isLightSurface: Boolean
): Color {
    if (baseCardColor == null) {
        return if (isLightSurface) Color(0xFF0F766E) else Color(0xFFCCFBF1)
    }
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(baseCardColor.toArgb(), hsv)
    // Gently pull hue ~18% toward cool aqua (185°) while staying faithful to active card hue
    val targetHue = 185f
    val diff = ((targetHue - hsv[0] + 540f) % 360f) - 180f
    val blendedHue = (hsv[0] + diff * 0.28f + 360f) % 360f
    return if (isLightSurface) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(blendedHue, 0.48f, 0.42f)))
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(blendedHue, 0.34f, 0.99f)))
    }
}

private fun DrawScope.drawFacetedLowPolyMesh(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    shadowInk: Color,
    isLightSurface: Boolean
) {
    // Rich full-card triangulated low-poly mesh with alternating light/shadow planes
    val pts = arrayOf(
        Offset(0f, 0f),              // 0
        Offset(w * 0.24f, 0f),       // 1
        Offset(w * 0.56f, 0f),       // 2
        Offset(w * 0.82f, 0f),       // 3
        Offset(w, 0f),               // 4
        Offset(0f, h * 0.46f),       // 5
        Offset(w * 0.19f, h * 0.34f),// 6
        Offset(w * 0.44f, h * 0.52f),// 7
        Offset(w * 0.69f, h * 0.31f),// 8
        Offset(w * 0.88f, h * 0.58f),// 9
        Offset(w, h * 0.38f),        // 10
        Offset(0f, h),               // 11
        Offset(w * 0.31f, h),        // 12
        Offset(w * 0.61f, h),        // 13
        Offset(w * 0.85f, h),        // 14
        Offset(w, h)                 // 15
    )

    // Triple(indices, signedShade: positive = highlight, negative = shadow, useAccent)
    val triangles = listOf(
        Triple(intArrayOf(0, 1, 6), 0.09f, false),
        Triple(intArrayOf(0, 6, 5), -0.05f, false),
        Triple(intArrayOf(1, 2, 6), 0.04f, true),
        Triple(intArrayOf(2, 7, 6), -0.07f, false),
        Triple(intArrayOf(2, 8, 7), 0.11f, true),
        Triple(intArrayOf(2, 3, 8), -0.04f, false),
        Triple(intArrayOf(3, 4, 8), 0.08f, false),
        Triple(intArrayOf(4, 10, 8), 0.13f, true),
        Triple(intArrayOf(8, 10, 9), -0.08f, false),
        Triple(intArrayOf(5, 6, 11), 0.05f, false),
        Triple(intArrayOf(6, 7, 12), 0.08f, true),
        Triple(intArrayOf(6, 12, 11), -0.06f, false),
        Triple(intArrayOf(7, 8, 13), -0.05f, false),
        Triple(intArrayOf(7, 13, 12), 0.06f, false),
        Triple(intArrayOf(8, 9, 13), 0.12f, true),
        Triple(intArrayOf(9, 14, 13), -0.07f, false),
        Triple(intArrayOf(9, 10, 15), 0.07f, false),
        Triple(intArrayOf(9, 15, 14), 0.10f, true)
    )

    val strength = if (isLightSurface) 0.78f else 1.0f
    val ridgeAlpha = if (isLightSurface) 0.11f else 0.15f
    val strokeW = (min(w, h) * 0.0055f).coerceIn(0.6f, 1.15.dp.toPx())

    triangles.forEach { (idx, shade, useAccent) ->
        val path = Path().apply {
            moveTo(pts[idx[0]].x, pts[idx[0]].y)
            lineTo(pts[idx[1]].x, pts[idx[1]].y)
            lineTo(pts[idx[2]].x, pts[idx[2]].y)
            close()
        }
        val fillColor = when {
            shade >= 0f && useAccent -> accentInk.copy(alpha = shade * strength)
            shade >= 0f -> lineInk.copy(alpha = shade * strength)
            else -> shadowInk.copy(alpha = -shade * strength)
        }
        drawPath(path = path, color = fillColor)
        drawPath(
            path = path,
            color = lineInk.copy(alpha = ridgeAlpha),
            style = Stroke(width = strokeW)
        )
    }
}

private fun DrawScope.drawDiagonalLightRays(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    val alphaScale = if (isLightSurface) 0.75f else 1.0f
    // Parallel diagonal luminance beams sweeping top-left to bottom-right
    val rays = listOf(
        Triple(-0.08f, 0.18f, 0.13f),
        Triple(0.14f, 0.30f, 0.075f),
        Triple(0.36f, 0.58f, 0.15f),
        Triple(0.64f, 0.78f, 0.09f),
        Triple(0.84f, 1.04f, 0.12f)
    )
    val slant = w * 0.34f
    rays.forEachIndexed { idx, (startFrac, endFrac, baseAlpha) ->
        val x1 = w * startFrac
        val x2 = w * endFrac
        val rayPath = Path().apply {
            moveTo(x1 + slant, 0f)
            lineTo(x2 + slant, 0f)
            lineTo(x2 - slant * 0.55f, h)
            lineTo(x1 - slant * 0.55f, h)
            close()
        }
        val rayColor = if (idx % 2 == 0) lineInk else accentInk
        drawPath(
            path = rayPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    rayColor.copy(alpha = baseAlpha * alphaScale),
                    rayColor.copy(alpha = baseAlpha * 0.35f * alphaScale),
                    Color.Transparent
                ),
                start = Offset(x1 + slant, 0f),
                end = Offset(x1 - slant * 0.4f, h)
            )
        )
        // Crisp specular edge line along leading edge of ray
        drawLine(
            color = lineInk.copy(alpha = (0.14f * alphaScale)),
            start = Offset(x1 + slant, 0f),
            end = Offset(x1 - slant * 0.55f, h),
            strokeWidth = (min(w, h) * 0.006f).coerceIn(0.6f, 1.1.dp.toPx())
        )
    }
}

private fun DrawScope.drawClassicGuilloche(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    val baseAlpha = if (isLightSurface) 0.085f else 0.12f
    val waveCount = 11
    val stepX = (w / 48f).coerceAtLeast(3f)
    val strokeW = (min(w, h) * 0.0065f).coerceIn(0.6f, 1.05.dp.toPx())
    for (i in 0 until waveCount) {
        val path = Path()
        val t = i.toFloat() / (waveCount - 1).coerceAtLeast(1)
        val baseY = h * (0.14f + t * 0.74f)
        val amp = h * (0.07f + (i % 3) * 0.025f)
        val phase = i * 0.55f
        var x = 0f
        var first = true
        while (x <= w + stepX) {
            val normX = x / w
            val y = baseY +
                sin(normX * 2.4 * PI + phase).toFloat() * amp +
                sin(normX * 5.2 * PI - phase * 0.7).toFloat() * (amp * 0.28f)
            if (first) {
                path.moveTo(x, y)
                first = false
            } else {
                path.lineTo(x, y)
            }
            x += stepX
        }
        drawPath(
            path = path,
            color = lineInk.copy(alpha = baseAlpha * (0.65f + (i % 4) * 0.12f)),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
    }
    drawCircle(
        color = accentInk.copy(alpha = if (isLightSurface) 0.07f else 0.095f),
        radius = h * 0.56f,
        center = Offset(w * 0.88f, h * 0.22f),
        style = Stroke(width = strokeW * 1.1f)
    )
    drawCircle(
        color = accentInk.copy(alpha = if (isLightSurface) 0.055f else 0.075f),
        radius = h * 0.42f,
        center = Offset(w * 0.88f, h * 0.22f),
        style = Stroke(width = strokeW * 0.9f)
    )
}

private fun DrawScope.drawAbstractWaves(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    val fillAlpha1 = if (isLightSurface) 0.07f else 0.12f
    val fillAlpha2 = if (isLightSurface) 0.05f else 0.085f
    val wave1 = Path().apply {
        moveTo(0f, h * 0.68f)
        cubicTo(w * 0.28f, h * 0.34f, w * 0.62f, h * 0.92f, w, h * 0.36f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(path = wave1, color = lineInk.copy(alpha = fillAlpha1))

    val wave2 = Path().apply {
        moveTo(0f, h * 0.32f)
        cubicTo(w * 0.36f, h * 0.02f, w * 0.68f, h * 0.58f, w, h * 0.14f)
        lineTo(w, 0f)
        lineTo(0f, 0f)
        close()
    }
    drawPath(path = wave2, color = accentInk.copy(alpha = fillAlpha2))

    val crest = Path().apply {
        moveTo(0f, h * 0.64f)
        cubicTo(w * 0.30f, h * 0.30f, w * 0.64f, h * 0.86f, w, h * 0.32f)
    }
    drawPath(
        path = crest,
        color = lineInk.copy(alpha = if (isLightSurface) 0.14f else 0.20f),
        style = Stroke(
            width = (min(w, h) * 0.009f).coerceIn(0.8f, 1.4.dp.toPx()),
            cap = StrokeCap.Round
        )
    )
}

private fun DrawScope.drawGeometricPoly(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    val p0 = Offset(0f, 0f)
    val p1 = Offset(w * 0.42f, 0f)
    val p2 = Offset(w * 0.78f, 0f)
    val p3 = Offset(w, 0f)
    val p4 = Offset(w * 0.26f, h * 0.48f)
    val p5 = Offset(w * 0.64f, h * 0.42f)
    val p6 = Offset(w, h * 0.54f)
    val p7 = Offset(0f, h)
    val p8 = Offset(w * 0.48f, h)
    val p9 = Offset(w * 0.84f, h)
    val p10 = Offset(w, h)

    val facets = listOf(
        Triple(listOf(p1, p2, p5), 0.085f, true),
        Triple(listOf(p2, p3, p6, p5), 0.05f, false),
        Triple(listOf(p0, p1, p4), 0.06f, true),
        Triple(listOf(p4, p5, p8), 0.075f, false),
        Triple(listOf(p5, p6, p9), 0.10f, true),
        Triple(listOf(p6, p10, p9), 0.055f, false),
        Triple(listOf(p4, p8, p7), 0.045f, true)
    )
    val strokeAlpha = if (isLightSurface) 0.10f else 0.14f
    val fillMultiplier = if (isLightSurface) 0.85f else 1.0f
    val strokeW = (min(w, h) * 0.006f).coerceIn(0.6f, 0.9.dp.toPx())

    facets.forEach { (pts, alpha, useAccent) ->
        val poly = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
        drawPath(
            path = poly,
            color = (if (useAccent) accentInk else lineInk).copy(alpha = alpha * fillMultiplier)
        )
        drawPath(
            path = poly,
            color = lineInk.copy(alpha = strokeAlpha),
            style = Stroke(width = strokeW)
        )
    }
}

private fun DrawScope.drawMinimalMatte(
    w: Float,
    h: Float,
    lineInk: Color,
    shadowInk: Color,
    isLightSurface: Boolean
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                lineInk.copy(alpha = if (isLightSurface) 0.04f else 0.09f),
                Color.Transparent,
                shadowInk.copy(alpha = if (isLightSurface) 0.045f else 0.14f)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lineInk.copy(alpha = if (isLightSurface) 0.06f else 0.10f),
                Color.Transparent
            ),
            center = Offset(w * 0.22f, h * 0.16f),
            radius = w * 0.65f
        ),
        radius = w * 0.65f,
        center = Offset(w * 0.22f, h * 0.16f)
    )
}

private fun DrawScope.drawTechGrid(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    val gridAlpha = if (isLightSurface) 0.07f else 0.095f
    val dotAlpha = if (isLightSurface) 0.14f else 0.18f
    val step = (min(w, h) * 0.125f).coerceIn(10f, 20.dp.toPx())
    val lineStroke = (min(w, h) * 0.0045f).coerceIn(0.5f, 0.7.dp.toPx())

    var x = step * 0.5f
    while (x < w) {
        drawLine(
            color = lineInk.copy(alpha = gridAlpha),
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = lineStroke
        )
        x += step
    }
    var y = step * 0.5f
    while (y < h) {
        drawLine(
            color = lineInk.copy(alpha = gridAlpha),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = lineStroke
        )
        y += step
    }
    var gx = step * 0.5f
    while (gx < w) {
        if (gx >= w * 0.42f) {
            var gy = step * 0.5f
            while (gy < h) {
                drawCircle(
                    color = accentInk.copy(alpha = dotAlpha),
                    radius = (step * 0.075f).coerceIn(0.9f, 1.4.dp.toPx()),
                    center = Offset(gx, gy)
                )
                gy += step
            }
        }
        gx += step
    }
    val trace = Path().apply {
        moveTo(w * 0.54f, h * 0.22f)
        lineTo(w * 0.72f, h * 0.22f)
        lineTo(w * 0.78f, h * 0.34f)
        lineTo(w * 0.94f, h * 0.34f)
    }
    drawPath(
        path = trace,
        color = lineInk.copy(alpha = if (isLightSurface) 0.15f else 0.22f),
        style = Stroke(width = (lineStroke * 1.8f), cap = StrokeCap.Round)
    )
    drawCircle(
        color = lineInk.copy(alpha = if (isLightSurface) 0.20f else 0.28f),
        radius = (step * 0.15f).coerceIn(1.6f, 2.7.dp.toPx()),
        center = Offset(w * 0.54f, h * 0.22f)
    )
}

private fun DrawScope.drawConcentricWaveArcs(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    val alphaScale = if (isLightSurface) 0.80f else 1.0f
    val centerRight = Offset(w * 0.96f, h * 0.86f)
    val maxR = hypot(w, h) * 0.88f
    val ringCount = 9
    val baseStroke = (min(w, h) * 0.009f).coerceIn(0.75f, 1.45.dp.toPx())

    for (i in 1..ringCount) {
        val frac = i.toFloat() / ringCount
        val radius = maxR * (0.14f + frac * 0.86f)
        val alpha = (0.19f - frac * 0.11f).coerceAtLeast(0.055f) * alphaScale
        drawCircle(
            color = (if (i % 2 == 0) accentInk else lineInk).copy(alpha = alpha),
            radius = radius,
            center = centerRight,
            style = Stroke(width = if (i % 3 == 0) baseStroke * 1.6f else baseStroke)
        )
    }
    // Counter-balanced subtle top-left ripple rings
    val centerLeft = Offset(w * 0.06f, h * 0.12f)
    for (i in 1..4) {
        val radius = min(w, h) * (0.20f + i * 0.16f)
        drawCircle(
            color = lineInk.copy(alpha = (0.11f - i * 0.018f) * alphaScale),
            radius = radius,
            center = centerLeft,
            style = Stroke(width = baseStroke * 0.85f)
        )
    }
}

private fun DrawScope.drawTurquoiseWaveMesh(
    w: Float,
    h: Float,
    lineInk: Color,
    coolMeshInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    // Dynamic woven parametric ribbon mesh adapted to the active base card color
    val alphaScale = if (isLightSurface) 0.78f else 1.0f
    // Soft translucent cool-shifted glow blending gently over the user's chosen card color
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                coolMeshInk.copy(alpha = 0.22f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.76f, h * 0.28f),
            radius = w * 0.68f
        ),
        radius = w * 0.68f,
        center = Offset(w * 0.76f, h * 0.28f)
    )

    val strands = 12
    val stepX = (w / 44f).coerceAtLeast(3f)
    val strokeW = (min(w, h) * 0.007f).coerceIn(0.6f, 1.15.dp.toPx())

    for (i in 0 until strands) {
        val t = i.toFloat() / (strands - 1).coerceAtLeast(1)
        val path = Path()
        var x = 0f
        var first = true
        while (x <= w + stepX) {
            val nx = x / w
            // Converging & twisting ribbon wave mesh
            val centerCurve = h * (0.52f + 0.20f * sin(nx * 1.9 * PI - 0.4).toFloat())
            val spread = h * (0.28f * (0.35f + 0.65f * sin(nx * PI + t * 0.8).toFloat()))
            val offset = (t - 0.5f) * 2f * spread
            val y = centerCurve + offset + sin(nx * 3.6 * PI + t * 2.4).toFloat() * (h * 0.045f)
            if (first) {
                path.moveTo(x, y)
                first = false
            } else {
                path.lineTo(x, y)
            }
            x += stepX
        }
        val strandColor = when {
            i % 3 == 0 -> coolMeshInk
            i % 3 == 1 -> lineInk
            else -> accentInk
        }
        val strandAlpha = (0.10f + (1f - kotlin.math.abs(t - 0.5f) * 1.6f).coerceAtLeast(0.15f) * 0.14f) * alphaScale
        drawPath(
            path = path,
            color = strandColor.copy(alpha = strandAlpha),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawFrostedGlassLayers(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    shadowInk: Color,
    isLightSurface: Boolean
) {
    val alphaScale = if (isLightSurface) 0.78f else 1.0f
    val corner = CornerRadius(min(w, h) * 0.11f, min(w, h) * 0.11f)
    val borderW = (min(w, h) * 0.0075f).coerceIn(0.7f, 1.25.dp.toPx())

    // Back frosted pane tilted gently
    rotate(degrees = -14f, pivot = Offset(w * 0.72f, h * 0.44f)) {
        val topLeft = Offset(w * 0.34f, h * 0.08f)
        val paneSize = Size(w * 0.74f, h * 0.66f)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    lineInk.copy(alpha = 0.15f * alphaScale),
                    accentInk.copy(alpha = 0.05f * alphaScale)
                ),
                start = topLeft,
                end = Offset(topLeft.x + paneSize.width, topLeft.y + paneSize.height)
            ),
            topLeft = topLeft,
            size = paneSize,
            cornerRadius = corner
        )
        drawRoundRect(
            color = lineInk.copy(alpha = 0.22f * alphaScale),
            topLeft = topLeft,
            size = paneSize,
            cornerRadius = corner,
            style = Stroke(width = borderW)
        )
    }

    // Second overlapping frosted pane lower-left
    rotate(degrees = 10f, pivot = Offset(w * 0.24f, h * 0.76f)) {
        val topLeft = Offset(-w * 0.08f, h * 0.44f)
        val paneSize = Size(w * 0.56f, h * 0.54f)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    lineInk.copy(alpha = 0.12f * alphaScale),
                    shadowInk.copy(alpha = 0.04f * alphaScale)
                ),
                start = topLeft,
                end = Offset(topLeft.x + paneSize.width, topLeft.y + paneSize.height)
            ),
            topLeft = topLeft,
            size = paneSize,
            cornerRadius = corner
        )
        drawRoundRect(
            color = lineInk.copy(alpha = 0.18f * alphaScale),
            topLeft = topLeft,
            size = paneSize,
            cornerRadius = corner,
            style = Stroke(width = borderW)
        )
    }

    // Crisp foreground frosted accent card top-right
    rotate(degrees = -5f, pivot = Offset(w * 0.80f, h * 0.28f)) {
        val topLeft = Offset(w * 0.58f, -h * 0.06f)
        val paneSize = Size(w * 0.46f, h * 0.46f)
        drawRoundRect(
            color = lineInk.copy(alpha = 0.09f * alphaScale),
            topLeft = topLeft,
            size = paneSize,
            cornerRadius = corner
        )
        drawRoundRect(
            color = lineInk.copy(alpha = 0.20f * alphaScale),
            topLeft = topLeft,
            size = paneSize,
            cornerRadius = corner,
            style = Stroke(width = borderW * 0.9f)
        )
    }
}

private fun DrawScope.drawTopographicContourWaves(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    val alphaScale = if (isLightSurface) 0.82f else 1.0f
    val strokeW = (min(w, h) * 0.0068f).coerceIn(0.6f, 1.1.dp.toPx())

    // Draw organic closed elevation contours around two peaks
    fun drawPeakContours(cx: Float, cy: Float, maxRx: Float, maxRy: Float, levels: Int, seed: Float) {
        val segments = 48
        for (lvl in 1..levels) {
            val scale = lvl.toFloat() / levels
            val rx = maxRx * (0.16f + scale * 0.84f)
            val ry = maxRy * (0.16f + scale * 0.84f)
            val path = Path()
            for (s in 0..segments) {
                val angle = (s.toFloat() / segments) * 2.0 * PI
                val wobble = 1f +
                    0.13f * sin(angle * 3.0 + seed).toFloat() +
                    0.07f * cos(angle * 5.0 - seed * 1.4).toFloat()
                val px = cx + cos(angle).toFloat() * rx * wobble
                val py = cy + sin(angle).toFloat() * ry * wobble
                if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(
                path = path,
                color = (if (lvl % 2 == 0) accentInk else lineInk).copy(
                    alpha = (0.17f - scale * 0.06f) * alphaScale
                ),
                style = Stroke(width = if (lvl % 3 == 0) strokeW * 1.4f else strokeW)
            )
        }
    }

    drawPeakContours(cx = w * 0.82f, cy = h * 0.26f, maxRx = w * 0.54f, maxRy = h * 0.62f, levels = 7, seed = 0.6f)
    drawPeakContours(cx = w * 0.16f, cy = h * 0.88f, maxRx = w * 0.44f, maxRy = h * 0.50f, levels = 5, seed = 2.1f)
}

private fun DrawScope.drawPrismLightBeams(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    secondaryInk: Color,
    isLightSurface: Boolean
) {
    val alphaScale = if (isLightSurface) 0.78f else 1.0f
    val apex = Offset(w * 0.30f, h * 0.46f)

    // Triangular refracted prism wedges fanning outward from apex
    val beams = listOf(
        Triple(Offset(w * 0.72f, 0f), Offset(w, 0f), Pair(lineInk, 0.16f)),
        Triple(Offset(w, 0f), Offset(w, h * 0.44f), Pair(accentInk, 0.14f)),
        Triple(Offset(w, h * 0.44f), Offset(w, h * 0.88f), Pair(secondaryInk, 0.12f)),
        Triple(Offset(w * 0.88f, h), Offset(w * 0.54f, h), Pair(lineInk, 0.10f)),
        Triple(Offset(0f, 0f), Offset(w * 0.24f, 0f), Pair(accentInk, 0.09f))
    )

    val rayStroke = (min(w, h) * 0.006f).coerceIn(0.6f, 1.05.dp.toPx())
    beams.forEach { (p1, p2, style) ->
        val (tint, alpha) = style
        val wedge = Path().apply {
            moveTo(apex.x, apex.y)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            close()
        }
        drawPath(
            path = wedge,
            brush = Brush.linearGradient(
                colors = listOf(
                    tint.copy(alpha = alpha * alphaScale),
                    tint.copy(alpha = alpha * 0.18f * alphaScale)
                ),
                start = apex,
                end = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
            )
        )
        drawLine(
            color = lineInk.copy(alpha = 0.16f * alphaScale),
            start = apex,
            end = p1,
            strokeWidth = rayStroke
        )
    }

    // Luminous prism focal flare
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lineInk.copy(alpha = 0.24f * alphaScale),
                Color.Transparent
            ),
            center = apex,
            radius = min(w, h) * 0.28f
        ),
        radius = min(w, h) * 0.28f,
        center = apex
    )
}

private fun DrawScope.drawAuroraMeshGradient(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    secondaryInk: Color,
    coolMeshInk: Color,
    isLightSurface: Boolean
) {
    val alphaScale = if (isLightSurface) 0.72f else 1.0f

    // Overlapping soft aurora lobes harmonized with active card color
    val lobes = listOf(
        Triple(Offset(w * 0.18f, h * 0.20f), w * 0.58f, accentInk.copy(alpha = 0.24f * alphaScale)),
        Triple(Offset(w * 0.82f, h * 0.26f), w * 0.62f, coolMeshInk.copy(alpha = 0.25f * alphaScale)),
        Triple(Offset(w * 0.56f, h * 0.86f), w * 0.60f, secondaryInk.copy(alpha = 0.22f * alphaScale))
    )
    lobes.forEach { (center, radius, color) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color, Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }

    // Sweeping translucent aurora curtain veil
    val veil = Path().apply {
        moveTo(0f, h * 0.42f)
        cubicTo(w * 0.28f, h * 0.08f, w * 0.62f, h * 0.66f, w, h * 0.18f)
        lineTo(w, h * 0.48f)
        cubicTo(w * 0.64f, h * 0.88f, w * 0.30f, h * 0.34f, 0f, h * 0.66f)
        close()
    }
    drawPath(
        path = veil,
        brush = Brush.linearGradient(
            colors = listOf(
                lineInk.copy(alpha = 0.04f * alphaScale),
                lineInk.copy(alpha = 0.16f * alphaScale),
                accentInk.copy(alpha = 0.10f * alphaScale)
            ),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.25f)
        )
    )
}

private fun DrawScope.drawDotMatrixGrid(
    w: Float,
    h: Float,
    lineInk: Color,
    accentInk: Color,
    isLightSurface: Boolean
) {
    val alphaScale = if (isLightSurface) 0.82f else 1.0f
    val spacing = (min(w, h) * 0.10f).coerceIn(7f, 14.dp.toPx())
    val maxDotRadius = (spacing * 0.22f).coerceIn(1.2f, 2.7.dp.toPx())

    var col = 0
    var x = spacing * 0.5f
    while (x < w) {
        var row = 0
        var y = spacing * 0.5f
        while (y < h) {
            // Smooth diagonal halftone taper: larger & brighter toward upper-right
            val nx = x / w
            val ny = 1f - (y / h)
            val weight = (nx * 0.68f + ny * 0.32f).coerceIn(0.15f, 1f)
            val radius = maxDotRadius * (0.28f + weight * 0.72f)
            val alpha = (0.06f + weight * 0.20f) * alphaScale
            val dotColor = if ((col + row) % 3 == 0) accentInk else lineInk
            drawCircle(
                color = dotColor.copy(alpha = alpha),
                radius = radius,
                center = Offset(x, y)
            )
            y += spacing
            row++
        }
        x += spacing
        col++
    }
}

private fun DrawScope.drawBrushedMetallicSheen(
    w: Float,
    h: Float,
    lineInk: Color,
    shadowInk: Color,
    isLightSurface: Boolean
) {
    val alphaScale = if (isLightSurface) 0.75f else 1.0f

    // Anodized diagonal metallic sheen band
    drawRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to shadowInk.copy(alpha = 0.08f * alphaScale),
                0.28f to Color.Transparent,
                0.48f to lineInk.copy(alpha = 0.20f * alphaScale),
                0.56f to lineInk.copy(alpha = 0.06f * alphaScale),
                0.76f to Color.Transparent,
                1.00f to shadowInk.copy(alpha = 0.12f * alphaScale)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )

    // Fine horizontal brushed titanium grain striations
    val lineCount = 34
    val stepY = h / lineCount.toFloat()
    val grainStroke = (min(w, h) * 0.004f).coerceIn(0.45f, 0.75.dp.toPx())
    for (i in 0 until lineCount) {
        val y = i * stepY + stepY * 0.5f
        val isBright = i % 2 == 0
        val waveMod = 0.55f + 0.45f * sin(i * 0.9f)
        drawLine(
            color = (if (isBright) lineInk else shadowInk).copy(
                alpha = (if (isBright) 0.085f else 0.06f) * waveMod * alphaScale
            ),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = grainStroke
        )
    }
}
