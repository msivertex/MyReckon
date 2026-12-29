package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategoryEditorCatalog
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.LocalCrystalColors

/**
 * Full-featured Subcategory create/edit screen reusing the exact same shared
 * Settings Category Editor controls (transaction type context, parent category selector
 * within the same type, name with empty + case-insensitive duplicate validation,
 * active toggle, full 10-swatch + Custom Color Picker, and full 30-icon + emoji keyboard input).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubcategoryEditorScreen(
    transactionType: TransactionType,
    parentCategories: List<ManagedCategoryItem>,
    initialParentCategoryId: String?,
    initialSubcategory: SubcategoryOption? = null,
    allowParentChange: Boolean = true,
    showCancelButton: Boolean = true,
    language: AppLanguage,
    strings: AppStrings,
    onSave: (updatedParent: ManagedCategoryItem, savedSubcategory: SubcategoryOption) -> Unit,
    onDelete: ((updatedParent: ManagedCategoryItem, deletedSubcategory: SubcategoryOption) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val crystal = LocalCrystalColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val copy = strings.categoriesManagement
    val isEditMode = initialSubcategory != null

    val sameTypeParents = remember(parentCategories, transactionType, initialParentCategoryId) {
        val filtered = parentCategories.filter { it.type == transactionType }
        val activeOnly = filtered.filter { it.isActive || it.id == initialParentCategoryId }
        if (activeOnly.isNotEmpty()) activeOnly else filtered
    }

    val resolvedInitialParent = remember(sameTypeParents, initialParentCategoryId) {
        sameTypeParents.firstOrNull { it.id == initialParentCategoryId }
            ?: sameTypeParents.firstOrNull()
    }

    var selectedParentId by remember(resolvedInitialParent?.id) {
        mutableStateOf(resolvedInitialParent?.id.orEmpty())
    }
    val selectedParent = remember(selectedParentId, sameTypeParents) {
        sameTypeParents.firstOrNull { it.id == selectedParentId } ?: sameTypeParents.firstOrNull()
    }

    var nameInput by remember(initialSubcategory, language) {
        mutableStateOf(initialSubcategory?.label(language) ?: "")
    }
    var emptyNameError by remember { mutableStateOf(false) }
    var parentMissingError by remember { mutableStateOf(false) }
    var isActive by remember(initialSubcategory) {
        mutableStateOf(initialSubcategory?.isActive ?: true)
    }

    val defaultColor = remember(initialSubcategory, resolvedInitialParent) {
        initialSubcategory?.accentColorOr(
            resolvedInitialParent?.accentColor ?: CategoryEditorCatalog.colorSwatches.first()
        ) ?: resolvedInitialParent?.accentColor ?: CategoryEditorCatalog.colorSwatches.first()
    }
    var selectedColor by remember(initialSubcategory, resolvedInitialParent?.id) {
        mutableStateOf(defaultColor)
    }
    var hasManualColorChange by remember(initialSubcategory) {
        mutableStateOf(initialSubcategory?.colorArgb != null)
    }

    val defaultIconKey = remember(initialSubcategory, resolvedInitialParent) {
        initialSubcategory?.iconKey?.takeIf { it.isNotBlank() }
            ?: resolvedInitialParent?.iconKey?.takeIf { it.isNotBlank() }
            ?: CategoryEditorCatalog.iconKeys.first()
    }
    var selectedIconKey by remember(initialSubcategory, resolvedInitialParent?.id) {
        mutableStateOf(defaultIconKey)
    }
    var hasManualIconChange by remember(initialSubcategory) {
        mutableStateOf(!initialSubcategory?.iconKey.isNullOrBlank())
    }
    var lastPresetIconKey by remember(defaultIconKey) {
        mutableStateOf(
            if (!CategoryEditorCatalog.isCustomEmojiKey(defaultIconKey)) {
                defaultIconKey
            } else {
                CategoryEditorCatalog.iconKeys.first()
            }
        )
    }
    var showCustomColorPicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var customEmojiField by remember(initialSubcategory) {
        val initialEmoji = if (initialSubcategory != null && CategoryEditorCatalog.isCustomEmojiKey(initialSubcategory.iconKey)) {
            CategoryEditorCatalog.extractCustomEmoji(initialSubcategory.iconKey)
        } else {
            ""
        }
        mutableStateOf(TextFieldValue(text = initialEmoji, selection = TextRange(initialEmoji.length)))
    }

    val isDuplicateName = remember(nameInput, selectedParent, language, initialSubcategory?.key) {
        val trimmed = nameInput.trim()
        val parent = selectedParent
        if (trimmed.isEmpty() || parent == null) {
            false
        } else {
            BuiltInCategoriesCatalog.isDuplicateSubcategoryName(
                name = trimmed,
                subcategories = parent.subcategories,
                language = language,
                excludeSubcategoryKey = initialSubcategory?.key
            )
        }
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
            hasManualIconChange = true
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun handleSave() {
        val trimmedName = nameInput.trim()
        if (trimmedName.isEmpty()) {
            emptyNameError = true
            return
        }
        val parent = selectedParent
        if (parent == null) {
            parentMissingError = true
            return
        }
        if (BuiltInCategoriesCatalog.isDuplicateSubcategoryName(
                name = trimmedName,
                subcategories = parent.subcategories,
                language = language,
                excludeSubcategoryKey = initialSubcategory?.key
            )
        ) {
            return
        }

        val pendingEmoji = CategoryEditorCatalog.extractSingleEmojiOrSymbol(customEmojiField.text)
        val finalIconKey = if (pendingEmoji.isNotBlank()) {
            CategoryEditorCatalog.encodeCustomEmoji(pendingEmoji)
        } else {
            selectedIconKey
        }
        val finalColorArgb = (selectedColor.toArgb().toLong() and 0xFFFFFFFFL)

        val rawSub = if (initialSubcategory != null) {
            val previousDisplayed = initialSubcategory.label(language).trim()
            val nameWasEdited = !trimmedName.equals(previousDisplayed, ignoreCase = false)
            if (nameWasEdited) {
                initialSubcategory.copy(
                    en = if (language == AppLanguage.EN) trimmedName else initialSubcategory.en.ifBlank { trimmedName },
                    bn = if (language.isBangla) trimmedName else initialSubcategory.bn.ifBlank { trimmedName },
                    originalLabel = trimmedName,
                    translations = initialSubcategory.translations + (language.code to trimmedName),
                    iconKey = finalIconKey,
                    colorArgb = finalColorArgb,
                    isActive = isActive
                )
            } else {
                initialSubcategory.copy(
                    iconKey = finalIconKey,
                    colorArgb = finalColorArgb,
                    isActive = isActive
                )
            }
        } else {
            val safeKey = "sub_${System.currentTimeMillis()}_${parent.subcategories.size}"
            SubcategoryOption(
                key = safeKey,
                en = trimmedName,
                bn = trimmedName,
                originalLabel = trimmedName,
                iconKey = finalIconKey,
                colorArgb = finalColorArgb,
                isActive = isActive
            )
        }

        val enrichedSub = com.example.localization.CustomLabelLocalizationEngine.enrichSubcategoryLocally(
            option = rawSub,
            inputLanguage = language
        )

        val updatedSubs = if (initialSubcategory != null) {
            val idx = parent.subcategories.indexOfFirst { it.key == initialSubcategory.key }
            if (idx >= 0) {
                parent.subcategories.toMutableList().apply { set(idx, enrichedSub) }
            } else {
                parent.subcategories + enrichedSub
            }
        } else {
            parent.subcategories + enrichedSub
        }

        val updatedParent = parent.copy(subcategories = updatedSubs)
        onSave(updatedParent, enrichedSub)
    }

    val cardBg = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated
    val cardBorder = if (crystal.isDark) Color.White.copy(alpha = 0.14f) else crystal.glassBorder

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("subcategory_editor_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
        ) {
            CategoryEditorTopBar(
                title = if (isEditMode) {
                    CategoryCreationCopy.editSubcategoryTitle(language)
                } else {
                    CategoryCreationCopy.createSubcategoryTitle(language)
                },
                closeDescription = strings.close,
                onBack = onBack,
                deleteDescription = if (isEditMode && onDelete != null) copy.deleteCategoryDesc else null,
                onDeleteClick = if (isEditMode && onDelete != null) {
                    { showDeleteDialog = true }
                } else {
                    null
                }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("subcategory_editor_form"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Transaction Type (locked to current entry/parent type context)
                item {
                    CategoryTypeSelectorCard(
                        title = copy.typeLabel,
                        selectedType = transactionType,
                        tabIncome = copy.tabIncome,
                        tabExpense = copy.tabExpense,
                        tabTransfer = copy.tabTransfer,
                        allowTypeSwitch = false,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        onSelectType = {}
                    )
                }

                // 2. Parent Category Selector (within same transaction type, preselected)
                item {
                    EditorSectionCard(
                        title = CategoryCreationCopy.parentCategoryLabel(language),
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    ) {
                        if (parentMissingError || sameTypeParents.isEmpty()) {
                            Text(
                                text = CategoryCreationCopy.parentCategoryRequiredError(language),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = HindSiliguriFamily),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("subcategory_parent_required_error")
                            )
                        }
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subcategory_parent_selector"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            sameTypeParents.forEach { parent ->
                                val isSelected = parent.id == selectedParent?.id
                                FilterChip(
                                    selected = isSelected,
                                    enabled = allowParentChange || isSelected,
                                    onClick = {
                                        if (allowParentChange) {
                                            selectedParentId = parent.id
                                            parentMissingError = false
                                            if (!hasManualColorChange) {
                                                selectedColor = parent.accentColor
                                            }
                                            if (!hasManualIconChange && parent.iconKey.isNotBlank()) {
                                                selectedIconKey = parent.iconKey
                                                if (!CategoryEditorCatalog.isCustomEmojiKey(parent.iconKey)) {
                                                    lastPresetIconKey = parent.iconKey
                                                }
                                            }
                                        }
                                    },
                                    leadingIcon = {
                                        ManagedCategoryIcon(
                                            iconKey = parent.iconKey,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else parent.accentColor,
                                            size = 16.dp
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = parent.label(language),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontFamily = HindSiliguriFamily
                                            )
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = parent.accentColor.copy(alpha = if (crystal.isDark) 0.26f else 0.16f),
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { selected = isSelected }
                                        .testTag("subcategory_parent_option_${parent.id}")
                                )
                            }
                        }
                    }
                }

                // 3. Subcategory Name & Active Toggle
                item {
                    EditorSectionCard(
                        title = CategoryCreationCopy.subcategoryNameLabel(language),
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    ) {
                        val hasError = emptyNameError || isDuplicateName
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it
                                if (emptyNameError && it.isNotBlank()) emptyNameError = false
                            },
                            placeholder = {
                                Text(
                                    text = CategoryCreationCopy.subcategoryNamePlaceholder(language),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = HindSiliguriFamily),
                                    color = crystal.mutedText
                                )
                            },
                            singleLine = true,
                            isError = hasError,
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

                        if (emptyNameError) {
                            Text(
                                text = CategoryCreationCopy.subcategoryNameRequiredError(language),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = HindSiliguriFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .padding(start = 4.dp, top = 4.dp)
                                    .testTag("editor_name_required_error")
                            )
                        } else if (isDuplicateName) {
                            Text(
                                text = CategoryCreationCopy.duplicateSubcategoryError(language),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = HindSiliguriFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .padding(start = 4.dp, top = 4.dp)
                                    .testTag("editor_duplicate_name_error")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        CategoryActiveToggleCard(
                            title = CategoryCreationCopy.activeSubcategoryTitle(language),
                            subtitle = CategoryCreationCopy.activeSubcategorySubtitle(language),
                            isActive = isActive,
                            selectedColor = selectedColor,
                            cardBorder = cardBorder,
                            onActiveChange = { isActive = it }
                        )
                    }
                }

                // 4. Full Color Picker (all 10 swatches + Custom Color & Theme Picker)
                item {
                    CategoryColorPickerSection(
                        title = copy.selectColorLabel,
                        selectedColor = selectedColor,
                        language = language,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        onSelectColor = { picked ->
                            selectedColor = picked
                            hasManualColorChange = true
                        },
                        onOpenCustomPicker = { showCustomColorPicker = true }
                    )
                }

                // 5. Full Icon Picker (all 30 icons + keyboard single-emoji input)
                item {
                    CategoryIconPickerSection(
                        title = copy.selectIconLabel,
                        selectedIconKey = selectedIconKey,
                        selectedColor = selectedColor,
                        customEmojiField = customEmojiField,
                        language = language,
                        closeDescription = strings.close,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        onSelectPresetIcon = { iconKey ->
                            selectedIconKey = iconKey
                            lastPresetIconKey = iconKey
                            hasManualIconChange = true
                            if (customEmojiField.text.isNotEmpty()) {
                                customEmojiField = TextFieldValue("")
                            }
                        },
                        onCustomEmojiFieldChange = { fieldVal ->
                            customEmojiField = fieldVal
                            if (fieldVal.text.isEmpty() && CategoryEditorCatalog.isCustomEmojiKey(selectedIconKey)) {
                                selectedIconKey = lastPresetIconKey
                            }
                        },
                        onApplyCustomEmoji = { applyCustomEmoji() },
                        onClearCustomEmoji = { clearCustomEmoji() }
                    )
                }
            }

            CategoryEditorBottomActionBar(
                saveLabel = CategoryCreationCopy.saveSubcategoryBtn(language),
                cancelLabel = strings.cancel,
                showCancelButton = showCancelButton,
                cardBorder = cardBorder,
                onSave = { handleSave() },
                onCancel = onBack
            )
        }
    }

    if (showDeleteDialog && initialSubcategory != null && selectedParent != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = {
                Text(
                    text = CategoryCreationCopy.deleteSubcategoryConfirmTitle(language),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = HindSiliguriFamily
                    )
                )
            },
            text = {
                Text(
                    text = CategoryCreationCopy.deleteSubcategoryConfirmMessage(language),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = HindSiliguriFamily)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        val remaining = selectedParent.subcategories.filterNot { it.key == initialSubcategory.key }
                        onDelete(selectedParent.copy(subcategories = remaining), initialSubcategory)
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
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = HindSiliguriFamily)
                    )
                }
            },
            modifier = Modifier.testTag("category_delete_confirm_dialog")
        )
    }

    CategoryCustomColorPickerHost(
        visible = showCustomColorPicker,
        initialColor = selectedColor,
        selectedIconKey = selectedIconKey,
        previewName = nameInput.trim().ifEmpty { CategoryCreationCopy.subcategoryNamePlaceholder(language) },
        previewSubtitle = selectedParent?.label(language) ?: CategoryCreationCopy.parentCategoryLabel(language),
        language = language,
        strings = strings,
        onApplyColor = { picked ->
            selectedColor = picked
            hasManualColorChange = true
            showCustomColorPicker = false
        },
        onDismiss = { showCustomColorPicker = false }
    )
}
