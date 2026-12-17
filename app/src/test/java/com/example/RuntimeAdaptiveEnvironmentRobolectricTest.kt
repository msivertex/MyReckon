package com.example

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.core.BiometricAvailability
import com.example.core.BiometricAuthHelper
import com.example.core.BiometricCapabilityInfo
import com.example.core.DeviceFormFactor
import com.example.core.LocalRuntimeEnvironment
import com.example.core.RuntimeAudioAlertMode
import com.example.core.RuntimeEnvironmentDetector
import com.example.core.RuntimeExecutionMode
import com.example.core.RuntimeOs
import com.example.core.ViewportOrientation
import com.example.core.ViewportWidthClass
import com.example.data.local.UserPrefs
import com.example.data.model.AppTab
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.notifications.AmarHisabNotificationManager
import com.example.ui.components.FloatingCrystalBottomBar
import com.example.ui.components.FloatingCrystalNavigationRail
import com.example.ui.screens.ThemeCustomizationScreen
import com.example.ui.theme.AmarHisabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RuntimeAdaptiveEnvironmentRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun granularRuntimeClassifier_detectsAllTargetOsBrowsersAndFormFactors() {
        // 1. Android Native APK Phone
        val androidPhone = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 412,
            viewportHeightDp = 915,
            isNativeApk = true,
            hasTouchScreen = true
        )
        assertEquals(RuntimeOs.ANDROID, androidPhone.os)
        assertEquals(RuntimeExecutionMode.NATIVE_APK, androidPhone.executionMode)
        assertEquals(DeviceFormFactor.PHONE, androidPhone.formFactor)
        assertEquals(ViewportWidthClass.COMPACT, androidPhone.widthClass)
        assertEquals(ViewportOrientation.PORTRAIT, androidPhone.orientation)
        assertFalse(androidPhone.layoutSpec.useNavigationRail)
        assertEquals(1, androidPhone.layoutSpec.gridColumns)
        assertEquals(RuntimeAudioAlertMode.NATIVE_ALARM_SERVICE, androidPhone.audioAlertMode)

        // 2. Android WebView
        val androidWebView = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 412,
            viewportHeightDp = 892,
            isNativeApk = false,
            userAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/UQ1A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/125.0.0.0 Mobile Safari/537.36"
        )
        assertEquals(RuntimeOs.ANDROID, androidWebView.os)
        assertEquals(RuntimeExecutionMode.WEBVIEW, androidWebView.executionMode)
        assertEquals("Android WebView", androidWebView.browserName)
        assertEquals(RuntimeAudioAlertMode.BROWSER_AUDIO_QUEUE, androidWebView.audioAlertMode)

        // 3. Android Mobile Browser
        val androidMobileBrowser = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 390,
            viewportHeightDp = 844,
            isNativeApk = false,
            userAgent = "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        )
        assertEquals(RuntimeOs.ANDROID, androidMobileBrowser.os)
        assertEquals(RuntimeExecutionMode.MOBILE_BROWSER, androidMobileBrowser.executionMode)
        assertEquals("Chrome", androidMobileBrowser.browserName)

        // 4. Android Desktop Mode
        val androidDesktop = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 1280,
            viewportHeightDp = 800,
            isNativeApk = true,
            isAndroidDesktopMode = true,
            hasTouchScreen = false
        )
        assertEquals(RuntimeOs.ANDROID, androidDesktop.os)
        assertEquals(RuntimeExecutionMode.ANDROID_DESKTOP_MODE, androidDesktop.executionMode)
        assertEquals(DeviceFormFactor.DESKTOP, androidDesktop.formFactor)
        assertEquals(ViewportWidthClass.EXPANDED, androidDesktop.widthClass)
        assertTrue(androidDesktop.layoutSpec.useNavigationRail)
        assertEquals(3, androidDesktop.layoutSpec.gridColumns)
        assertEquals(RuntimeAudioAlertMode.DESKTOP_NOTIFICATION_AUDIO, androidDesktop.audioAlertMode)

        // 5. iOS iPhone
        val iosIphone = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 393,
            viewportHeightDp = 852,
            isNativeApk = false,
            hasTouchScreen = true,
            userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1"
        )
        assertEquals(RuntimeOs.IOS, iosIphone.os)
        assertEquals(DeviceFormFactor.PHONE, iosIphone.formFactor)
        assertEquals("Safari", iosIphone.browserName)

        // 6. iPadOS (modern Macintosh + touch UA)
        val ipadOs = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 834,
            viewportHeightDp = 1194,
            isNativeApk = false,
            hasTouchScreen = true,
            userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Safari/605.1.15"
        )
        assertEquals(RuntimeOs.IPADOS, ipadOs.os)
        assertEquals(DeviceFormFactor.TABLET, ipadOs.formFactor)
        assertTrue(ipadOs.layoutSpec.useNavigationRail)
        assertEquals(2, ipadOs.layoutSpec.gridColumns)

        // 7. macOS MacBook Browser
        val macOs = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 1440,
            viewportHeightDp = 900,
            isNativeApk = false,
            hasTouchScreen = false,
            userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        )
        assertEquals(RuntimeOs.MACOS, macOs.os)
        assertEquals(RuntimeExecutionMode.DESKTOP_BROWSER, macOs.executionMode)
        assertEquals(DeviceFormFactor.DESKTOP, macOs.formFactor)
        assertEquals("Chrome", macOs.browserName)
        assertEquals(3, macOs.layoutSpec.gridColumns)

        // 8. Windows Desktop Browser (Edge)
        val windowsEdge = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 1366,
            viewportHeightDp = 768,
            isNativeApk = false,
            hasTouchScreen = false,
            userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 Edg/126.0.0.0"
        )
        assertEquals(RuntimeOs.WINDOWS, windowsEdge.os)
        assertEquals(DeviceFormFactor.DESKTOP, windowsEdge.formFactor)
        assertEquals("Edge", windowsEdge.browserName)

        // 9. Android TV / Leanback
        val androidTv = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 1920,
            viewportHeightDp = 1080,
            isNativeApk = true,
            isLeanbackTv = true,
            hasTouchScreen = false
        )
        assertEquals(RuntimeOs.ANDROID_TV, androidTv.os)
        assertEquals(RuntimeExecutionMode.TV_LEANBACK, androidTv.executionMode)
        assertEquals(DeviceFormFactor.TV, androidTv.formFactor)
        assertTrue(androidTv.layoutSpec.isTvFocusMode)
        assertTrue(androidTv.layoutSpec.useNavigationRail)
        assertEquals(3, androidTv.layoutSpec.gridColumns)
        assertEquals(RuntimeAudioAlertMode.TV_ALERT_BANNER, androidTv.audioAlertMode)
    }

    @Test
    fun adaptiveVoicePolicyAndSecurityLabels_localizeDynamicallyAcrossEnvironments() {
        val phoneEnv = RuntimeEnvironmentDetector.defaultPhoneEnvironment()
        val macEnv = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 1440,
            viewportHeightDp = 900,
            isNativeApk = false,
            hasTouchScreen = false,
            userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/605.1.15 Safari/605.1.15"
        )
        val tvEnv = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 1920,
            viewportHeightDp = 1080,
            isNativeApk = true,
            isLeanbackTv = true,
            hasTouchScreen = false
        )

        val phonePolicyBn = AmarHisabNotificationManager.resolveAdaptiveVoiceAlertPolicy(phoneEnv, AppLanguage.BN)
        assertTrue(phonePolicyBn.useAlarmClockScheduler)
        assertTrue(phonePolicyBn.useForegroundAlarmService)
        assertTrue(phonePolicyBn.deliveryHint.contains("লক স্ক্রিন"))

        val tvPolicyEn = AmarHisabNotificationManager.resolveAdaptiveVoiceAlertPolicy(tvEnv, AppLanguage.EN)
        assertFalse(tvPolicyEn.useAlarmClockScheduler)
        assertTrue(tvPolicyEn.deliveryHint.contains("TV"))

        val cap = BiometricCapabilityInfo(
            availability = BiometricAvailability.AVAILABLE,
            canUseDeviceCredential = true,
            hasFingerprint = true,
            hasFace = false
        )
        val macSecBn = BiometricAuthHelper.resolveAdaptiveSecurityLabels(macEnv, cap, AppLanguage.BN)
        assertTrue(macSecBn.biometricToggleSubtitle.contains("Touch ID"))

        val tvSecEn = BiometricAuthHelper.resolveAdaptiveSecurityLabels(tvEnv, cap, AppLanguage.EN)
        assertTrue(tvSecEn.deviceReadinessBadge.contains("TV"))
    }

    @Test
    fun floatingNavigationRail_exposesAllMainTabsAndFabOnWideScreens() {
        var selectedTab = AppTab.HOME
        var addClicked = false
        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                FloatingCrystalNavigationRail(
                    selectedTab = selectedTab,
                    strings = StringsProvider.bangla,
                    onSelectTab = { selectedTab = it },
                    onAddClick = { addClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("adaptive_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_activity").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("nav_tab_plan").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_insights").assertIsDisplayed()
        composeRule.onNodeWithTag("fab_add_transaction").assertIsDisplayed().performClick()

        assertEquals(AppTab.ACTIVITY, selectedTab)
        assertTrue(addClicked)
    }

    @Test
    fun themeLivePreview_adaptsBetweenCompactPhoneAndWideTabletDesktopNavPreview() {
        val tabletEnv = RuntimeEnvironmentDetector.classifyFromSignals(
            viewportWidthDp = 1024,
            viewportHeightDp = 768,
            isNativeApk = false,
            hasTouchScreen = true,
            userAgent = "Mozilla/5.0 (iPad; CPU OS 17_5 like Mac OS X) AppleWebKit/605.1.15 Safari/604.1"
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                CompositionLocalProvider(LocalRuntimeEnvironment provides tabletEnv) {
                    ThemeCustomizationScreen(
                        prefs = UserPrefs(language = AppLanguage.BN),
                        strings = StringsProvider.bangla,
                        onBack = {},
                        onSelectThemeMode = {},
                        onSelectColourTheme = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("theme_live_preview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preview_runtime_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preview_wide_nav").assertIsDisplayed()
    }
}
