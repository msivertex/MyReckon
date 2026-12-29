package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEditorCatalog
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.components.CardColorMath
import com.example.ui.components.CustomAccentColorPickerSheet
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import com.example.ui.theme.ThemeContrastEngine

/**
 * Localized EN/BN strings (with clean English fallback for other supported languages)
 * shared by the Category Editor, Subcategory Editor, and transaction-entry add choice flow.
 */
object CategoryCreationCopy {
    fun newCategoryButton(language: AppLanguage): String =
        if (language.isBangla) "নতুন ক্যাটাগরি" else "New Category"

    fun newSubcategoryButton(language: AppLanguage): String =
        if (language.isBangla) "নতুন সাব-ক্যাটাগরি" else "New Subcategory"

    fun addChoiceDialogTitle(language: AppLanguage): String =
        if (language.isBangla) "কী যোগ করতে চান?" else "What would you like to add?"

    fun addChoiceDialogSubtitle(type: TransactionType, language: AppLanguage): String {
        val typeLabel = when (type) {
            TransactionType.INCOME -> if (language.isBangla) "আয়" else "Income"
            TransactionType.EXPENSE -> if (language.isBangla) "খরচ" else "Expense"
            TransactionType.TRANSFER -> if (language.isBangla) "ট্রান্সফার" else "Transfer"
        }
        return if (language.isBangla) {
            "$typeLabel এন্ট্রির জন্য নতুন ক্যাটাগরি বা সাব-ক্যাটাগরি তৈরি করুন"
        } else {
            "Create a new category or subcategory for $typeLabel"
        }
    }

    fun newCategoryOptionSubtitle(language: AppLanguage): String =
        if (language.isBangla) {
            "নাম, আইকন, রঙ ও সাব-ক্যাটাগরি সহ নতুন মূল ক্যাটাগরি"
        } else {
            "Full parent category with name, icon, colour & options"
        }

    fun newSubcategoryOptionSubtitle(language: AppLanguage): String =
        if (language.isBangla) {
            "একটি মূল ক্যাটাগরির অধীনে নতুন সাব-ক্যাটাগরি যোগ করুন"
        } else {
            "Add under a parent category with icon, colour & status"
        }

    fun duplicateCategoryError(language: AppLanguage): String =
        if (language.isBangla) {
            "এই ধরনে এই নামে একটি ক্যাটাগরি ইতিমধ্যেই আছে"
        } else {
            "A category with this name already exists"
        }

    fun duplicateSubcategoryError(language: AppLanguage): String =
        if (language.isBangla) {
            "এই ক্যাটাগরিতে এই নামে একটি সাব-ক্যাটাগরি ইতিমধ্যেই আছে"
        } else {
            "A subcategory with this name already exists in this category"
        }

    fun createSubcategoryTitle(language: AppLanguage): String =
        if (language.isBangla) "নতুন সাব-ক্যাটাগরি" else "New Subcategory"

    fun editSubcategoryTitle(language: AppLanguage): String =
        if (language.isBangla) "সাব-ক্যাটাগরি সম্পাদনা" else "Edit Subcategory"

    fun parentCategoryLabel(language: AppLanguage): String =
        if (language.isBangla) "মূল ক্যাটাগরি নির্বাচন করুন" else "Parent Category"

    fun parentCategoryRequiredError(language: AppLanguage): String =
        if (language.isBangla) "একটি মূল ক্যাটাগরি নির্বাচন করুন" else "Please select a parent category"

    fun subcategoryNameLabel(language: AppLanguage): String =
        if (language.isBangla) "সাব-ক্যাটাগরির নাম" else "Subcategory Name"

    fun subcategoryNamePlaceholder(language: AppLanguage): String =
        if (language.isBangla) "যেমন: সকালের নাস্তা, মেট্রোরেল, বোনাস" else "e.g. Breakfast, Metro Rail, Bonus"

    fun subcategoryNameRequiredError(language: AppLanguage): String =
        if (language.isBangla) "সাব-ক্যাটাগরির নাম লিখুন" else "Please enter a subcategory name"

    fun activeSubcategoryTitle(language: AppLanguage): String =
        if (language.isBangla) "সক্রিয় সাব-ক্যাটাগরি" else "Active Subcategory"

    fun activeSubcategorySubtitle(language: AppLanguage): String =
        if (language.isBangla) {
            "লেনদেন এন্ট্রির সাব-ক্যাটাগরি তালিকায় দেখান"
        } else {
            "Show in transaction entry subcategory picker"
        }

    fun saveSubcategoryBtn(language: AppLanguage): String =
        if (language.isBangla) "সাব-ক্যাটাগরি সংরক্ষণ করুন" else "Save Subcategory"

    fun deleteSubcategoryConfirmTitle(language: AppLanguage): String =
        if (language.isBangla) "সাব-ক্যাটাগরি মুছে ফেলবেন?" else "Delete Subcategory?"

    fun deleteSubcategoryConfirmMessage(language: AppLanguage): String =
        if (language.isBangla) {
            "এই সাব-ক্যাটাগরিটি মূল ক্যাটাগরি থেকে সরানো হবে। আগের লেনদেনের তথ্য অক্ষুণ্ণ থাকবে।"
        } else {
            "This subcategory will be removed from its parent category. Existing transactions stay intact."
        }
}

@Composable
internal fun CategoryEditorTopBar(
    title: String,
    closeDescription: String,
    onBack: () -> Unit,
    deleteDescription: String? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    val crystal = LocalCrystalColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp)
            .testTag("category_editor_top_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("category_editor_back_button")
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
                        contentDescription = closeDescription,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = HindSiliguriFamily
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (onDeleteClick != null && deleteDescription != null) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("category_editor_delete_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = crystal.liabilityRed.copy(alpha = if (crystal.isDark) 0.20f else 0.12f),
                    border = BorderStroke(
                        1.dp,
                        crystal.liabilityRed.copy(alpha = if (crystal.isDark) 0.42f else 0.28f)
                    ),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = deleteDescription,
                            tint = crystal.liabilityRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CategoryTypeSelectorCard(
    title: String,
    selectedType: TransactionType,
    tabIncome: String,
    tabExpense: String,
    tabTransfer: String,
    allowTypeSwitch: Boolean,
    cardBg: Color,
    cardBorder: Color,
    onSelectType: (TransactionType) -> Unit
) {
    val crystal = LocalCrystalColors.current
    EditorSectionCard(
        title = title,
        cardBg = cardBg,
        cardBorder = cardBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoryTypeChoicePill(
                label = "↓ $tabIncome",
                selected = selectedType == TransactionType.INCOME,
                enabled = allowTypeSwitch || selectedType == TransactionType.INCOME,
                activeColor = crystal.assetGreen,
                testTag = "editor_type_INCOME",
                modifier = Modifier.weight(1f),
                onClick = { if (allowTypeSwitch) onSelectType(TransactionType.INCOME) }
            )
            CategoryTypeChoicePill(
                label = "↑ $tabExpense",
                selected = selectedType == TransactionType.EXPENSE,
                enabled = allowTypeSwitch || selectedType == TransactionType.EXPENSE,
                activeColor = crystal.liabilityRed,
                testTag = "editor_type_EXPENSE",
                modifier = Modifier.weight(1f),
                onClick = { if (allowTypeSwitch) onSelectType(TransactionType.EXPENSE) }
            )
            CategoryTypeChoicePill(
                label = "⇄ $tabTransfer",
                selected = selectedType == TransactionType.TRANSFER,
                enabled = allowTypeSwitch || selectedType == TransactionType.TRANSFER,
                activeColor = MaterialTheme.colorScheme.primary,
                testTag = "editor_type_TRANSFER",
                modifier = Modifier.weight(1f),
                onClick = { if (allowTypeSwitch) onSelectType(TransactionType.TRANSFER) }
            )
        }
    }
}

@Composable
internal fun CategoryActiveToggleCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    selectedColor: Color,
    cardBorder: Color,
    onActiveChange: (Boolean) -> Unit
) {
    val crystal = LocalCrystalColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (crystal.isDark) Color.White.copy(alpha = 0.04f) else Color(0xFFF6F9FC),
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onActiveChange(!isActive) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = HindSiliguriFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = HindSiliguriFamily
                    ),
                    color = crystal.mutedText
                )
            }
            Switch(
                checked = isActive,
                onCheckedChange = onActiveChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ThemeContrastEngine.bestOnColor(selectedColor),
                    checkedTrackColor = selectedColor
                ),
                modifier = Modifier.testTag("editor_active_switch")
            )
        }
    }
}

@Composable
internal fun CategoryColorPickerSection(
    title: String,
    selectedColor: Color,
    language: AppLanguage,
    cardBg: Color,
    cardBorder: Color,
    onSelectColor: (Color) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val isCustomSelectedColor = remember(selectedColor) {
        val targetArgb = selectedColor.toArgb()
        CategoryEditorCatalog.colorSwatches.none { it.toArgb() == targetArgb }
    }
    val activeHexText = remember(selectedColor) { CardColorMath.colorToHex(selectedColor) }

    EditorSectionCard(
        title = title,
        cardBg = cardBg,
        cardBorder = cardBorder,
        trailingBadge = {
            Surface(
                shape = CircleShape,
                color = selectedColor.copy(alpha = if (crystal.isDark) 0.22f else 0.12f),
                border = BorderStroke(1.dp, selectedColor.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(selectedColor)
                    )
                    Text(
                        text = activeHexText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ThemeContrastEngine.ensureReadableAccent(selectedColor, cardBg, minRatio = 4.5),
                        modifier = Modifier.testTag("editor_active_color_hex")
                    )
                }
            }
        }
    ) {
        val colorRows = remember { CategoryEditorCatalog.colorSwatches.chunked(5) }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            colorRows.forEachIndexed { rowIdx, rowColors ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowColors.forEachIndexed { colIdx, swatchColor ->
                        val index = rowIdx * 5 + colIdx
                        val isSelected = swatchColor.toArgb() == selectedColor.toArgb()
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onSelectColor(swatchColor) }
                                .testTag("editor_color_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 40.dp else 34.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            Color.White.copy(alpha = 0.4f)
                                        },
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = ThemeContrastEngine.bestOnColor(swatchColor),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            onClick = onOpenCustomPicker,
            shape = RoundedCornerShape(14.dp),
            color = if (isCustomSelectedColor) {
                selectedColor.copy(alpha = if (crystal.isDark) 0.20f else 0.10f)
            } else if (crystal.isDark) {
                Color.White.copy(alpha = 0.05f)
            } else {
                Color(0xFFF3F6FA)
            },
            border = BorderStroke(
                width = if (isCustomSelectedColor) 1.5.dp else 1.dp,
                color = if (isCustomSelectedColor) {
                    ThemeContrastEngine.ensureReadableAccent(selectedColor, cardBg, minRatio = 3.5)
                } else {
                    cardBorder
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("editor_color_custom_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCustomSelectedColor) selectedColor
                            else if (crystal.isDark) Color(0xFF1E293B)
                            else Color.White
                        )
                        .border(
                            width = 2.2.dp,
                            brush = Brush.sweepGradient(CardColorMath.rainbowSpectrumColors),
                            shape = CircleShape
                        )
                        .then(
                            if (isCustomSelectedColor) Modifier.testTag("editor_color_custom_active")
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCustomSelectedColor) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = ThemeContrastEngine.bestOnColor(selectedColor),
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = if (language.isBangla) {
                        "কাস্টম রঙ ও থিম পিকার"
                    } else {
                        "Custom Color & Theme Picker"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = HindSiliguriFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = if (language.isBangla) {
                        "কাস্টম রঙ নির্বাচন করুন"
                    } else {
                        "Open custom color picker"
                    },
                    tint = ThemeContrastEngine.ensureReadableAccent(selectedColor, cardBg, minRatio = 3.5),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun CategoryIconPickerSection(
    title: String,
    selectedIconKey: String,
    selectedColor: Color,
    customEmojiField: TextFieldValue,
    language: AppLanguage,
    closeDescription: String,
    cardBg: Color,
    cardBorder: Color,
    onSelectPresetIcon: (String) -> Unit,
    onCustomEmojiFieldChange: (TextFieldValue) -> Unit,
    onApplyCustomEmoji: () -> Unit,
    onClearCustomEmoji: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val readableIconAccent = ThemeContrastEngine.ensureReadableAccent(selectedColor, cardBg, minRatio = 3.5)
    val iconRows = remember { CategoryEditorCatalog.iconKeys.chunked(6) }
    val appliedCustomEmoji = remember(selectedIconKey) {
        if (CategoryEditorCatalog.isCustomEmojiKey(selectedIconKey)) {
            CategoryEditorCatalog.extractCustomEmoji(selectedIconKey)
        } else {
            ""
        }
    }
    val hasValidEmojiInput = remember(customEmojiField.text) {
        CategoryEditorCatalog.extractSingleEmojiOrSymbol(customEmojiField.text).isNotBlank()
    }

    EditorSectionCard(
        title = title,
        cardBg = cardBg,
        cardBorder = cardBorder,
        trailingBadge = if (appliedCustomEmoji.isNotBlank()) {
            {
                Surface(
                    shape = CircleShape,
                    color = selectedColor.copy(alpha = if (crystal.isDark) 0.24f else 0.13f),
                    border = BorderStroke(1.dp, readableIconAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("editor_active_custom_emoji_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = readableIconAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = appliedCustomEmoji,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        } else {
            null
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            iconRows.forEach { rowIcons ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowIcons.forEach { iconKey ->
                        val isSelected = iconKey == selectedIconKey
                        val iconBaseColor = CategoryEditorCatalog.iconAccentColor(iconKey)
                        val iconTileTint = ThemeContrastEngine.ensureReadableAccent(
                            accent = iconBaseColor,
                            surface = cardBg,
                            minRatio = 3.5
                        )
                        val tileBg = if (isSelected) {
                            iconBaseColor.copy(alpha = if (crystal.isDark) 0.30f else 0.20f)
                        } else {
                            iconBaseColor.copy(alpha = if (crystal.isDark) 0.15f else 0.10f)
                        }
                        val tileBorderColor = if (isSelected) {
                            readableIconAccent
                        } else {
                            iconBaseColor.copy(alpha = if (crystal.isDark) 0.30f else 0.22f)
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(tileBg)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = tileBorderColor,
                                    shape = RoundedCornerShape(13.dp)
                                )
                                .semantics { selected = isSelected }
                                .clickable { onSelectPresetIcon(iconKey) }
                                .testTag("editor_icon_$iconKey"),
                            contentAlignment = Alignment.Center
                        ) {
                            ManagedCategoryIcon(
                                iconKey = iconKey,
                                contentDescription = iconKey,
                                tint = iconTileTint,
                                size = 22.dp
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(readableIconAccent)
                                        .testTag("editor_icon_selected_check_$iconKey"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = ThemeContrastEngine.bestOnColor(readableIconAccent),
                                        modifier = Modifier.size(9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = customEmojiField,
                onValueChange = { incoming ->
                    val previousText = customEmojiField.text
                    if (incoming.text == previousText) {
                        onCustomEmojiFieldChange(incoming)
                    } else {
                        val normalized = CategoryEditorCatalog.normalizeSingleEmojiInput(
                            raw = incoming.text,
                            previous = previousText
                        )
                        onCustomEmojiFieldChange(
                            TextFieldValue(
                                text = normalized,
                                selection = TextRange(normalized.length),
                                composition = null
                            )
                        )
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Mood,
                        contentDescription = null,
                        tint = readableIconAccent,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (customEmojiField.text.isNotEmpty() || appliedCustomEmoji.isNotBlank()) {
                    {
                        IconButton(
                            onClick = onClearCustomEmoji,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("editor_custom_icon_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = closeDescription,
                                tint = crystal.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                placeholder = {
                    Text(
                        text = if (language.isBangla) {
                            "কীবোর্ড থেকে ইমোজি দিন"
                        } else {
                            "Type emoji from keyboard"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = HindSiliguriFamily),
                        color = crystal.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = readableIconAccent,
                    unfocusedBorderColor = if (appliedCustomEmoji.isNotBlank()) {
                        readableIconAccent.copy(alpha = 0.65f)
                    } else {
                        cardBorder
                    },
                    cursorColor = readableIconAccent
                ),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onApplyCustomEmoji() }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_custom_icon_input")
            )

            FilledTonalButton(
                onClick = onApplyCustomEmoji,
                enabled = hasValidEmojiInput,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = readableIconAccent,
                    contentColor = ThemeContrastEngine.bestOnColor(readableIconAccent),
                    disabledContainerColor = if (crystal.isDark) {
                        Color.White.copy(alpha = 0.08f)
                    } else {
                        Color(0xFFE2E8F0)
                    },
                    disabledContentColor = crystal.mutedText.copy(alpha = 0.7f)
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("editor_custom_icon_apply")
            ) {
                Text(
                    text = if (language.isBangla) "ব্যবহার" else "Use",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = HindSiliguriFamily
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
internal fun CategoryCustomColorPickerHost(
    visible: Boolean,
    initialColor: Color,
    selectedIconKey: String,
    previewName: String,
    previewSubtitle: String,
    language: AppLanguage,
    strings: AppStrings,
    onApplyColor: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    val crystal = LocalCrystalColors.current
    CustomAccentColorPickerSheet(
        initialColor = initialColor,
        title = if (language.isBangla) "কাস্টম ক্যাটাগরি রঙ" else "Custom Category Color",
        subtitle = if (language.isBangla) {
            "পছন্দমতো রঙ বা HEX কোড নির্বাচন করুন"
        } else {
            "Pick any color across the spectrum or enter HEX"
        },
        language = language,
        strings = strings,
        sheetTestTag = "editor_custom_color_picker_sheet",
        onApplyColor = onApplyColor,
        onDismiss = onDismiss
    ) { previewColor ->
        val previewSurface = if (crystal.isDark) Color(0xFF141D2E) else crystal.glassSurfaceElevated
        val readablePreview = ThemeContrastEngine.ensureReadableAccent(previewColor, previewSurface, minRatio = 3.5)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = previewSurface,
            border = BorderStroke(1.dp, previewColor.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(previewColor.copy(alpha = if (crystal.isDark) 0.24f else 0.14f))
                        .border(1.dp, previewColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    ManagedCategoryIcon(
                        iconKey = selectedIconKey,
                        contentDescription = null,
                        tint = readablePreview,
                        size = 22.dp
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = previewName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = HindSiliguriFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = previewSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = readablePreview
                    )
                }
            }
        }
    }
}

@Composable
internal fun CategoryEditorBottomActionBar(
    saveLabel: String,
    cancelLabel: String,
    showCancelButton: Boolean,
    cardBorder: Color,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    Surface(
        color = if (crystal.isDark) Color(0xFF101522).copy(alpha = 0.94f) else crystal.glassSurfaceElevated.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showCancelButton) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(0.40f)
                        .height(54.dp)
                        .testTag("editor_cancel_button")
                ) {
                    Text(
                        text = cancelLabel,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = HindSiliguriFamily
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = ThemeContrastEngine.bestOnColor(MaterialTheme.colorScheme.primary)
                ),
                modifier = Modifier
                    .weight(if (showCancelButton) 0.60f else 1f)
                    .height(54.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(18.dp),
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
                    )
                    .testTag("editor_save_category_button")
            ) {
                Text(
                    text = saveLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = HindSiliguriFamily,
                        fontSize = 15.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun EditorSectionCard(
    title: String,
    cardBg: Color,
    cardBorder: Color,
    trailingBadge: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = HindSiliguriFamily,
                        fontSize = 13.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                trailingBadge?.invoke()
            }
            content()
        }
    }
}

@Composable
internal fun CategoryTypeChoicePill(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    activeColor: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            activeColor
        } else if (crystal.isDark) {
            Color.White.copy(alpha = if (enabled) 0.06f else 0.03f)
        } else {
            Color(0xFFF3F6FA).copy(alpha = if (enabled) 1f else 0.55f)
        },
        label = "editorTypeBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            ThemeContrastEngine.bestOnColor(activeColor)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.42f)
        },
        label = "editorTypeText"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) activeColor else crystal.glassBorder.copy(alpha = if (enabled) 1f else 0.5f),
        label = "editorTypeBorder"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { this.selected = selected }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    fontFamily = HindSiliguriFamily,
                    fontSize = 13.sp
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
