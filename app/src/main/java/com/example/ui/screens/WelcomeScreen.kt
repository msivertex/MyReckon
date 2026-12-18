package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.GoogleAccountProfile
import com.example.core.GoogleAuthManager
import com.example.core.GoogleSignInOutcome
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.components.AmarHisabLogoBadge
import com.example.ui.components.GoogleGLogo
import com.example.ui.theme.BrandLuxurySerifFamily
import com.example.ui.theme.DarkCanvasMid
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SkyCyanBright
import com.example.ui.theme.SkyCyanPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val OpeningDarkSurface: Color = DarkCanvasMid
private val OpeningDarkAmbientGlow: Color = Color(0xFF132645)
private val OpeningDarkCardBg: Color = Color(0xFF11192B)
private val OpeningDarkCardBorder: Color = Color(0x33FFFFFF)
private val OpeningSubtitleColor: Color = Color(0xFFCBD5E1)
private val OpeningAttributionColor: Color = Color(0xFF94A3B8)
private val OpeningNoticeBg: Color = Color(0xFF2B2314)
private val OpeningNoticeBorder: Color = Color(0x66F59E0B)
private val OpeningGuestButtonBg: Color = Color(0xFF141E33)
private val OpeningGuestButtonBorder: Color = Color(0x5538BDF8)

@Composable
fun WelcomeScreen(
    language: AppLanguage,
    strings: AppStrings,
    backupErrorMessage: String? = null,
    onGoogleSignedIn: (GoogleAccountProfile) -> Unit,
    onContinueAsGuest: () -> Unit,
    onRestoreBackupUri: (Uri) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val logoScale = remember { Animatable(0.84f) }
    val logoAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleSlideY = remember { Animatable(22f) }
    val buttonsAlpha = remember { Animatable(0f) }
    val buttonsSlideY = remember { Animatable(30f) }

    var isSigningIn by remember { mutableStateOf(false) }
    var authNotice by remember { mutableStateOf<String?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "welcomeLogoPulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "welcomeHaloScale"
    )

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            delay(100L)
            launch { titleAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing)) }
            launch { titleSlideY.animateTo(0f, animationSpec = tween(420, easing = FastOutSlowInEasing)) }
        }
        launch {
            delay(180L)
            launch { buttonsAlpha.animateTo(1f, animationSpec = tween(460, easing = FastOutSlowInEasing)) }
            launch { buttonsSlideY.animateTo(0f, animationSpec = tween(460, easing = FastOutSlowInEasing)) }
        }
    }

    fun startGoogleSignIn() {
        if (isSigningIn) return
        authNotice = null
        scope.launch {
            isSigningIn = true
            when (val outcome = GoogleAuthManager.signInWithGoogle(context)) {
                is GoogleSignInOutcome.Success -> {
                    isSigningIn = false
                    onGoogleSignedIn(outcome.profile)
                }

                is GoogleSignInOutcome.Cancelled -> {
                    isSigningIn = false
                    authNotice = strings.googleSignInCancelled
                }

                is GoogleSignInOutcome.Error -> {
                    isSigningIn = false
                    authNotice = GoogleAuthManager.friendlyErrorMessage(outcome.reason, language)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OpeningDarkSurface)
            .drawBehind {
                val radius = size.minDimension * 0.62f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            OpeningDarkAmbientGlow.copy(alpha = 0.62f),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height * 0.36f),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(size.width / 2f, size.height * 0.36f)
                )
            }
            .safeDrawingPadding()
            .padding(horizontal = 22.dp, vertical = 18.dp)
            .testTag("welcome_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Lowered, centered Hero: Confirmed final notebook logo + big WHITE Playfair "My Reckon" + English "Multi-Currency Finance"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 88.dp, bottom = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(154.dp)
                                .scale(haloScale)
                                .alpha(logoAlpha.value * 0.44f)
                                .background(
                                    brush = Brush.radialGradient(
                                        listOf(
                                            SkyCyanBright.copy(alpha = 0.36f),
                                            SkyCyanPrimary.copy(alpha = 0.14f),
                                            Color.Transparent
                                        )
                                    ),
                                    shape = CircleShape
                                )
                        )
                        AmarHisabLogoBadge(
                            size = 114.dp,
                            modifier = Modifier
                                .scale(logoScale.value)
                                .alpha(logoAlpha.value)
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            alpha = titleAlpha.value
                            translationY = titleSlideY.value
                        }
                    ) {
                        Text(
                            text = "My Reckon",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = BrandLuxurySerifFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 44.sp,
                                lineHeight = 50.sp,
                                letterSpacing = 1.6.sp
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("welcome_brand_title")
                        )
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
                            color = OpeningSubtitleColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("welcome_brand_subtitle")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Bottom Entry Actions: Cyan "Continue with Google" + Outlined "Offline Guest Mode"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = buttonsAlpha.value
                        translationY = buttonsSlideY.value
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = OpeningDarkCardBg,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, OpeningDarkCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val activeNotice = authNotice ?: backupErrorMessage
                        if (!activeNotice.isNullOrBlank()) {
                            Surface(
                                color = OpeningNoticeBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, OpeningNoticeBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("welcome_auth_notice")
                            ) {
                                Text(
                                    text = activeNotice,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = Color(0xFFFDE68A),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }

                        // Primary Cyan Filled Button: Continue with Google
                        Button(
                            onClick = { startGoogleSignIn() },
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkyCyanPrimary,
                                contentColor = Color.White,
                                disabledContainerColor = SkyCyanPrimary.copy(alpha = 0.5f),
                                disabledContentColor = Color.White.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("welcome_google_signin_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.2.dp,
                                    color = Color.White
                                )
                            } else {
                                GoogleGLogo(size = 20.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Continue with Google",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        letterSpacing = 0.4.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Secondary Outlined Button: Offline Guest Mode
                        OutlinedButton(
                            onClick = onContinueAsGuest,
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            border = BorderStroke(1.2.dp, OpeningGuestButtonBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = OpeningGuestButtonBg,
                                contentColor = Color.White,
                                disabledContentColor = Color.White.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("welcome_guest_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonOutline,
                                contentDescription = null,
                                tint = SkyCyanBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Offline Guest Mode",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    letterSpacing = 0.4.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.developer_attribution),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = OpeningAttributionColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .testTag("welcome_developer_attribution")
                )
            }
        }
    }
}
