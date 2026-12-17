package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.CardColorMath
import com.example.ui.components.CustomAccentColorPickerSheet
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import com.example.ui.theme.ThemeContrastEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorScreen(
    initialItem: ManagedCategoryItem?,
    defaultType: TransactionType,
    language: AppLanguage,
    strings: AppStrings,
    onSave: (ManagedCategoryItem) -> Unit,
    onDelete: ((ManagedCategoryItem) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val crystal = LocalCrystalColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val copy = strings.categoriesManagement
    val isEditMode = initialItem != null

    var selectedType by remember(initialItem, defaultType) {
        mutableStateOf(initialItem?.type ?: defaultType)
    }
    var nameInput by remember(initialItem, language) {
        mutableStateOf(initialItem?.label(language) ?: "")
    }
    var nameError by remember { mutableStateOf(false) }
    var isActive by remember(initialItem) {
        mutableStateOf(initialItem?.isActive ?: true)
    }
    var selectedColor by remember(initialItem) {
        mutableStateOf(initialItem?.accentColor ?: CategoryEditorCatalog.colorSwatches.first())
    }
    var selectedIconKey by remember(initialItem) {
        mutableStateOf(initialItem?.iconKey ?: CategoryEditorCatalog.iconKeys.first())
    }
    var lastPresetIconKey by remember(initialItem) {
        mutableStateOf(
            if (initialItem != null && !CategoryEditorCatalog.isCustomEmojiKey(initialItem.iconKey)) {
                initialItem.iconKey
            } else {
                CategoryEditorCatalog.iconKeys.first()
            }
        )
    }
    val subcategories = remember(initialItem) {
        mutableStateListOf<SubcategoryOption>().apply {
            if (initialItem != null) addAll(initialItem.subcategories)
        }
    }
    var newSubcategoryInput by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCustomColorPicker by remember { mutableStateOf(false) }
    var customEmojiField by remember(initialItem) {
        val initialEmoji = if (initialItem != null && CategoryEditorCatalog.isCustomEmojiKey(initialItem.iconKey)) {
            CategoryEditorCatalog.extractCustomEmoji(initialItem.iconKey)
        } else {
            ""
        }
        mutableStateOf(TextFieldValue(text = initialEmoji, selection = TextRange(initialEmoji.length)))
    }

    fun clearCustomEmoji() {
        customEmojiField = TextFieldValue("")
        if (CategoryEditorCatalog.isCustomEmojiKey(selectedIconKey)) {
            selectedIconKey = lastPresetIconKey
        }
    }

    fun applyCustomEmoji() {
        val cleaned = CategoryEditorCatalog.extractSingleEmojiOrSymbol(customEmojiField.text)
        if (cleaned.isNotBlank()) {
            customEmojiField = TextFieldValue(
                text = cleaned,
                selection = TextRange(cleaned.length),
                composition = null
            )
            selectedIconKey = CategoryEditorCatalog.encodeCustomEmoji(cleaned)
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun addSubcategory() {
        val trimmed = newSubcategoryInput.trim()
        if (trimmed.isEmpty()) return
        val alreadyExists = subcategories.any {
            com.example.localization.CustomLabelLocalizationEngine.matchesAnyLabel(
                query = trimmed,
                en = it.en,
                bn = it.bn,
                originalLabel = it.originalLabel,
                translations = it.translations
            )
        }
        if (!alreadyExists) {
            val safeKey = "sub_${System.currentTimeMillis()}_${subcategories.size}"
            val enrichedSub = com.example.localization.CustomLabelLocalizationEngine.enrichSubcategoryLocally(
                option = SubcategoryOption(
                    key = safeKey,
                    en = trimmed,
                    bn = trimmed,
                    originalLabel = trimmed
                ),
                inputLanguage = language
            )
            subcategories.add(enrichedSub)
        }
        newSubcategoryInput = ""
    }

    fun handleSave() {
        val trimmedName = nameInput.trim()
        if (trimmedName.isEmpty()) {
            nameError = true
            return
        }
        val pendingEmoji = CategoryEditorCatalog.extractSingleEmojiOrSymbol(customEmojiField.text)
        val finalIconKey = if (pendingEmoji.isNotBlank()) {
            CategoryEditorCatalog.encodeCustomEmoji(pendingEmoji)
        } else {
            selectedIconKey
        }
        val rawItem = if (initialItem != null) {
            val previousDisplayed = initialItem.label(language).trim()
            val nameWasEdited = !trimmedName.equals(previousDisplayed, ignoreCase = false)
            if (initialItem.isBuiltIn) {
                val updatedEn = if (language == AppLanguage.EN) trimmedName else initialItem.en
                val updatedBn = if (language.isBangla) trimmedName else initialItem.bn
                val updatedTranslations = if (nameWasEdited) {
                    initialItem.translations + (language.code to trimmedName)
                } else {
                    initialItem.translations
                }
                initialItem.copy(
                    type = selectedType,
                    en = updatedEn,
                    bn = updatedBn,
                    accentColor = selectedColor,
                    iconKey = finalIconKey,
                    isActive = isActive,
                    subcategories = subcategories.toList(),
                    translations = updatedTranslations
                )
            } else if (nameWasEdited) {
                initialItem.copy(
                    type = selectedType,
                    en = trimmedName,
                    bn = trimmedName,
                    accentColor = selectedColor,
                    iconKey = finalIconKey,
                    isActive = isActive,
                    subcategories = subcategories.toList(),
                    originalLabel = trimmedName,
                    translations = mapOf(language.code to trimmedName)
                )
            } else {
                initialItem.copy(
                    type = selectedType,
                    accentColor = selectedColor,
                    iconKey = finalIconKey,
                    isActive = isActive,
                    subcategories = subcategories.toList()
                )
            }
        } else {
            ManagedCategoryItem(
                id = "custom_${System.currentTimeMillis()}",
                type = selectedType,
                en = trimmedName,
                bn = trimmedName,
                accentColor = selectedColor,
                iconKey = finalIconKey,
                subcategories = subcategories.toList(),
                isBuiltIn = false,
                isActive = isActive,
                legacyCategory = null,
                originalLabel = trimmedName
            )
        }
        val resultItem = com.example.localization.CustomLabelLocalizationEngine.enrichCategoryLocally(
            item = rawItem,
            inputLanguage = language
        )
        onSave(resultItem)
    }

    val cardBg = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated
    val cardBorder = if (crystal.isDark) Color.White.copy(alpha = 0.14f) else crystal.glassBorder

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("category_editor_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
        ) {
            // Top Bar: Back + Title + Delete (Edit mode)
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
                                contentDescription = strings.close,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Text(
                    text = if (isEditMode) copy.editCategoryTitle else copy.createCategoryTitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = HindSiliguriFamily
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (isEditMode && onDelete != null) {
                    IconButton(
                        onClick = { showDeleteDialog = true },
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
                                    contentDescription = copy.deleteCategoryDesc,
                                    tint = crystal.liabilityRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Scrollable Form
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("category_editor_form"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Category Type Pills: ↓ আয়, ↑ খরচ, ⇄ ট্রান্সফার
                item {
                    EditorSectionCard(
                        title = copy.typeLabel,
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CategoryTypeChoicePill(
                                label = "↓ ${copy.tabIncome}",
                                selected = selectedType == TransactionType.INCOME,
                                activeColor = crystal.assetGreen,
                                testTag = "editor_type_INCOME",
                                modifier = Modifier.weight(1f),
                                onClick = { selectedType = TransactionType.INCOME }
                            )
                            CategoryTypeChoicePill(
                                label = "↑ ${copy.tabExpense}",
                                selected = selectedType == TransactionType.EXPENSE,
                                activeColor = crystal.liabilityRed,
                                testTag = "editor_type_EXPENSE",
                                modifier = Modifier.weight(1f),
                                onClick = { selectedType = TransactionType.EXPENSE }
                            )
                            CategoryTypeChoicePill(
                                label = "⇄ ${copy.tabTransfer}",
                                selected = selectedType == TransactionType.TRANSFER,
                                activeColor = MaterialTheme.colorScheme.primary,
                                testTag = "editor_type_TRANSFER",
                                modifier = Modifier.weight(1f),
                                onClick = { selectedType = TransactionType.TRANSFER }
                            )
                        }
                    }
                }

                // 2. Category Name & Active Toggle
                item {
                    EditorSectionCard(
                        title = copy.categoryNameLabel,
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it
                                if (nameError && it.isNotBlank()) nameError = false
                            },
                            placeholder = {
                                Text(
                                    text = copy.categoryNamePlaceholder,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = HindSiliguriFamily
                                    ),
                                    color = crystal.mutedText
                                )
                            },
                            singleLine = true,
                            isError = nameError,
                            supportingText = if (nameError) {
                                {
                                    Text(
                                        text = copy.categoryNameRequiredError,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = HindSiliguriFamily
                                        )
                                    )
                                }
                            } else null,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = selectedColor,
                                unfocusedBorderColor = cardBorder,
                                cursorColor = selectedColor
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_name_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (crystal.isDark) Color.White.copy(alpha = 0.04f) else Color(0xFFF6F9FC),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isActive = !isActive }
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
                                        text = copy.activeCategoryTitle,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = HindSiliguriFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = copy.activeCategorySubtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = HindSiliguriFamily
                                        ),
                                        color = crystal.mutedText
                                    )
                                }
                                Switch(
                                    checked = isActive,
                                    onCheckedChange = { isActive = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = ThemeContrastEngine.bestOnColor(selectedColor),
                                        checkedTrackColor = selectedColor
                                    ),
                                    modifier = Modifier.testTag("editor_active_switch")
                                )
                            }
                        }
                    }
                }

                // 3. Color Swatch Picker (রং নির্বাচন করুন) — expanded + synced card colors + manual custom color
                item {
                    val isCustomSelectedColor = remember(selectedColor) {
                        val targetArgb = selectedColor.toArgb()
                        CategoryEditorCatalog.colorSwatches.none { it.toArgb() == targetArgb }
                    }
                    val activeHexText = remember(selectedColor) { CardColorMath.colorToHex(selectedColor) }

                    EditorSectionCard(
                        title = copy.selectColorLabel,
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
                                                .clickable { selectedColor = swatchColor }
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

                        // Sleek Classic Custom Color / Theme Picker Trigger Bar
                        Surface(
                            onClick = { showCustomColorPicker = true },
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
                                    text = if (language == AppLanguage.BN) {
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
                                    contentDescription = if (language == AppLanguage.BN) {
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

                // 4. Icon Picker (আইকন নির্বাচন করুন) — 30 colorful non-duplicate everyday icons + clean single-emoji keyboard input
                item {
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
                        title = copy.selectIconLabel,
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
                                                .clickable {
                                                    selectedIconKey = iconKey
                                                    lastPresetIconKey = iconKey
                                                    if (customEmojiField.text.isNotEmpty()) {
                                                        customEmojiField = TextFieldValue("")
                                                    }
                                                }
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

                        // Direct Keyboard Single-Emoji / Symbol Input (Gboard & all Android keyboards)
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
                                        customEmojiField = incoming
                                    } else {
                                        val normalized = CategoryEditorCatalog.normalizeSingleEmojiInput(
                                            raw = incoming.text,
                                            previous = previousText
                                        )
                                        customEmojiField = TextFieldValue(
                                            text = normalized,
                                            selection = TextRange(normalized.length),
                                            composition = null
                                        )
                                        if (normalized.isEmpty() && CategoryEditorCatalog.isCustomEmojiKey(selectedIconKey)) {
                                            selectedIconKey = lastPresetIconKey
                                        }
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
                                            onClick = { clearCustomEmoji() },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("editor_custom_icon_clear")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = strings.close,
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
                                        text = if (language == AppLanguage.BN) {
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
                                    onDone = { applyCustomEmoji() }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_custom_icon_input")
                            )

                            FilledTonalButton(
                                onClick = { applyCustomEmoji() },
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
                                    text = if (language == AppLanguage.BN) "ব্যবহার" else "Use",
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

                // 5. Subcategories Manager (সাব-ক্যাটাগরি)
                item {
                    EditorSectionCard(
                        title = if (subcategories.isEmpty()) {
                            copy.subcategoriesLabel
                        } else {
                            "${copy.subcategoriesLabel} (${BdtFormatter.formatNumber(subcategories.size, language)})"
                        },
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    ) {
                        if (subcategories.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                subcategories.forEach { sub ->
                                    Surface(
                                        shape = CircleShape,
                                        color = selectedColor.copy(alpha = if (crystal.isDark) 0.20f else 0.12f),
                                        border = BorderStroke(
                                            1.dp,
                                            selectedColor.copy(alpha = if (crystal.isDark) 0.40f else 0.28f)
                                        ),
                                        modifier = Modifier.testTag("editor_subcategory_chip_${sub.key}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = sub.label(language),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    fontFamily = HindSiliguriFamily
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .clickable { subcategories.remove(sub) }
                                                    .testTag("editor_remove_subcategory_${sub.key}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = strings.close,
                                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newSubcategoryInput,
                                onValueChange = { newSubcategoryInput = it },
                                placeholder = {
                                    Text(
                                        text = copy.subcategoryPlaceholder,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = HindSiliguriFamily
                                        ),
                                        color = crystal.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = selectedColor,
                                    unfocusedBorderColor = cardBorder,
                                    cursorColor = selectedColor
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addSubcategory() }),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_subcategory_input")
                            )

                            FilledTonalButton(
                                onClick = { addSubcategory() },
                                enabled = newSubcategoryInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("editor_add_subcategory_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = copy.addSubcategoryLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = HindSiliguriFamily
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Pinned Primary Save Button
            Surface(
                color = if (crystal.isDark) Color(0xFF101522).copy(alpha = 0.94f) else crystal.glassSurfaceElevated.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, cardBorder),
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = { handleSave() },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = ThemeContrastEngine.bestOnColor(MaterialTheme.colorScheme.primary)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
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
                            text = copy.saveCategoryBtn,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = HindSiliguriFamily,
                                fontSize = 15.5.sp
                            )
                        )
                    }
                }
            }
        }
    }

    if (showDeleteDialog && initialItem != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = {
                Text(
                    text = copy.deleteCategoryConfirmTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = HindSiliguriFamily
                    )
                )
            },
            text = {
                Text(
                    text = copy.deleteCategoryConfirmMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = HindSiliguriFamily
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(initialItem)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = crystal.liabilityRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_category_button")
                ) {
                    Text(
                        text = copy.deleteActionBtn,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = HindSiliguriFamily
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.testTag("cancel_delete_category_button")
                ) {
                    Text(
                        text = strings.cancel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = HindSiliguriFamily
                        )
                    )
                }
            },
            modifier = Modifier.testTag("category_delete_confirm_dialog")
        )
    }
    if (showCustomColorPicker) {
        CustomAccentColorPickerSheet(
            initialColor = selectedColor,
            title = if (language == AppLanguage.BN) "কাস্টম ক্যাটাগরি রঙ" else "Custom Category Color",
            subtitle = if (language == AppLanguage.BN) {
                "পছন্দমতো রঙ বা HEX কোড নির্বাচন করুন"
            } else {
                "Pick any color across the spectrum or enter HEX"
            },
            language = language,
            strings = strings,
            sheetTestTag = "editor_custom_color_picker_sheet",
            onApplyColor = { picked ->
                selectedColor = picked
                showCustomColorPicker = false
            },
            onDismiss = { showCustomColorPicker = false }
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
                            text = nameInput.trim().ifEmpty { copy.categoryNamePlaceholder },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = HindSiliguriFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (language == AppLanguage.BN) "ক্যাটাগরি প্রিভিউ" else "Category Preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = readablePreview
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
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
private fun CategoryTypeChoicePill(
    label: String,
    selected: Boolean,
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
            Color.White.copy(alpha = 0.06f)
        } else {
            Color(0xFFF3F6FA)
        },
        label = "editorTypeBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) ThemeContrastEngine.bestOnColor(activeColor) else MaterialTheme.colorScheme.onSurface,
        label = "editorTypeText"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) activeColor else crystal.glassBorder,
        label = "editorTypeBorder"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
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
