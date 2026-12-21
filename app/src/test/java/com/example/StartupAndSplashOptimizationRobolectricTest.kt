package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.StartupThemeCache
import com.example.data.local.UserPrefs
import com.example.data.model.AppColourTheme
import com.example.data.model.AppThemeMode
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.SPLASH_MIN_DURATION_MS
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.theme.DarkCanvasMid
import com.example.ui.theme.LightCanvasMid
import com.example.ui.theme.resolveThemeCanvasColor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartupAndSplashOptimizationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context by lazy { ApplicationProvider.getApplicationContext<android.content.Context>() }

    @Before
    fun setUp() {
        StartupThemeCache.clearForTests(context)
    }

    @After
    fun tearDown() {
        StartupThemeCache.clearForTests(context)
    }

    @Test
    fun `startup cache resolves dark and light canvas colors matching theme pixel-for-pixel`() {
        StartupThemeCache.writeThemeMode(context, AppThemeMode.DARK)
        StartupThemeCache.writeLanguage(context, AppLanguage.BN)

        val darkSnapshot = StartupThemeCache.read(context)
        assertTrue(darkSnapshot.hasSavedSnapshot)
        assertTrue(darkSnapshot.resolveIsDark(isSystemDark = false))
        assertEquals(DarkCanvasMid.toArgb(), darkSnapshot.resolveCanvasArgb(isSystemDark = false))
        assertEquals(AppLanguage.BN, darkSnapshot.language)

        val seededDarkPrefs = StartupThemeCache.seedInitialPrefs(context)
        assertEquals(AppThemeMode.DARK, seededDarkPrefs.themeMode)
        assertTrue(seededDarkPrefs.isDarkTheme)
        assertEquals(AppLanguage.BN, seededDarkPrefs.language)

        StartupThemeCache.writeThemeMode(context, AppThemeMode.LIGHT)
        StartupThemeCache.writeColourTheme(context, AppColourTheme.SKY_CYAN)
        val lightSnapshot = StartupThemeCache.read(context)
        assertFalse(lightSnapshot.resolveIsDark(isSystemDark = true))
        assertEquals(LightCanvasMid.toArgb(), lightSnapshot.resolveCanvasArgb(isSystemDark = true))

        StartupThemeCache.writeThemeMode(context, AppThemeMode.AUTO)
        val autoSnapshot = StartupThemeCache.read(context)
        assertTrue(autoSnapshot.resolveIsDark(isSystemDark = true))
        assertFalse(autoSnapshot.resolveIsDark(isSystemDark = false))
        assertEquals(DarkCanvasMid.toArgb(), autoSnapshot.resolveCanvasArgb(isSystemDark = true))
        assertEquals(LightCanvasMid.toArgb(), autoSnapshot.resolveCanvasArgb(isSystemDark = false))
    }

    @Test
    fun `startup cache syncFromPrefs mirrors custom theme color and matches resolveThemeCanvasColor`() {
        val customColor = 0xFF10B981L
        val prefs = UserPrefs(
            language = AppLanguage.BN,
            themeMode = AppThemeMode.LIGHT,
            isDarkTheme = false,
            colourTheme = AppColourTheme.CUSTOM,
            customThemeColorArgb = customColor
        )
        StartupThemeCache.syncFromPrefs(context, prefs)

        val snapshot = StartupThemeCache.read(context)
        assertEquals(AppColourTheme.CUSTOM, snapshot.colourTheme)
        assertEquals(customColor, snapshot.customThemeColorArgb)
        assertEquals(
            resolveThemeCanvasColor(
                darkTheme = false,
                colourTheme = AppColourTheme.CUSTOM,
                customThemeColorArgb = customColor
            ).toArgb(),
            snapshot.resolveCanvasArgb(isSystemDark = false)
        )
    }

    @Test
    fun `launch window background matches dark navy blue and splash keeps single-line title with 1_2s modern timing`() {
        var finishedCount = 0
        val launchResArgb = androidx.core.content.ContextCompat.getColor(
            context,
            R.color.launch_window_background
        )
        assertEquals(DarkCanvasMid.toArgb(), launchResArgb)
        assertEquals(DarkCanvasMid, com.example.ui.screens.SplashNavyBackground)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                SplashScreen(
                    strings = StringsProvider.bangla,
                    isAppReady = true,
                    onSplashFinished = { finishedCount++ }
                )
            }
        }

        // Frame 0: dark navy canvas and branding nodes mounted immediately without flash
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("splash_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("splash_logo", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("splash_title_english", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("My Reckon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("splash_tagline", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("আমার হিসাব", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Multi-Currency Finance", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(0, finishedCount)

        // Advance past slide-up (~550ms) and verify "My Reckon" stays strictly on 1 single line
        composeRule.mainClock.advanceTimeBy(600L)
        val titleNode = composeRule.onNodeWithTag("splash_title_english", useUnmergedTree = true)
            .fetchSemanticsNode()
        val textLayoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        titleNode.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            .action?.invoke(textLayoutResults)
        assertTrue("Expected text layout result for My Reckon splash title", textLayoutResults.isNotEmpty())
        assertEquals(1, textLayoutResults.first().lineCount)

        // Timing budget: ~550ms slide-up + ~400ms hold + ~250ms cross-fade = ~1.20s total
        assertEquals(550, com.example.ui.screens.SPLASH_SLIDE_IN_DURATION_MS)
        assertEquals(400L, com.example.ui.screens.SPLASH_HOLD_DURATION_MS)
        assertEquals(250, com.example.ui.screens.SPLASH_EXIT_TRANSITION_MS)
        val totalMs = SPLASH_MIN_DURATION_MS + com.example.ui.screens.SPLASH_EXIT_TRANSITION_MS
        assertTrue("Expected total splash around 1.0s-1.2s, got $totalMs", totalMs in 1000L..1250L)

        // Still holding before SPLASH_MIN_DURATION_MS completes
        assertEquals(0, finishedCount)

        // Advance past hold -> finishes cleanly
        org.robolectric.shadows.ShadowLooper.idleMainLooper(
            SPLASH_MIN_DURATION_MS + 50L,
            java.util.concurrent.TimeUnit.MILLISECONDS
        )
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
        assertEquals(1, finishedCount)
    }

    @Test
    fun `splash screen waits for app readiness before transitioning and allows tap once ready`() {
        val readyState = mutableStateOf(false)
        var finishedCount = 0

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AmarHisabTheme(darkTheme = false) {
                SplashScreen(
                    strings = StringsProvider.english,
                    isAppReady = readyState.value,
                    onSplashFinished = { finishedCount++ }
                )
            }
        }

        composeRule.mainClock.advanceTimeByFrame()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(
            SPLASH_MIN_DURATION_MS + 100L,
            java.util.concurrent.TimeUnit.MILLISECONDS
        )
        composeRule.mainClock.advanceTimeBy(SPLASH_MIN_DURATION_MS + 100L)
        composeRule.onNodeWithTag("splash_screen").performClick()
        composeRule.waitForIdle()
        assertEquals(0, finishedCount)

        readyState.value = true
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(1, finishedCount)
    }
}
