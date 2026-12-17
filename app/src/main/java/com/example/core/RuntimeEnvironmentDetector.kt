package com.example.core

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.localization.AppLanguage
import kotlin.math.roundToInt

enum class RuntimeOs {
    ANDROID,
    ANDROID_TV,
    CHROME_OS,
    IOS,
    IPADOS,
    MACOS,
    WINDOWS,
    LINUX,
    UNKNOWN
}

enum class RuntimeExecutionMode {
    NATIVE_APK,
    WEBVIEW,
    MOBILE_BROWSER,
    DESKTOP_BROWSER,
    ANDROID_DESKTOP_MODE,
    TV_LEANBACK
}

enum class DeviceFormFactor {
    PHONE,
    TABLET,
    DESKTOP,
    TV
}

enum class ViewportWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

enum class ViewportOrientation {
    PORTRAIT,
    LANDSCAPE
}

enum class RuntimeAudioAlertMode {
    NATIVE_ALARM_SERVICE,
    TV_ALERT_BANNER,
    DESKTOP_NOTIFICATION_AUDIO,
    BROWSER_AUDIO_QUEUE
}

data class AdaptiveLayoutSpec(
    val useNavigationRail: Boolean,
    val contentMaxWidthDp: Int,
    val modalMaxWidthDp: Int,
    val gridColumns: Int,
    val horizontalPaddingDp: Int,
    val cardSpacingDp: Int,
    val previewAspectRatio: Float,
    val isCompactHeight: Boolean,
    val isTvFocusMode: Boolean
)

data class RuntimeEnvironmentInfo(
    val os: RuntimeOs,
    val executionMode: RuntimeExecutionMode,
    val formFactor: DeviceFormFactor,
    val widthClass: ViewportWidthClass,
    val orientation: ViewportOrientation,
    val viewportWidthDp: Int,
    val viewportHeightDp: Int,
    val browserName: String,
    val isTouchDevice: Boolean,
    val hasLeanbackTv: Boolean,
    val isDesktopMode: Boolean,
    val audioAlertMode: RuntimeAudioAlertMode,
    val layoutSpec: AdaptiveLayoutSpec
) {
    val isCompactPhone: Boolean
        get() = formFactor == DeviceFormFactor.PHONE && widthClass == ViewportWidthClass.COMPACT

    val isLargeScreen: Boolean
        get() = layoutSpec.useNavigationRail

    fun osLabel(language: AppLanguage): String {
        val isBn = language.isBangla
        return when (os) {
            RuntimeOs.ANDROID -> if (isBn) "অ্যান্ড্রয়েড" else "Android"
            RuntimeOs.ANDROID_TV -> if (isBn) "অ্যান্ড্রয়েড টিভি" else "Android TV"
            RuntimeOs.CHROME_OS -> "ChromeOS"
            RuntimeOs.IOS -> "iOS"
            RuntimeOs.IPADOS -> "iPadOS"
            RuntimeOs.MACOS -> "macOS"
            RuntimeOs.WINDOWS -> if (isBn) "উইন্ডোজ" else "Windows"
            RuntimeOs.LINUX -> if (isBn) "লিনাক্স" else "Linux"
            RuntimeOs.UNKNOWN -> if (isBn) "ডিভাইস" else "Device"
        }
    }

    fun formFactorLabel(language: AppLanguage): String {
        val isBn = language.isBangla
        return when (formFactor) {
            DeviceFormFactor.PHONE -> if (isBn) "ফোন" else "Phone"
            DeviceFormFactor.TABLET -> when (os) {
                RuntimeOs.IPADOS -> if (isBn) "আইপ্যাড" else "iPad"
                else -> if (isBn) "ট্যাবলেট" else "Tablet"
            }
            DeviceFormFactor.DESKTOP -> when (os) {
                RuntimeOs.MACOS -> if (isBn) "ম্যাক / ল্যাপটপ" else "Mac / Desktop"
                RuntimeOs.ANDROID -> if (isBn) "ডেস্কটপ মোড" else "Desktop Mode"
                else -> if (isBn) "ডেস্কটপ / ল্যাপটপ" else "Desktop / Laptop"
            }
            DeviceFormFactor.TV -> if (isBn) "টিভি স্ক্রিন" else "TV Display"
        }
    }

    fun executionModeLabel(language: AppLanguage): String {
        val isBn = language.isBangla
        return when (executionMode) {
            RuntimeExecutionMode.NATIVE_APK -> if (isBn) "নেটিভ অ্যাপ" else "Native App"
            RuntimeExecutionMode.WEBVIEW -> if (isBn) "ওয়েবভিউ" else "WebView"
            RuntimeExecutionMode.MOBILE_BROWSER -> if (isBn) "মোবাইল ব্রাউজার" else "Mobile Browser"
            RuntimeExecutionMode.DESKTOP_BROWSER -> if (isBn) "ডেস্কটপ ব্রাউজার" else "Desktop Browser"
            RuntimeExecutionMode.ANDROID_DESKTOP_MODE -> if (isBn) "ডেস্কটপ মোড" else "Desktop Mode"
            RuntimeExecutionMode.TV_LEANBACK -> if (isBn) "টিভি মোড" else "TV Mode"
        }
    }

    fun environmentBadgeText(language: AppLanguage): String {
        val base = "${osLabel(language)} • ${formFactorLabel(language)}"
        return if (browserName.isNotBlank() &&
            executionMode in setOf(
                RuntimeExecutionMode.WEBVIEW,
                RuntimeExecutionMode.MOBILE_BROWSER,
                RuntimeExecutionMode.DESKTOP_BROWSER
            )
        ) {
            "$base ($browserName)"
        } else {
            base
        }
    }

    fun voiceDeliveryHint(language: AppLanguage): String {
        val isBn = language.isBangla
        return when (audioAlertMode) {
            RuntimeAudioAlertMode.NATIVE_ALARM_SERVICE -> if (isBn) {
                "লক স্ক্রিন ও অন্যান্য অ্যাপের উপরেও অ্যালার্ম ভয়েস ও নোটিফিকেশন"
            } else {
                "Alarm voice & notification across lock screen and other apps"
            }
            RuntimeAudioAlertMode.TV_ALERT_BANNER -> if (isBn) {
                "টিভি স্ক্রিন ব্যানার ও ভয়েস অ্যালার্ট সক্রিয়"
            } else {
                "TV banner notification & voice alert ready"
            }
            RuntimeAudioAlertMode.DESKTOP_NOTIFICATION_AUDIO -> if (isBn) {
                "ডেস্কটপ নোটিফিকেশন ও ভয়েস অ্যালার্ট সক্রিয়"
            } else {
                "Desktop notification & voice alert ready"
            }
            RuntimeAudioAlertMode.BROWSER_AUDIO_QUEUE -> if (isBn) {
                "ব্রাউজার নোটিফিকেশন ও অডিও ফোকাস ভয়েস অ্যালার্ট"
            } else {
                "Browser notification with automatic voice audio fallback"
            }
        }
    }
}

object RuntimeEnvironmentDetector {

    private const val FEATURE_CHROME_OS_ARC = "org.chromium.arc"
    private const val FEATURE_CHROME_OS_ARC_DM = "org.chromium.arc.device_management"

    fun defaultPhoneEnvironment(): RuntimeEnvironmentInfo = classifyFromSignals(
        viewportWidthDp = 412,
        viewportHeightDp = 915,
        isNativeApk = true,
        isLeanbackTv = false,
        isChromeOs = false,
        isAndroidDesktopMode = false,
        hasTouchScreen = true,
        userAgent = null
    )

    fun detectAndroidRuntime(
        context: Context,
        viewportWidthDp: Int,
        viewportHeightDp: Int,
        userAgentOverride: String? = null
    ): RuntimeEnvironmentInfo {
        val pm = context.packageManager
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val config = context.resources.configuration
        val uiModeType = uiModeManager?.currentModeType
            ?: (config.uiMode and Configuration.UI_MODE_TYPE_MASK)

        val hasLeanbackFeature = runCatching {
            pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
                @Suppress("DEPRECATION")
                pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
        }.getOrDefault(false)
        val isTvUiMode = uiModeType == Configuration.UI_MODE_TYPE_TELEVISION
        val isLeanbackTv = hasLeanbackFeature || isTvUiMode

        val isChromeOs = runCatching {
            pm.hasSystemFeature(FEATURE_CHROME_OS_ARC) ||
                pm.hasSystemFeature(FEATURE_CHROME_OS_ARC_DM) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && pm.hasSystemFeature(PackageManager.FEATURE_PC))
        }.getOrDefault(false) ||
            Build.DEVICE.orEmpty().endsWith("_cheets", ignoreCase = true) ||
            Build.BRAND.orEmpty().equals("chromium", ignoreCase = true)

        val hasTouchScreen = runCatching {
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        }.getOrDefault(!isLeanbackTv)

        val isDeskUiMode = uiModeType == Configuration.UI_MODE_TYPE_DESK
        val isFreeformOrExpandedDesktop = !isLeanbackTv &&
            (isDeskUiMode || (viewportWidthDp >= 900 && !hasTouchScreen))

        return classifyFromSignals(
            viewportWidthDp = viewportWidthDp.coerceAtLeast(320),
            viewportHeightDp = viewportHeightDp.coerceAtLeast(320),
            isNativeApk = userAgentOverride.isNullOrBlank(),
            isLeanbackTv = isLeanbackTv,
            isChromeOs = isChromeOs,
            isAndroidDesktopMode = isFreeformOrExpandedDesktop,
            hasTouchScreen = hasTouchScreen,
            userAgent = userAgentOverride
        )
    }

    fun classifyFromSignals(
        viewportWidthDp: Int,
        viewportHeightDp: Int,
        isNativeApk: Boolean = true,
        isLeanbackTv: Boolean = false,
        isChromeOs: Boolean = false,
        isAndroidDesktopMode: Boolean = false,
        hasTouchScreen: Boolean = true,
        userAgent: String? = null
    ): RuntimeEnvironmentInfo {
        val safeW = viewportWidthDp.coerceAtLeast(320)
        val safeH = viewportHeightDp.coerceAtLeast(320)
        val ua = userAgent.orEmpty()
        val uaLower = ua.lowercase()

        val widthClass = when {
            safeW >= 840 -> ViewportWidthClass.EXPANDED
            safeW >= 600 -> ViewportWidthClass.MEDIUM
            else -> ViewportWidthClass.COMPACT
        }
        val orientation = if (safeW >= safeH) ViewportOrientation.LANDSCAPE else ViewportOrientation.PORTRAIT
        val isCompactHeight = safeH < 480

        val tvUaDetected = isLeanbackTv ||
            uaLower.contains("android tv") ||
            uaLower.contains("googletv") ||
            uaLower.contains("smarttv") ||
            uaLower.contains("smart-tv") ||
            uaLower.contains("tizen") ||
            uaLower.contains("web0s") ||
            uaLower.contains("webos") ||
            uaLower.contains("aftb") ||
            uaLower.contains("aftt") ||
            uaLower.contains("aftm") ||
            uaLower.contains("bravia") ||
            uaLower.contains("leanback")

        val isWebViewUa = uaLower.contains("; wv)") ||
            (uaLower.contains("android") && uaLower.contains("version/") && !uaLower.contains("safari/"))

        val detectedOs: RuntimeOs = when {
            tvUaDetected -> RuntimeOs.ANDROID_TV
            isChromeOs || uaLower.contains("cros") -> RuntimeOs.CHROME_OS
            uaLower.contains("ipad") || (uaLower.contains("macintosh") && hasTouchScreen && uaLower.isNotBlank()) ->
                RuntimeOs.IPADOS
            uaLower.contains("iphone") || uaLower.contains("ipod") -> RuntimeOs.IOS
            uaLower.contains("macintosh") || uaLower.contains("mac os x") -> RuntimeOs.MACOS
            uaLower.contains("windows") || uaLower.contains("win64") || uaLower.contains("win32") ->
                RuntimeOs.WINDOWS
            uaLower.contains("android") -> RuntimeOs.ANDROID
            uaLower.contains("linux") && !isNativeApk -> RuntimeOs.LINUX
            isNativeApk -> RuntimeOs.ANDROID
            else -> RuntimeOs.UNKNOWN
        }

        val browserName = detectBrowserName(ua, isNativeApk, isWebViewUa)

        val executionMode: RuntimeExecutionMode = when {
            tvUaDetected -> RuntimeExecutionMode.TV_LEANBACK
            isNativeApk && (isChromeOs || isAndroidDesktopMode) -> RuntimeExecutionMode.ANDROID_DESKTOP_MODE
            isNativeApk -> RuntimeExecutionMode.NATIVE_APK
            isWebViewUa -> RuntimeExecutionMode.WEBVIEW
            detectedOs == RuntimeOs.ANDROID && (isAndroidDesktopMode || (!uaLower.contains("mobile") && safeW >= 960)) ->
                RuntimeExecutionMode.ANDROID_DESKTOP_MODE
            detectedOs in setOf(RuntimeOs.MACOS, RuntimeOs.WINDOWS, RuntimeOs.LINUX, RuntimeOs.CHROME_OS) ->
                RuntimeExecutionMode.DESKTOP_BROWSER
            detectedOs == RuntimeOs.IPADOS -> RuntimeExecutionMode.MOBILE_BROWSER
            detectedOs == RuntimeOs.IOS -> RuntimeExecutionMode.MOBILE_BROWSER
            detectedOs == RuntimeOs.ANDROID && uaLower.contains("mobile") -> RuntimeExecutionMode.MOBILE_BROWSER
            safeW >= 960 && !hasTouchScreen -> RuntimeExecutionMode.DESKTOP_BROWSER
            else -> RuntimeExecutionMode.MOBILE_BROWSER
        }

        val formFactor: DeviceFormFactor = when {
            tvUaDetected || detectedOs == RuntimeOs.ANDROID_TV -> DeviceFormFactor.TV
            detectedOs in setOf(RuntimeOs.MACOS, RuntimeOs.WINDOWS, RuntimeOs.LINUX, RuntimeOs.CHROME_OS) ->
                DeviceFormFactor.DESKTOP
            executionMode == RuntimeExecutionMode.ANDROID_DESKTOP_MODE -> DeviceFormFactor.DESKTOP
            detectedOs == RuntimeOs.IPADOS -> DeviceFormFactor.TABLET
            detectedOs == RuntimeOs.IOS -> if (safeW >= 744) DeviceFormFactor.TABLET else DeviceFormFactor.PHONE
            widthClass == ViewportWidthClass.EXPANDED && (!hasTouchScreen || safeW >= 1100) ->
                DeviceFormFactor.DESKTOP
            widthClass == ViewportWidthClass.MEDIUM || widthClass == ViewportWidthClass.EXPANDED ->
                DeviceFormFactor.TABLET
            else -> DeviceFormFactor.PHONE
        }

        val audioAlertMode: RuntimeAudioAlertMode = when {
            formFactor == DeviceFormFactor.TV || detectedOs == RuntimeOs.ANDROID_TV ->
                RuntimeAudioAlertMode.TV_ALERT_BANNER
            executionMode == RuntimeExecutionMode.NATIVE_APK && detectedOs == RuntimeOs.ANDROID ->
                RuntimeAudioAlertMode.NATIVE_ALARM_SERVICE
            executionMode == RuntimeExecutionMode.ANDROID_DESKTOP_MODE ||
                detectedOs in setOf(RuntimeOs.CHROME_OS, RuntimeOs.MACOS, RuntimeOs.WINDOWS, RuntimeOs.LINUX) ->
                RuntimeAudioAlertMode.DESKTOP_NOTIFICATION_AUDIO
            else -> RuntimeAudioAlertMode.BROWSER_AUDIO_QUEUE
        }

        val useNavigationRail = formFactor != DeviceFormFactor.PHONE || widthClass != ViewportWidthClass.COMPACT
        val contentMaxWidthDp = when (formFactor) {
            DeviceFormFactor.TV -> 1240
            DeviceFormFactor.DESKTOP -> 1120
            DeviceFormFactor.TABLET -> if (widthClass == ViewportWidthClass.EXPANDED) 980 else 840
            DeviceFormFactor.PHONE -> if (orientation == ViewportOrientation.LANDSCAPE) 720 else 600
        }
        val modalMaxWidthDp = when (formFactor) {
            DeviceFormFactor.TV -> 640
            DeviceFormFactor.DESKTOP -> 600
            DeviceFormFactor.TABLET -> 540
            DeviceFormFactor.PHONE -> 460
        }
        val gridColumns = when {
            formFactor == DeviceFormFactor.TV -> 3
            formFactor == DeviceFormFactor.DESKTOP && widthClass == ViewportWidthClass.EXPANDED -> 3
            formFactor == DeviceFormFactor.DESKTOP -> 2
            formFactor == DeviceFormFactor.TABLET -> 2
            orientation == ViewportOrientation.LANDSCAPE && safeW >= 600 -> 2
            else -> 1
        }
        val horizontalPaddingDp = when (formFactor) {
            DeviceFormFactor.TV -> 40
            DeviceFormFactor.DESKTOP -> 28
            DeviceFormFactor.TABLET -> 22
            DeviceFormFactor.PHONE -> 16
        }
        val cardSpacingDp = when (formFactor) {
            DeviceFormFactor.TV -> 20
            DeviceFormFactor.DESKTOP -> 16
            DeviceFormFactor.TABLET -> 14
            DeviceFormFactor.PHONE -> 12
        }
        val previewAspectRatio = when (formFactor) {
            DeviceFormFactor.TV -> 16f / 9f
            DeviceFormFactor.DESKTOP -> 1.6f
            DeviceFormFactor.TABLET -> if (orientation == ViewportOrientation.LANDSCAPE) 1.4f else 0.78f
            DeviceFormFactor.PHONE -> if (orientation == ViewportOrientation.LANDSCAPE) 1.55f else 0.58f
        }

        val layoutSpec = AdaptiveLayoutSpec(
            useNavigationRail = useNavigationRail,
            contentMaxWidthDp = contentMaxWidthDp,
            modalMaxWidthDp = modalMaxWidthDp,
            gridColumns = gridColumns,
            horizontalPaddingDp = horizontalPaddingDp,
            cardSpacingDp = cardSpacingDp,
            previewAspectRatio = previewAspectRatio,
            isCompactHeight = isCompactHeight,
            isTvFocusMode = formFactor == DeviceFormFactor.TV || detectedOs == RuntimeOs.ANDROID_TV
        )

        return RuntimeEnvironmentInfo(
            os = detectedOs,
            executionMode = executionMode,
            formFactor = formFactor,
            widthClass = widthClass,
            orientation = orientation,
            viewportWidthDp = safeW,
            viewportHeightDp = safeH,
            browserName = browserName,
            isTouchDevice = hasTouchScreen,
            hasLeanbackTv = tvUaDetected,
            isDesktopMode = formFactor == DeviceFormFactor.DESKTOP || isAndroidDesktopMode,
            audioAlertMode = audioAlertMode,
            layoutSpec = layoutSpec
        )
    }

    private fun detectBrowserName(ua: String, isNativeApk: Boolean, isWebView: Boolean): String {
        if (isNativeApk && ua.isBlank()) return "Native App"
        if (isWebView) return "Android WebView"
        val lower = ua.lowercase()
        return when {
            lower.contains("edg/") || lower.contains("edga/") || lower.contains("edgios/") -> "Edge"
            lower.contains("samsungbrowser") -> "Samsung Internet"
            lower.contains("opr/") || lower.contains("opera") -> "Opera"
            lower.contains("firefox") || lower.contains("fxios") -> "Firefox"
            lower.contains("crios") || lower.contains("chrome") -> "Chrome"
            lower.contains("safari") -> "Safari"
            isNativeApk -> "Native App"
            else -> "Browser"
        }
    }
}

val LocalRuntimeEnvironment = staticCompositionLocalOf {
    RuntimeEnvironmentDetector.defaultPhoneEnvironment()
}

@Composable
fun ProvideRuntimeEnvironment(
    userAgentOverride: String? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthDp = maxWidth.value.roundToInt().coerceAtLeast(320)
        val heightDp = maxHeight.value.roundToInt().coerceAtLeast(320)
        val runtimeEnv = remember(context, widthDp, heightDp, userAgentOverride) {
            RuntimeEnvironmentDetector.detectAndroidRuntime(
                context = context,
                viewportWidthDp = widthDp,
                viewportHeightDp = heightDp,
                userAgentOverride = userAgentOverride
            )
        }
        CompositionLocalProvider(LocalRuntimeEnvironment provides runtimeEnv) {
            content()
        }
    }
}
