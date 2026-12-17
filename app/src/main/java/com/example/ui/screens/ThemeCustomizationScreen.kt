package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.LocalRuntimeEnvironment
import com.example.data.local.UserPrefs
import com.example.data.model.AppColourTheme
import com.example.data.model.AppThemeMode
import com.example.data.model.CardColorCatalog
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.CardColorMath
import com.example.ui.components.CrystalCard
import com.example.ui.components.CustomAccentColorPickerSheet
import com.example.ui.theme.AmarHisabTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import com.example.ui.theme.ThemeContrastEngine

@Composable
fun ThemeCustomizationScreen(
    prefs: UserPrefs,
    strings: AppStrings,
    onBack: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectColourTheme: (AppColourTheme) -> Unit,
    onSelectCustomThemeColor: (Long) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val crystal = LocalCrystalColors.current
    val runtimeEnv = LocalRuntimeEnvironment.current
    val lang = prefs.language
    val systemDark = isSystemInDarkTheme()
    val previewDark = when (prefs.themeMode) {
        AppThemeMode.AUTO -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    var showCustomThemeSheet by remember { mutableStateOf(false) }
    val customSeedColor = remember(prefs.customThemeColorArgb) {
        Color(prefs.customThemeColorArgb or 0xFF000000L)
    }
    val customSeedPalette = remember(customSeedColor) {
        ThemeContrastEngine.derivePaletteFromSeed(customSeedColor)
    }
    val activePreviewGradient = remember(prefs.colourTheme, customSeedPalette) {
        if (prefs.colourTheme == AppColourTheme.CUSTOM) {
            customSeedPalette.previewGradient
        } else {
            prefs.colourTheme.previewGradient
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("theme_customization_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .testTag("theme_customization_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("theme_back_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = crystal.glassSurfaceElevated,
                            border = BorderStroke(1.dp, crystal.glassBorder),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.close,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.themeSettings.themeScreenTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Live Mini Preview Card
            item {
                CrystalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_live_preview_card"),
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = strings.themeSettings.livePreviewLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = runtimeEnv.environmentBadgeText(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = crystal.mutedText,
                                modifier = Modifier.testTag("theme_preview_runtime_badge")
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.20f else 0.12f),
                            shape = CircleShape,
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "${prefs.colourTheme.label(lang)} · ${prefs.themeMode.label(lang)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Isolated Live Theme Preview Surface
                    AmarHisabTheme(
                        darkTheme = previewDark,
                        colourTheme = prefs.colourTheme,
                        customThemeColorArgb = prefs.customThemeColorArgb,
                        isBangla = lang == AppLanguage.BN
                    ) {
                        val previewCrystal = LocalCrystalColors.current
                        val previewShape = RoundedCornerShape(18.dp)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(6.dp, previewShape)
                                .clip(previewShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            previewCrystal.canvasTop,
                                            previewCrystal.canvasMid,
                                            previewCrystal.canvasBottom
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    color = previewCrystal.glassBorder,
                                    shape = previewShape
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Mini Total Balance Card
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (previewDark) Color(0xFF161C2B) else Color.White.copy(alpha = 0.88f),
                                border = BorderStroke(
                                    1.dp,
                                    if (previewDark) Color.White.copy(alpha = 0.14f) else Color.White
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = strings.themeSettings.previewBalanceLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = previewCrystal.mutedText
                                        )
                                        Text(
                                            text = BdtFormatter.format(104000.0, lang),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    val pillMidColor = activePreviewGradient.getOrElse(1) { MaterialTheme.colorScheme.primary }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(activePreviewGradient)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = prefs.colourTheme.label(lang),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            ),
                                            color = ThemeContrastEngine.bestOnColor(pillMidColor)
                                        )
                                    }
                                }
                            }

                            // Mini Budget Progress Bar Card
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (previewDark) Color(0xFF111622) else Color.White.copy(alpha = 0.78f),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (previewDark) Color.White.copy(alpha = 0.12f) else previewCrystal.glassBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = strings.themeSettings.previewBudgetLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = BdtFormatter.formatPercent(64, lang),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.64f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(
                                                            MaterialTheme.colorScheme.primary,
                                                            MaterialTheme.colorScheme.secondary
                                                        )
                                                    )
                                                )
                                        )
                                    }
                                }
                            }

                            val navItems = listOf(
                                Triple(Icons.Filled.Home, strings.navHome, true),
                                Triple(Icons.Filled.ReceiptLong, strings.navActivity, false),
                                Triple(Icons.Filled.EventNote, strings.navPlan, false),
                                Triple(Icons.Filled.Analytics, strings.navInsights, false)
                            )
                            if (runtimeEnv.layoutSpec.useNavigationRail) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = previewCrystal.navBarBackground,
                                    border = BorderStroke(0.8.dp, previewCrystal.glassBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("theme_preview_wide_nav")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            navItems.forEach { (icon, label, selected) ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                            else Color.Transparent
                                                        )
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = null,
                                                        tint = if (selected) MaterialTheme.colorScheme.primary else previewCrystal.mutedText,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (selected) MaterialTheme.colorScheme.primary else previewCrystal.mutedText,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${runtimeEnv.layoutSpec.gridColumns}x",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = previewCrystal.navBarBackground,
                                    border = BorderStroke(0.8.dp, previewCrystal.glassBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("theme_preview_compact_nav")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceAround,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        navItems.forEach { (icon, label, selected) ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                        else Color.Transparent
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = null,
                                                    tint = if (selected) MaterialTheme.colorScheme.primary else previewCrystal.mutedText,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 9.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) MaterialTheme.colorScheme.primary else previewCrystal.mutedText,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mode Selection (Auto / Light / Dark)
            item {
                CrystalCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = strings.themeSettings.appearanceModeLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = prefs.themeMode == mode
                            val icon = when (mode) {
                                AppThemeMode.AUTO -> Icons.Filled.BrightnessAuto
                                AppThemeMode.LIGHT -> Icons.Filled.LightMode
                                AppThemeMode.DARK -> Icons.Filled.DarkMode
                            }
                            Surface(
                                onClick = { onSelectThemeMode(mode) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                                } else if (crystal.isDark) {
                                    Color(0xFF161C2B)
                                } else {
                                    crystal.glassSurfaceElevated
                                },
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else crystal.glassBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 68.dp)
                                    .testTag("theme_mode_${mode.name}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = mode.label(lang),
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = mode.label(lang),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Manual Custom Theme & Synced Card Color Studio Card
            item {
                val isCustomSelected = prefs.colourTheme == AppColourTheme.CUSTOM
                val activeHex = remember(customSeedColor) { CardColorMath.colorToHex(customSeedColor) }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isCustomSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.18f else 0.10f)
                    } else if (crystal.isDark) {
                        Color(0xFF161C2B)
                    } else {
                        crystal.glassSurfaceElevated
                    },
                    border = BorderStroke(
                        width = if (isCustomSelected) 2.dp else 1.dp,
                        color = if (isCustomSelected) MaterialTheme.colorScheme.primary else crystal.glassBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("colour_theme_CUSTOM")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(customSeedPalette.previewGradient))
                                    .border(1.8.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                                    .clickable { showCustomThemeSheet = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Palette,
                                    contentDescription = null,
                                    tint = ThemeContrastEngine.bestOnColor(customSeedColor),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (lang == AppLanguage.BN) "কাস্টম থিম ও রঙ" else "Custom Theme & Color",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isCustomSelected) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = strings.themeSettings.activeThemeBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = ThemeContrastEngine.bestOnColor(MaterialTheme.colorScheme.primary),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (lang == AppLanguage.BN) {
                                        "কার্ডের রঙ বা নিজের HEX কোড • স্বয়ংক্রিয় কনট্রাস্ট ($activeHex)"
                                    } else {
                                        "Card colors or custom HEX • Auto WCAG contrast ($activeHex)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = crystal.mutedText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Rainbow "+" Custom Picker Trigger
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showCustomThemeSheet = true }
                                    .testTag("custom_theme_picker_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (crystal.isDark) Color(0xFF1E293B) else Color(0xFFF8FAFC))
                                        .border(
                                            width = 2.2.dp,
                                            brush = Brush.sweepGradient(CardColorMath.rainbowSpectrumColors),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = if (lang == AppLanguage.BN) "কাস্টম রঙ বেছে নিন" else "Pick custom theme color",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Synced Card Colors Quick Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CardColorCatalog.swatches.forEachIndexed { idx, swatch ->
                                val swatchArgb = swatch.toArgb().toLong() and 0xFFFFFFFFL
                                val isSwatchActive = isCustomSelected &&
                                    ((prefs.customThemeColorArgb and 0xFFFFFFL) == (swatchArgb and 0xFFFFFFL))
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = if (isSwatchActive) 2.5.dp else 1.dp,
                                            color = if (isSwatchActive) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                Color.White.copy(alpha = 0.45f)
                                            },
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectCustomThemeColor(swatchArgb) }
                                        .testTag("custom_theme_card_swatch_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSwatchActive) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = ThemeContrastEngine.bestOnColor(swatch),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Colour Theme Section Header
            item {
                Text(
                    text = strings.themeSettings.colourThemeLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Built-In + Modern International Colour Theme Cards
            items(
                items = AppColourTheme.entries.filterNot { it == AppColourTheme.CUSTOM },
                key = { it.name }
            ) { theme ->
                val isSelected = prefs.colourTheme == theme
                Surface(
                    onClick = { onSelectColourTheme(theme) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.18f else 0.10f)
                    } else if (crystal.isDark) {
                        Color(0xFF161C2B)
                    } else {
                        crystal.glassSurfaceElevated
                    },
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else crystal.glassBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .testTag("colour_theme_${theme.name}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Visual Gradient Swatch
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(theme.previewGradient))
                                .border(1.5.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (theme.accentRedDot != null) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(theme.accentRedDot)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = theme.label(lang),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = strings.themeSettings.activeThemeBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = ThemeContrastEngine.bestOnColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = theme.subtitle(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = crystal.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = strings.themeSettings.activeThemeBadge,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .border(1.5.dp, crystal.mutedText.copy(alpha = 0.45f), CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomThemeSheet) {
        CustomAccentColorPickerSheet(
            initialColor = customSeedColor,
            title = if (lang == AppLanguage.BN) "কাস্টম থিম রঙ তৈরি করুন" else "Create Custom Theme",
            subtitle = if (lang == AppLanguage.BN) {
                "যেকোনো রঙ বা HEX দিন — লাইট ও ডার্ক কনট্রাস্ট স্বয়ংক্রিয়ভাবে মিলবে"
            } else {
                "Pick any color or HEX — Light & Dark contrast adjusts automatically"
            },
            language = lang,
            strings = strings,
            sheetTestTag = "custom_theme_color_picker_sheet",
            onApplyColor = { picked ->
                val opaqueArgb = (picked.toArgb().toLong() and 0xFFFFFFFFL) or 0xFF000000L
                onSelectCustomThemeColor(opaqueArgb)
                showCustomThemeSheet = false
            },
            onDismiss = { showCustomThemeSheet = false }
        ) { previewSeed ->
            val derived = ThemeContrastEngine.derivePaletteFromSeed(previewSeed)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Mini Light Mode Auto-Contrast Preview
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = derived.lightCanvasTint,
                    border = BorderStroke(1.dp, derived.lightPrimary.copy(alpha = 0.30f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BN) "লাইট মোড" else "Light Mode",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = derived.lightPrimary
                        )
                        Surface(
                            shape = CircleShape,
                            color = derived.lightPrimary
                        ) {
                            Text(
                                text = if (lang == AppLanguage.BN) "বাটন টেক্সট" else "Button Text",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ThemeContrastEngine.bestOnColor(derived.lightPrimary),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Mini Dark Mode Auto-Contrast Preview
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E1420),
                    border = BorderStroke(1.dp, derived.darkPrimary.copy(alpha = 0.36f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BN) "ডার্ক মোড" else "Dark Mode",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = derived.darkPrimary
                        )
                        Surface(
                            shape = CircleShape,
                            color = derived.darkPrimary
                        ) {
                            Text(
                                text = if (lang == AppLanguage.BN) "বাটন টেক্সট" else "Button Text",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ThemeContrastEngine.bestOnColor(derived.darkPrimary),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
