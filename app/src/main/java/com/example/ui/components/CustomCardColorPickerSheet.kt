package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AccountEntity
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure color math helpers for HSV/RGB/HEX conversions and WCAG-friendly foreground contrast.
 */
object CardColorMath {
    data class HsvColor(
        val hue: Float,        // 0f..360f
        val saturation: Float, // 0f..1f
        val value: Float       // 0f..1f
    )

    val rainbowSpectrumColors: List<Color> = listOf(
        Color(0xFFFF0000),
        Color(0xFFFFFF00),
        Color(0xFF00FF00),
        Color(0xFF00FFFF),
        Color(0xFF0000FF),
        Color(0xFFFF00FF),
        Color(0xFFFF0000)
    )

    fun colorToHsv(color: Color): HsvColor {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return HsvColor(
            hue = hsv[0].coerceIn(0f, 360f),
            saturation = hsv[1].coerceIn(0f, 1f),
            value = hsv[2].coerceIn(0f, 1f)
        )
    }

    fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
        val clampedHue = ((hue % 360f) + 360f) % 360f
        val clampedSat = saturation.coerceIn(0f, 1f)
        val clampedVal = value.coerceIn(0f, 1f)
        return Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(clampedHue, clampedSat, clampedVal)
            )
        )
    }

    fun toHexString(color: Color): String {
        val rgb = color.toArgb() and 0x00FFFFFF
        return String.format(Locale.US, "#%06X", rgb)
    }

    fun colorToHex(color: Color): String = toHexString(color)

    /**
     * Parses a user-entered HEX string (with or without '#').
     * Supports 6-digit RRGGBB (e.g. "#1E40AF") and 3-digit shorthand RGB (e.g. "#0AF").
     * Returns null if incomplete or invalid.
     */
    fun parseHexColorOrNull(rawInput: String): Color? {
        val cleaned = rawInput.trim().removePrefix("#").uppercase(Locale.US)
        val expanded = when (cleaned.length) {
            6 -> cleaned
            3 -> buildString(6) {
                cleaned.forEach { ch ->
                    append(ch)
                    append(ch)
                }
            }
            else -> return null
        }
        if (!expanded.all { it in '0'..'9' || it in 'A'..'F' }) return null
        val rgb = expanded.toLongOrNull(16) ?: return null
        return Color((0xFF000000L or rgb).toInt())
    }

    fun contrastForegroundFor(background: Color): Color =
        if (background.luminance() > 0.50f) Color(0xFF0F172A) else Color.White
}

private enum class CustomColorPickerMode {
    SPECTRUM,
    RGB
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomCardColorPickerSheet(
    initialColor: Color,
    previewAccount: AccountEntity,
    language: AppLanguage,
    strings: AppStrings,
    onApplyColor: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialHsv = remember(initialColor) { CardColorMath.colorToHsv(initialColor) }
    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv.hue) }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv.saturation) }
    var brightness by remember(initialColor) { mutableFloatStateOf(initialHsv.value) }

    val activeColor = CardColorMath.hsvToColor(hue, saturation, brightness)
    var hexInput by remember(initialColor) { mutableStateOf(CardColorMath.toHexString(initialColor)) }
    var isHexInvalid by remember(initialColor) { mutableStateOf(false) }
    var pickerMode by remember { mutableStateOf(CustomColorPickerMode.SPECTRUM) }

    fun syncFromHsv(newHue: Float, newSat: Float, newVal: Float) {
        hue = newHue.coerceIn(0f, 360f)
        saturation = newSat.coerceIn(0f, 1f)
        brightness = newVal.coerceIn(0f, 1f)
        hexInput = CardColorMath.toHexString(CardColorMath.hsvToColor(hue, saturation, brightness))
        isHexInvalid = false
    }

    fun syncFromRgb(r: Int, g: Int, b: Int) {
        val color = Color(
            red = r.coerceIn(0, 255),
            green = g.coerceIn(0, 255),
            blue = b.coerceIn(0, 255)
        )
        val hsv = CardColorMath.colorToHsv(color)
        hue = hsv.hue
        saturation = hsv.saturation
        brightness = hsv.value
        hexInput = CardColorMath.toHexString(color)
        isHexInvalid = false
    }

    val livePreviewAccount = previewAccount.copy(
        colorArgb = activeColor.toArgb().toLong() and 0xFFFFFFFFL
    )
    val activeHexFormatted = CardColorMath.toHexString(activeColor)
    val redInt = (activeColor.red * 255f).roundToInt().coerceIn(0, 255)
    val greenInt = (activeColor.green * 255f).roundToInt().coerceIn(0, 255)
    val blueInt = (activeColor.blue * 255f).roundToInt().coerceIn(0, 255)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (crystal.isDark) Color(0xFF0E1726) else Color(0xFFF6FAFF),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("custom_color_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                MaterialTheme.colorScheme.primary.copy(
                                    alpha = if (crystal.isDark) 0.22f else 0.14f
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "কাস্টম কার্ডের রঙ"
                            } else {
                                "Custom Card Color"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "পছন্দমতো রঙ বেছে নিন বা HEX কোড দিন"
                            } else {
                                "Pick any color across the spectrum or enter HEX"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_color_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.close,
                        tint = crystal.mutedText
                    )
                }
            }

            // Live Real-Time Card Preview at top
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (language == AppLanguage.BN) {
                        "রিয়েল-টাইম কার্ড প্রিভিউ"
                    } else {
                        "Real-Time Card Preview"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("custom_color_preview_heading")
                )
                Surface(
                    shape = CircleShape,
                    color = if (crystal.isDark) Color(0xFF161F31) else crystal.glassSurfaceElevated,
                    border = BorderStroke(1.dp, crystal.glassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(activeColor)
                                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                        )
                        Text(
                            text = activeHexFormatted,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("custom_color_active_hex_badge")
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AccountVisualCard(
                    account = livePreviewAccount,
                    language = language,
                    strings = strings,
                    compact = true,
                    modifier = Modifier
                        .widthIn(max = StandardCardMetrics.MAX_COMPACT_CARD_WIDTH)
                        .fillMaxWidth()
                        .testTag("custom_color_live_card_preview")
                )
            }

            // Compact Mode Toggle: 2D Spectrum vs RGB Fine-Tune Sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PickerModeChip(
                    selected = pickerMode == CustomColorPickerMode.SPECTRUM,
                    label = if (language == AppLanguage.BN) "স্পেকট্রাম প্যালেট" else "Spectrum",
                    icon = Icons.Filled.Palette,
                    onClick = { pickerMode = CustomColorPickerMode.SPECTRUM },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_color_mode_spectrum")
                )
                PickerModeChip(
                    selected = pickerMode == CustomColorPickerMode.RGB,
                    label = if (language == AppLanguage.BN) "RGB স্লাইডার" else "RGB Sliders",
                    icon = Icons.Filled.Tune,
                    onClick = { pickerMode = CustomColorPickerMode.RGB },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_color_mode_rgb")
                )
            }

            if (pickerMode == CustomColorPickerMode.SPECTRUM) {
                // 1. 2D Saturation / Brightness Gradient Box
                SaturationBrightnessPanel(
                    hue = hue,
                    saturation = saturation,
                    brightness = brightness,
                    activeColor = activeColor,
                    onSaturationBrightnessChange = { newSat, newVal ->
                        syncFromHsv(hue, newSat, newVal)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .testTag("custom_color_sv_box")
                )

                // 2. Full-Spectrum Hue Slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) "রঙের শেড (Hue)" else "Hue Spectrum",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = crystal.mutedText
                        )
                        Text(
                            text = "${hue.roundToInt()}°",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = crystal.mutedText
                        )
                    }
                    HueSpectrumBar(
                        hue = hue,
                        onHueChange = { newHue ->
                            syncFromHsv(newHue, saturation, brightness)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("custom_color_hue_slider")
                    )
                }
            } else {
                // RGB Fine-Tune Sliders Panel
                Surface(
                    color = if (crystal.isDark) Color(0xFF141D2E) else crystal.glassSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, crystal.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_color_rgb_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RgbChannelSliderRow(
                            label = if (language == AppLanguage.BN) "লাল (R)" else "Red (R)",
                            value = redInt,
                            accentColor = Color(0xFFEF4444),
                            onValueChange = { syncFromRgb(it, greenInt, blueInt) },
                            sliderTestTag = "custom_color_rgb_r_slider"
                        )
                        RgbChannelSliderRow(
                            label = if (language == AppLanguage.BN) "সবুজ (G)" else "Green (G)",
                            value = greenInt,
                            accentColor = Color(0xFF22C55E),
                            onValueChange = { syncFromRgb(redInt, it, blueInt) },
                            sliderTestTag = "custom_color_rgb_g_slider"
                        )
                        RgbChannelSliderRow(
                            label = if (language == AppLanguage.BN) "নীল (B)" else "Blue (B)",
                            value = blueInt,
                            accentColor = Color(0xFF3B82F6),
                            onValueChange = { syncFromRgb(redInt, greenInt, it) },
                            sliderTestTag = "custom_color_rgb_b_slider"
                        )
                    }
                }
            }

            // 3. HEX Input Field with Instant Validation & Live Swatch
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                Brush.linearGradient(buildCustomCardGradient(activeColor))
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (crystal.isDark) Color.White.copy(alpha = 0.28f) else crystal.glassBorder,
                                shape = RoundedCornerShape(15.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = CardColorMath.contrastForegroundFor(activeColor),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val filtered = raw
                                .uppercase(Locale.US)
                                .filter { ch -> ch == '#' || ch in '0'..'9' || ch in 'A'..'F' }
                                .take(7)
                            hexInput = filtered
                            val parsed = CardColorMath.parseHexColorOrNull(filtered)
                            if (parsed != null) {
                                val hsv = CardColorMath.colorToHsv(parsed)
                                hue = hsv.hue
                                saturation = hsv.saturation
                                brightness = hsv.value
                                isHexInvalid = false
                            } else {
                                isHexInvalid = true
                            }
                        },
                        label = {
                            Text(
                                text = if (language == AppLanguage.BN) {
                                    "HEX রঙের কোড"
                                } else {
                                    "HEX Color Code"
                                }
                            )
                        },
                        placeholder = { Text("#1E40AF") },
                        isError = isHexInvalid,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = if (crystal.isDark) Color.White.copy(alpha = 0.22f) else crystal.glassBorder,
                            focusedContainerColor = if (crystal.isDark) Color(0xFF141D2E) else crystal.glassSurfaceElevated,
                            unfocusedContainerColor = if (crystal.isDark) Color(0xFF141D2E) else crystal.glassSurfaceElevated
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_color_hex_input")
                    )
                }

                if (isHexInvalid) {
                    Text(
                        text = if (language == AppLanguage.BN) {
                            "সঠিক ৬-অক্ষরের HEX কোড দিন (যেমন: #1E40AF)"
                        } else {
                            "Enter a valid HEX code (e.g., #1E40AF)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.liabilityRed,
                        modifier = Modifier
                            .padding(start = 66.dp)
                            .testTag("custom_color_hex_error")
                    )
                }
            }

            // 4. Cancel & Apply Color ("নিশ্চিত করুন") Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, crystal.glassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("custom_color_cancel_button")
                ) {
                    Text(
                        text = strings.cancel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onApplyColor(activeColor)
                    },
                    enabled = !isHexInvalid,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1.45f)
                        .heightIn(min = 50.dp)
                        .testTag("custom_color_apply_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (language == AppLanguage.BN) "নিশ্চিত করুন" else "Apply Color",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerModeChip(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            primary.copy(alpha = if (crystal.isDark) 0.24f else 0.14f)
        } else {
            if (crystal.isDark) Color(0xFF141D2E) else crystal.glassSurfaceElevated
        },
        border = BorderStroke(
            width = if (selected) 1.25.dp else 1.dp,
            color = if (selected) primary else crystal.glassBorder
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) primary else crystal.mutedText,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Hardware-accelerated 2D Saturation (X) / Brightness (Y) selector panel.
 * Consumes pointer events immediately to prevent parent sheet or scroll interception while dragging.
 */
@Composable
private fun SaturationBrightnessPanel(
    hue: Float,
    saturation: Float,
    brightness: Float,
    activeColor: Color,
    onSaturationBrightnessChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val latestOnChange by rememberUpdatedState(onSaturationBrightnessChange)
    val pureHueColor = CardColorMath.hsvToColor(hue, 1f, 1f)
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .border(
                width = 1.2.dp,
                color = if (crystal.isDark) Color.White.copy(alpha = 0.20f) else crystal.glassBorder,
                shape = shape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    latestOnChange(
                        (down.position.x / w).coerceIn(0f, 1f),
                        (1f - (down.position.y / h)).coerceIn(0f, 1f)
                    )
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        change.consume()
                        latestOnChange(
                            (change.position.x / w).coerceIn(0f, 1f),
                            (1f - (change.position.y / h)).coerceIn(0f, 1f)
                        )
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Horizontal: White -> Pure Hue
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, pureHueColor)
                )
            )
            // Vertical: Transparent -> Black
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black)
                )
            )

            // Crisp Selector Thumb
            val thumbX = (saturation * size.width).coerceIn(0f, size.width)
            val thumbY = ((1f - brightness) * size.height).coerceIn(0f, size.height)
            val center = Offset(thumbX, thumbY)

            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = 14.dp.toPx(),
                center = center
            )
            drawCircle(
                color = activeColor,
                radius = 10.dp.toPx(),
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = 11.dp.toPx(),
                center = center,
                style = Stroke(width = 2.6.dp.toPx())
            )
        }
    }
}

/**
 * Full 360-degree rainbow hue slider with accessible 48dp touch height and zero-lag drag tracking.
 */
@Composable
private fun HueSpectrumBar(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val spectrumColors = remember { CardColorMath.rainbowSpectrumColors }
    val latestOnHueChange by rememberUpdatedState(onHueChange)
    val activeHueColor = CardColorMath.hsvToColor(hue, 1f, 1f)

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val horizontalPad = 12.dp.toPx()
                    val usableWidth = (size.width.toFloat() - horizontalPad * 2f).coerceAtLeast(1f)
                    latestOnHueChange((((down.position.x - horizontalPad) / usableWidth).coerceIn(0f, 1f)) * 360f)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        change.consume()
                        latestOnHueChange((((change.position.x - horizontalPad) / usableWidth).coerceIn(0f, 1f)) * 360f)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackHeight = 20.dp.toPx()
            val trackTop = (size.height - trackHeight) / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            val horizontalPad = 12.dp.toPx()
            val usableWidth = (size.width - horizontalPad * 2f).coerceAtLeast(1f)

            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = spectrumColors,
                    startX = horizontalPad,
                    endX = size.width - horizontalPad
                ),
                topLeft = Offset(horizontalPad, trackTop),
                size = androidx.compose.ui.geometry.Size(usableWidth, trackHeight),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.25f),
                topLeft = Offset(horizontalPad, trackTop),
                size = androidx.compose.ui.geometry.Size(usableWidth, trackHeight),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx())
            )

            val thumbX = horizontalPad + ((hue.coerceIn(0f, 360f) / 360f) * usableWidth)
            val center = Offset(thumbX, size.height / 2f)

            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = 15.dp.toPx(),
                center = center
            )
            drawCircle(
                color = activeHueColor,
                radius = 11.5.dp.toPx(),
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = 12.5.dp.toPx(),
                center = center,
                style = Stroke(width = 2.6.dp.toPx())
            )
        }
    }
}

@Composable
private fun RgbChannelSliderRow(
    label: String,
    value: Int,
    accentColor: Color,
    onValueChange: (Int) -> Unit,
    sliderTestTag: String
) {
    val crystal = LocalCrystalColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = if (crystal.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTestTag)
        )
    }
}

/**
 * Reusable Spectrum + RGB + HEX custom color picker sheet shared by
 * Category Editor ("ক্যাটাগরি সম্পাদনা") and Theme Customization ("থিম"),
 * aligned with Account/Card color customization and automatic WCAG contrast calculation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomAccentColorPickerSheet(
    initialColor: Color,
    title: String,
    subtitle: String,
    language: AppLanguage,
    strings: AppStrings,
    onApplyColor: (Color) -> Unit,
    onDismiss: () -> Unit,
    sheetTestTag: String = "custom_accent_color_picker_sheet",
    previewContent: @Composable (Color) -> Unit
) {
    val crystal = LocalCrystalColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialHsv = remember(initialColor) { CardColorMath.colorToHsv(initialColor) }
    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv.hue) }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv.saturation) }
    var brightness by remember(initialColor) { mutableFloatStateOf(initialHsv.value) }
    var hexInput by remember(initialColor) { mutableStateOf(CardColorMath.colorToHex(initialColor)) }
    var isHexInvalid by remember { mutableStateOf(false) }
    var pickerMode by remember { mutableStateOf(CustomColorPickerMode.SPECTRUM) }

    val activeColor = remember(hue, saturation, brightness) {
        CardColorMath.hsvToColor(hue, saturation, brightness)
    }
    val activeHexFormatted = remember(activeColor) { CardColorMath.colorToHex(activeColor) }
    val redInt = remember(activeColor) { (activeColor.red * 255f).roundToInt().coerceIn(0, 255) }
    val greenInt = remember(activeColor) { (activeColor.green * 255f).roundToInt().coerceIn(0, 255) }
    val blueInt = remember(activeColor) { (activeColor.blue * 255f).roundToInt().coerceIn(0, 255) }

    fun syncFromHsv(newHue: Float, newSat: Float, newVal: Float) {
        hue = newHue.coerceIn(0f, 360f)
        saturation = newSat.coerceIn(0f, 1f)
        brightness = newVal.coerceIn(0f, 1f)
        hexInput = CardColorMath.colorToHex(CardColorMath.hsvToColor(hue, saturation, brightness))
        isHexInvalid = false
    }

    fun syncFromRgb(r: Int, g: Int, b: Int) {
        val c = Color(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        val hsv = CardColorMath.colorToHsv(c)
        hue = hsv.hue
        saturation = hsv.saturation
        brightness = hsv.value
        hexInput = CardColorMath.colorToHex(c)
        isHexInvalid = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (crystal.isDark) Color(0xFF0D1320) else crystal.glassSurfaceElevated,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag(sheetTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(activeColor.copy(alpha = if (crystal.isDark) 0.24f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = com.example.ui.theme.ThemeContrastEngine.ensureReadableAccent(
                                activeColor,
                                MaterialTheme.colorScheme.surface,
                                minRatio = 3.2
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("custom_accent_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.close,
                        tint = crystal.mutedText
                    )
                }
            }

            // Live Preview Header + Auto-Contrast & HEX pills
            val contrastOnActive = remember(activeColor) {
                val onColor = com.example.ui.theme.ThemeContrastEngine.bestOnColor(activeColor)
                com.example.ui.theme.ThemeContrastEngine.contrastRatio(onColor, activeColor)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (language == AppLanguage.BN) "লাইভ প্রিভিউ" else "Live Preview",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = CircleShape,
                        color = activeColor.copy(alpha = if (crystal.isDark) 0.22f else 0.12f),
                        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "অটো-কনট্রাস্ট • ${String.format(Locale.US, "%.1f", contrastOnActive)}:1"
                            } else {
                                "Auto-Contrast • ${String.format(Locale.US, "%.1f", contrastOnActive)}:1"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            ),
                            color = com.example.ui.theme.ThemeContrastEngine.ensureReadableAccent(
                                activeColor,
                                MaterialTheme.colorScheme.surface,
                                minRatio = 4.5
                            ),
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("custom_accent_contrast_badge")
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (crystal.isDark) Color(0xFF161F31) else crystal.glassSurfaceElevated,
                    border = BorderStroke(1.dp, crystal.glassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(activeColor)
                                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                        )
                        Text(
                            text = activeHexFormatted,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("custom_accent_hex_badge")
                        )
                    }
                }
            }

            previewContent(activeColor)

            // Synced Card Color Quick Swatches Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.example.data.model.CardColorCatalog.swatches.forEach { cardSwatch ->
                    val isMatched = CardColorMath.toHexString(cardSwatch) == activeHexFormatted
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(cardSwatch)
                            .border(
                                width = if (isMatched) 2.5.dp else 1.dp,
                                color = if (isMatched) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.45f),
                                shape = CircleShape
                            )
                            .clickable {
                                val hsv = CardColorMath.colorToHsv(cardSwatch)
                                syncFromHsv(hsv.hue, hsv.saturation, hsv.value)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isMatched) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = com.example.ui.theme.ThemeContrastEngine.bestOnColor(cardSwatch),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Spectrum vs RGB Mode Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PickerModeChip(
                    selected = pickerMode == CustomColorPickerMode.SPECTRUM,
                    label = if (language == AppLanguage.BN) "স্পেকট্রাম প্যালেট" else "Spectrum",
                    icon = Icons.Filled.Palette,
                    onClick = { pickerMode = CustomColorPickerMode.SPECTRUM },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_accent_mode_spectrum")
                )
                PickerModeChip(
                    selected = pickerMode == CustomColorPickerMode.RGB,
                    label = if (language == AppLanguage.BN) "RGB স্লাইডার" else "RGB Sliders",
                    icon = Icons.Filled.Tune,
                    onClick = { pickerMode = CustomColorPickerMode.RGB },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_accent_mode_rgb")
                )
            }

            if (pickerMode == CustomColorPickerMode.SPECTRUM) {
                SaturationBrightnessPanel(
                    hue = hue,
                    saturation = saturation,
                    brightness = brightness,
                    activeColor = activeColor,
                    onSaturationBrightnessChange = { newSat, newVal ->
                        syncFromHsv(hue, newSat, newVal)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .testTag("custom_accent_sv_box")
                )

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) "রঙের শেড (Hue)" else "Hue Spectrum",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = crystal.mutedText
                        )
                        Text(
                            text = "${hue.roundToInt()}°",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = crystal.mutedText
                        )
                    }
                    HueSpectrumBar(
                        hue = hue,
                        onHueChange = { newHue ->
                            syncFromHsv(newHue, saturation, brightness)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("custom_accent_hue_slider")
                    )
                }
            } else {
                Surface(
                    color = if (crystal.isDark) Color(0xFF141D2E) else crystal.glassSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, crystal.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_accent_rgb_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RgbChannelSliderRow(
                            label = if (language == AppLanguage.BN) "লাল (R)" else "Red (R)",
                            value = redInt,
                            accentColor = Color(0xFFEF4444),
                            onValueChange = { syncFromRgb(it, greenInt, blueInt) },
                            sliderTestTag = "custom_accent_rgb_r_slider"
                        )
                        RgbChannelSliderRow(
                            label = if (language == AppLanguage.BN) "সবুজ (G)" else "Green (G)",
                            value = greenInt,
                            accentColor = Color(0xFF22C55E),
                            onValueChange = { syncFromRgb(redInt, it, blueInt) },
                            sliderTestTag = "custom_accent_rgb_g_slider"
                        )
                        RgbChannelSliderRow(
                            label = if (language == AppLanguage.BN) "নীল (B)" else "Blue (B)",
                            value = blueInt,
                            accentColor = Color(0xFF3B82F6),
                            onValueChange = { syncFromRgb(redInt, greenInt, it) },
                            sliderTestTag = "custom_accent_rgb_b_slider"
                        )
                    }
                }
            }

            // HEX Input Field
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(activeColor)
                            .border(
                                width = 1.5.dp,
                                color = if (crystal.isDark) Color.White.copy(alpha = 0.28f) else crystal.glassBorder,
                                shape = RoundedCornerShape(15.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = com.example.ui.theme.ThemeContrastEngine.bestOnColor(activeColor),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val filtered = raw
                                .uppercase(Locale.US)
                                .filter { ch -> ch == '#' || ch in '0'..'9' || ch in 'A'..'F' }
                                .take(7)
                            hexInput = filtered
                            val parsed = CardColorMath.parseHexColorOrNull(filtered)
                            if (parsed != null) {
                                val hsv = CardColorMath.colorToHsv(parsed)
                                hue = hsv.hue
                                saturation = hsv.saturation
                                brightness = hsv.value
                                isHexInvalid = false
                            } else {
                                isHexInvalid = true
                            }
                        },
                        label = {
                            Text(
                                text = if (language == AppLanguage.BN) "HEX রঙের কোড" else "HEX Color Code"
                            )
                        },
                        placeholder = { Text("#0F766E") },
                        isError = isHexInvalid,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_accent_hex_input")
                    )
                }

                if (isHexInvalid) {
                    Text(
                        text = if (language == AppLanguage.BN) {
                            "সঠিক ৬-অক্ষরের HEX কোড দিন (যেমন: #0F766E)"
                        } else {
                            "Enter a valid HEX code (e.g., #0F766E)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.liabilityRed,
                        modifier = Modifier.padding(start = 66.dp)
                    )
                }
            }

            // Action Buttons
            val applyContentColor = com.example.ui.theme.ThemeContrastEngine.bestOnColor(activeColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, crystal.glassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("custom_accent_cancel_button")
                ) {
                    Text(
                        text = strings.cancel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onApplyColor(activeColor)
                    },
                    enabled = !isHexInvalid,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeColor,
                        contentColor = applyContentColor
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 50.dp)
                        .testTag("custom_accent_apply_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (language == AppLanguage.BN) "রঙ প্রয়োগ করুন" else "Apply Color",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

