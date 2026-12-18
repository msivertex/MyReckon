package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.AppStrings
import com.example.ui.components.AmarHisabLogoBadge
import com.example.ui.theme.BrandLuxurySerifFamily
import com.example.ui.theme.DarkCanvasMid
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val SplashNavyBackground: Color = DarkCanvasMid
private val SplashNavyAmbientGlow: Color = Color(0xFF142544)
private val SplashTaglineColor: Color = Color(0xFFCBD5E1)

internal const val SPLASH_SLIDE_IN_DURATION_MS = 550
internal const val SPLASH_HOLD_DURATION_MS = 400L
internal const val SPLASH_MIN_DURATION_MS = SPLASH_SLIDE_IN_DURATION_MS.toLong() + SPLASH_HOLD_DURATION_MS
internal const val SPLASH_EXIT_TRANSITION_MS = 250

private val SplashEaseOutQuint = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun SplashScreen(
    strings: AppStrings,
    isAppReady: Boolean = true,
    onSplashFinished: () -> Unit
) {
    val logoProgress = remember { Animatable(0f) }
    val titleProgress = remember { Animatable(0f) }
    val taglineProgress = remember { Animatable(0f) }

    val isAppReadyState = rememberUpdatedState(isAppReady)
    val onSplashFinishedState = rememberUpdatedState(onSplashFinished)
    var minDurationElapsed by remember { mutableStateOf(false) }
    var finishedDispatched by remember { mutableStateOf(false) }

    var brandTitleFontSizeSp by remember { mutableFloatStateOf(42f) }

    val dispatchFinish: () -> Unit = {
        if (!finishedDispatched && isAppReadyState.value) {
            finishedDispatched = true
            onSplashFinishedState.value.invoke()
        }
    }

    // Fast, crisp staggered slide-up choreography completing cleanly within ~550ms
    LaunchedEffect(Unit) {
        launch {
            logoProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 450, easing = SplashEaseOutQuint)
            )
        }
        launch {
            delay(60L)
            titleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 450, easing = SplashEaseOutQuint)
            )
        }
        launch {
            delay(120L)
            taglineProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 430, easing = SplashEaseOutQuint)
            )
        }
    }

    // Slide-up (~550ms) + clean hold (~400ms) = 950ms before 250ms cross-fade (~1.20s total)
    LaunchedEffect(Unit) {
        delay(SPLASH_MIN_DURATION_MS)
        minDurationElapsed = true
    }

    LaunchedEffect(minDurationElapsed, isAppReady) {
        if (minDurationElapsed && isAppReady) {
            dispatchFinish()
        }
    }

    val density = LocalDensity.current
    val logoTravelPx = with(density) { 30.dp.toPx() }
    val titleTravelPx = with(density) { 24.dp.toPx() }
    val taglineTravelPx = with(density) { 18.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SplashNavyBackground)
            .drawBehind {
                // Subtle deep-navy ambient radial depth centered behind logo while keeping edges pure #0B0F19
                val radius = size.minDimension * 0.56f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SplashNavyAmbientGlow.copy(alpha = 0.42f * logoProgress.value),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height * 0.46f),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(size.width / 2f, size.height * 0.46f)
                )
            }
            .safeDrawingPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dispatchFinish
            )
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    val p = logoProgress.value
                    alpha = p
                    translationY = logoTravelPx * (1f - p)
                    val s = 0.94f + (0.06f * p)
                    scaleX = s
                    scaleY = s
                }
            ) {
                AmarHisabLogoBadge(
                    size = 114.dp,
                    modifier = Modifier.testTag("splash_logo")
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = titleProgress.value
                        alpha = p
                        translationY = titleTravelPx * (1f - p)
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "My Reckon",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = BrandLuxurySerifFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = brandTitleFontSizeSp.sp,
                        lineHeight = (brandTitleFontSizeSp * 1.15f).sp,
                        letterSpacing = 1.6.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    onTextLayout = { layoutResult ->
                        if ((layoutResult.didOverflowWidth || layoutResult.lineCount > 1) && brandTitleFontSizeSp > 24f) {
                            brandTitleFontSizeSp = (brandTitleFontSizeSp - 2f).coerceAtLeast(24f)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("splash_title_english")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Multi-Currency Finance",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    letterSpacing = 1.8.sp
                ),
                color = SplashTaglineColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = taglineProgress.value
                        alpha = p
                        translationY = taglineTravelPx * (1f - p)
                    }
                    .testTag("splash_tagline")
            )
        }
    }
}
