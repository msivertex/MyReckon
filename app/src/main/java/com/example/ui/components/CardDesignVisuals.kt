package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppCurrency
import com.example.data.model.CardPatternTheme
import com.example.localization.AppLanguage
import com.example.ui.theme.LocalCrystalColors

/**
 * Country Flag badge rendered in the top-right corner of cards
 * (e.g., 🇧🇩, 🇰🇼, 🇺🇸) — flag only, sized one step larger for crisp instant recognition.
 */
@Composable
fun CardCurrencyFlagPill(
    currency: AppCurrency,
    isLightSurface: Boolean,
    modifier: Modifier = Modifier
) {
    val pillBg = if (isLightSurface) {
        Color.Black.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.24f)
    }
    val pillBorder = if (isLightSurface) {
        Color.Black.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.24f)
    }

    Surface(
        color = pillBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.8.dp, pillBorder),
        modifier = modifier.testTag("card_currency_flag_pill")
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = currency.flag,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 16.sp,
                    lineHeight = 18.sp
                ),
                maxLines = 1
            )
        }
    }
}

/**
 * Mid-left MFS account type badge (Personal, Agent, Merchant, Savings / DPS, Islamic)
 * occupying the exact same horizontal position as the EMV chip on bank cards.
 */
@Composable
fun MfsSubtypeCardBadge(
    label: String,
    isLightSurface: Boolean,
    modifier: Modifier = Modifier
) {
    val badgeBg = if (isLightSurface) {
        Color.Black.copy(alpha = 0.10f)
    } else {
        Color.White.copy(alpha = 0.18f)
    }
    val badgeBorder = if (isLightSurface) {
        Color.Black.copy(alpha = 0.20f)
    } else {
        Color.White.copy(alpha = 0.34f)
    }
    val fg = if (isLightSurface) Color(0xFF0F172A) else Color.White

    Surface(
        color = badgeBg,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(0.9.dp, badgeBorder),
        modifier = modifier.testTag("mfs_subtype_card_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Canvas(modifier = Modifier.size(6.dp)) {
                drawCircle(color = fg.copy(alpha = 0.90f))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                    fontSize = 11.sp
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean arrow selector row ("Card Pattern") for the Add/Edit Account Wizard, matching
 * Bank Country / Region, Select Bank, and Card Color. Displays the currently selected
 * pattern's serial number + name and live dynamic preview thumbnail, and opens a bottom
 * picker sheet listing all 15 serialized patterns (01–15) rendered dynamically over the
 * active [baseCardColor].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WizardCardPatternSelectorSection(
    selectedPattern: CardPatternTheme,
    baseCardColor: Color,
    language: AppLanguage,
    onSelectPattern: (CardPatternTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla
    val previewGradient = remember(baseCardColor) { buildCustomCardGradient(baseCardColor) }
    val isLightSurface = baseCardColor.luminance() > 0.52f
    var showPatternPickerSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wizard_card_pattern_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (isBn) "কার্ড প্যাটার্ন (Card Pattern)" else "Card Pattern",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("wizard_card_pattern_heading")
            )
        }

        Surface(
            color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, crystal.glassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showPatternPickerSheet = true }
                .testTag("wizard_card_pattern_selector_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PatternPreviewThumbnail(
                        pattern = selectedPattern,
                        previewGradient = previewGradient,
                        baseCardColor = baseCardColor,
                        isLightSurface = isLightSurface,
                        modifier = Modifier
                            .width(52.dp)
                            .height(34.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedPattern.numberedLabel(language),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("wizard_card_pattern_selected_label")
                        )
                        Text(
                            text = if (isBn) {
                                "ট্যাপ করে ১৫টি কার্ড প্যাটার্ন থেকে নির্বাচন করুন"
                            } else {
                                "Tap to choose from 15 card patterns"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (isBn) "কার্ড প্যাটার্ন বাছাই করুন" else "Choose card pattern",
                    tint = crystal.mutedText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }

    if (showPatternPickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPatternPickerSheet = false },
            sheetState = sheetState,
            containerColor = if (crystal.isDark) Color(0xFF0F1524) else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier.testTag("wizard_card_pattern_picker_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "কার্ড প্যাটার্ন (Card Pattern)" else "Card Pattern",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isBn) {
                                "১৫টি প্যাটার্ন • আপনার নির্বাচিত রঙের সাথে মানানসই"
                            } else {
                                "15 serialized patterns • adapts to your active card color"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText
                        )
                    }
                    IconButton(
                        onClick = { showPatternPickerSheet = false },
                        modifier = Modifier.testTag("wizard_card_pattern_picker_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = if (isBn) "বন্ধ করুন" else "Close",
                            tint = crystal.mutedText
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .testTag("wizard_card_pattern_picker_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = CardPatternTheme.entries,
                        key = { it.id }
                    ) { pattern ->
                        val isSelected = selectedPattern == pattern
                        val borderColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            crystal.glassBorder
                        }
                        Surface(
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.18f else 0.10f)
                            } else if (crystal.isDark) {
                                Color(0xFF161C2B)
                            } else {
                                crystal.glassSurfaceElevated
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(if (isSelected) 1.6.dp else 1.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onSelectPattern(pattern)
                                    showPatternPickerSheet = false
                                }
                                .testTag("wizard_card_pattern_${pattern.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PatternPreviewThumbnail(
                                    pattern = pattern,
                                    previewGradient = previewGradient,
                                    baseCardColor = baseCardColor,
                                    isLightSurface = isLightSurface,
                                    modifier = Modifier
                                        .width(74.dp)
                                        .height(46.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = pattern.numberedLabel(language),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = pattern.subtitle(language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = if (isBn) "নির্বাচিত" else "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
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
}

@Composable
private fun PatternPreviewThumbnail(
    pattern: CardPatternTheme,
    previewGradient: List<Color>,
    baseCardColor: Color,
    isLightSurface: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    colors = previewGradient,
                    start = Offset(0f, 0f),
                    end = Offset(260f, 160f)
                )
            )
            .border(
                width = 0.85.dp,
                color = if (isLightSurface) {
                    Color.Black.copy(alpha = 0.16f)
                } else {
                    Color.White.copy(alpha = 0.30f)
                },
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        CardPatternOverlay(
            pattern = pattern,
            isLightSurface = isLightSurface,
            baseCardColor = baseCardColor,
            modifier = Modifier.fillMaxSize()
        )
    }
}
