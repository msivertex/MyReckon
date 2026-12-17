package com.example.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

enum class HapticStyle {
    LIGHT_TAP,
    TOGGLE,
    CONFIRM,
    LONG_PRESS,
    DRAG_STEP,
    WARNING
}

interface AppHapticController {
    val isEnabled: Boolean
    fun trigger(style: HapticStyle = HapticStyle.LIGHT_TAP, force: Boolean = false)
}

object NoOpAppHapticController : AppHapticController {
    override val isEnabled: Boolean = false
    override fun trigger(style: HapticStyle, force: Boolean) = Unit
}

/**
 * Centralized, safe haptic vibration engine for Android devices.
 * Respects the app's "Haptic Vibration Feedback" preference strictly:
 * - When enabled, emits subtle tactile vibration via VibratorManager / Vibrator
 *   with safe View/Compose HapticFeedback fallback when no hardware vibrator is available.
 * - When disabled, suppresses all vibrations completely unless [force] is explicitly true
 *   (used only for the instant confirmation pulse when turning the setting ON).
 */
object DeviceHapticEngine {

    private fun resolveVibrator(context: Context): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun vibrate(
        context: Context?,
        view: View?,
        composeHaptic: HapticFeedback?,
        style: HapticStyle,
        enabled: Boolean,
        force: Boolean = false
    ): Boolean {
        if (!enabled && !force) return false

        val durationMs: Long
        val amplitude: Int
        when (style) {
            HapticStyle.LIGHT_TAP -> {
                durationMs = 12L
                amplitude = 55
            }
            HapticStyle.TOGGLE -> {
                durationMs = 16L
                amplitude = 80
            }
            HapticStyle.CONFIRM -> {
                durationMs = 20L
                amplitude = 95
            }
            HapticStyle.LONG_PRESS -> {
                durationMs = 30L
                amplitude = 125
            }
            HapticStyle.DRAG_STEP -> {
                durationMs = 10L
                amplitude = 50
            }
            HapticStyle.WARNING -> {
                durationMs = 35L
                amplitude = 145
            }
        }

        // 1. Primary: Hardware Vibrator / VibratorManager (subtle, consistent across OEMs)
        val vibrator = context?.let { resolveVibrator(it) }
        val vibratedWithHardware = if (vibrator != null && runCatching { vibrator.hasVibrator() }.getOrDefault(false)) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val hasAmp = runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)
                    val effect = VibrationEffect.createOneShot(
                        durationMs,
                        if (hasAmp) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
                    )
                    vibrator.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
                true
            }.getOrDefault(false)
        } else {
            false
        }

        if (vibratedWithHardware) return true

        // 2. Fallback: Android View HapticFeedbackConstants (safe on devices without direct vibrator control)
        val viewHandled = if (view != null) {
            runCatching {
                val constant = when (style) {
                    HapticStyle.LIGHT_TAP -> HapticFeedbackConstants.KEYBOARD_TAP
                    HapticStyle.TOGGLE -> HapticFeedbackConstants.CLOCK_TICK
                    HapticStyle.CONFIRM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.VIRTUAL_KEY
                    }
                    HapticStyle.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
                    HapticStyle.DRAG_STEP -> HapticFeedbackConstants.CLOCK_TICK
                    HapticStyle.WARNING -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.REJECT
                    } else {
                        HapticFeedbackConstants.LONG_PRESS
                    }
                }
                @Suppress("DEPRECATION")
                view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
            }.getOrDefault(false)
        } else {
            false
        }

        if (viewHandled) return true

        // 3. Final fallback: Compose LocalHapticFeedback
        if (composeHaptic != null) {
            return runCatching {
                val type = when (style) {
                    HapticStyle.LONG_PRESS, HapticStyle.WARNING -> HapticFeedbackType.LongPress
                    else -> HapticFeedbackType.TextHandleMove
                }
                composeHaptic.performHapticFeedback(type)
                true
            }.getOrDefault(false)
        }

        return false
    }
}

class DeviceAppHapticController(
    private val context: Context?,
    private val view: View?,
    private val composeHaptic: HapticFeedback?,
    override val isEnabled: Boolean
) : AppHapticController {
    override fun trigger(style: HapticStyle, force: Boolean) {
        DeviceHapticEngine.vibrate(
            context = context,
            view = view,
            composeHaptic = composeHaptic,
            style = style,
            enabled = isEnabled,
            force = force
        )
    }
}

val LocalAppHaptics = staticCompositionLocalOf<AppHapticController> { NoOpAppHapticController }

@Composable
fun rememberAppHapticController(enabled: Boolean): AppHapticController {
    val context = LocalContext.current
    val view = LocalView.current
    val composeHaptic = LocalHapticFeedback.current
    return remember(context, view, composeHaptic, enabled) {
        DeviceAppHapticController(
            context = context,
            view = view,
            composeHaptic = composeHaptic,
            isEnabled = enabled
        )
    }
}
