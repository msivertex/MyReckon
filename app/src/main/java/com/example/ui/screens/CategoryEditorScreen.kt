package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.CategoryEditorCatalog
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.LocalCrystalColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorScreen(
    initialItem: ManagedCategoryItem?,
    defaultType: TransactionType,
    language: AppLanguage,
    strings: AppStrings,
    onSave: (ManagedCategoryItem) -> Unit,
    onDelete: ((ManagedCategoryItem) -> Unit)? = null,
    onBack: () -> Unit,
    existingCategoriesForValidation: List<ManagedCategoryItem> = emptyList(),
    allowTypeSwitch: Boolean = true,
    showCancelButton: Boolean = false,
    containerColor: Color = Color.Transparent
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
    var duplicateSubcategoryError by remember { mutableStateOf(false) }
    var editingSubcategory by remember { mutableStateOf<SubcategoryOption?>(null) }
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

    val isDuplicateCategoryName = remember(nameInput, selectedType, existingCategoriesForValidation, language, initialItem?.id) {
        val trimmed = nameInput.trim()
        if (trimmed.isEmpty() || existingCategoriesForValidation.isEmpty()) {
            false
        } else {
            BuiltInCategoriesCatalog.isDuplicateCategoryName(
                name = trimmed,
                type = selectedType,
                existingCategories = existingCategoriesForValidation,
                language = language,
                excludeCategoryId = initialItem?.id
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
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun addSubcategory() {
        val trimmed = newSubcategoryInput.trim()
        if (trimmed.isEmpty()) return
        val alreadyExists = BuiltInCategoriesCatalog.isDuplicateSubcategoryName(
            name = trimmed,
            subcategories = subcategories,
            language = language
        )
        if (alreadyExists) {
            duplicateSubcategoryError = true
            return
        }
        duplicateSubcategoryError = false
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
        newSubcategoryInput = ""
    }

    fun handleSave() {
        val trimmedName = nameInput.trim()
        if (trimmedName.isEmpty()) {
            nameError = true
            return
        }
        if (BuiltInCategoriesCatalog.isDuplicateCategoryName(
                name = trimmedName,
                type = selectedType,
                existingCategories = existingCategoriesForValidation,
                language = language,
                excludeCategoryId = initialItem?.id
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
            .background(containerColor)
            .testTag("category_editor_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
        ) {
            CategoryEditorTopBar(
                title = if (isEditMode) copy.editCategoryTitle else copy.createCategoryTitle,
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
                    .testTag("category_editor_form"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Category Type Pills: ↓ Income, ↑ Expense, ⇄ Transfer
                item {
                    CategoryTypeSelectorCard(
                        title = copy.typeLabel,
                        selectedType = selectedType,
                        tabIncome = copy.tabIncome,
                        tabExpense = copy.tabExpense,
                        tabTransfer = copy.tabTransfer,
                        allowTypeSwitch = allowTypeSwitch,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        onSelectType = { selectedType = it }
                    )
                }

                // 2. Category Name & Active Toggle
                item {
                    EditorSectionCard(
                        title = copy.categoryNameLabel,
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    ) {
                        val hasError = nameError || isDuplicateCategoryName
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

                        if (nameError) {
                            Text(
                                text = copy.categoryNameRequiredError,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = HindSiliguriFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .padding(start = 4.dp, top = 4.dp)
                                    .testTag("editor_name_required_error")
                            )
                        } else if (isDuplicateCategoryName) {
                            Text(
                                text = CategoryCreationCopy.duplicateCategoryError(language),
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
                            title = copy.activeCategoryTitle,
                            subtitle = copy.activeCategorySubtitle,
                            isActive = isActive,
                            selectedColor = selectedColor,
                            cardBorder = cardBorder,
                            onActiveChange = { isActive = it }
                        )
                    }
                }

                // 3. Full Color Swatch Picker + Custom Color & Theme Picker
                item {
                    CategoryColorPickerSection(
                        title = copy.selectColorLabel,
                        selectedColor = selectedColor,
                        language = language,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        onSelectColor = { selectedColor = it },
                        onOpenCustomPicker = { showCustomColorPicker = true }
                    )
                }

                // 4. Full 30-Icon Picker + Keyboard Single-Emoji Input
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

                // 5. Subcategories Manager (tap any chip to edit full subcategory details or remove)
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
                                    val chipColor = sub.accentColorOr(selectedColor)
                                    Surface(
                                        onClick = { editingSubcategory = sub },
                                        shape = CircleShape,
                                        color = chipColor.copy(
                                            alpha = if (!sub.isActive) 0.07f else if (crystal.isDark) 0.20f else 0.12f
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            chipColor.copy(alpha = if (!sub.isActive) 0.22f else if (crystal.isDark) 0.40f else 0.28f)
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("editor_subcategory_chip_${sub.key}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (sub.iconKey.isNotBlank()) {
                                                ManagedCategoryIcon(
                                                    iconKey = sub.iconKey,
                                                    contentDescription = null,
                                                    tint = chipColor,
                                                    size = 15.dp
                                                )
                                            }
                                            Text(
                                                text = sub.label(language),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    fontFamily = HindSiliguriFamily
                                                ),
                                                color = if (sub.isActive) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    crystal.mutedText
                                                }
                                            )
                                            if (!sub.isActive) {
                                                Text(
                                                    text = "(${copy.inactiveTag})",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = HindSiliguriFamily,
                                                        fontSize = 10.sp
                                                    ),
                                                    color = crystal.mutedText
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(30.dp)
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
                                onValueChange = {
                                    newSubcategoryInput = it
                                    if (duplicateSubcategoryError) duplicateSubcategoryError = false
                                },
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
                                isError = duplicateSubcategoryError,
                                supportingText = if (duplicateSubcategoryError) {
                                    {
                                        Text(
                                            text = CategoryCreationCopy.duplicateSubcategoryError(language),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = HindSiliguriFamily
                                            ),
                                            modifier = Modifier.testTag("editor_duplicate_subcategory_error")
                                        )
                                    }
                                } else null,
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

            CategoryEditorBottomActionBar(
                saveLabel = copy.saveCategoryBtn,
                cancelLabel = strings.cancel,
                showCancelButton = showCancelButton,
                cardBorder = cardBorder,
                onSave = { handleSave() },
                onCancel = onBack
            )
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

    // Full Subcategory Editor when tapping an existing subcategory chip inside Settings
    val activeSubToEdit = editingSubcategory
    if (activeSubToEdit != null) {
        val draftParent = ManagedCategoryItem(
            id = initialItem?.id ?: "draft_parent",
            type = selectedType,
            en = nameInput.trim().ifBlank { initialItem?.en ?: copy.categoryNamePlaceholder },
            bn = nameInput.trim().ifBlank { initialItem?.bn ?: copy.categoryNamePlaceholder },
            accentColor = selectedColor,
            iconKey = selectedIconKey,
            subcategories = subcategories.toList(),
            isBuiltIn = initialItem?.isBuiltIn ?: false,
            isActive = isActive,
            legacyCategory = initialItem?.legacyCategory
        )
        Dialog(
            onDismissRequest = { editingSubcategory = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            SubcategoryEditorScreen(
                transactionType = selectedType,
                parentCategories = listOf(draftParent),
                initialParentCategoryId = draftParent.id,
                initialSubcategory = activeSubToEdit,
                allowParentChange = false,
                showCancelButton = true,
                language = language,
                strings = strings,
                onSave = { _, savedSub ->
                    val idx = subcategories.indexOfFirst { it.key == activeSubToEdit.key }
                    if (idx >= 0) {
                        subcategories[idx] = savedSub
                    }
                    editingSubcategory = null
                },
                onDelete = { _, deletedSub ->
                    subcategories.removeAll { it.key == deletedSub.key }
                    editingSubcategory = null
                },
                onBack = { editingSubcategory = null }
            )
        }
    }

    CategoryCustomColorPickerHost(
        visible = showCustomColorPicker,
        initialColor = selectedColor,
        selectedIconKey = selectedIconKey,
        previewName = nameInput.trim().ifEmpty { copy.categoryNamePlaceholder },
        previewSubtitle = if (language.isBangla) "ক্যাটাগরি প্রিভিউ" else "Category Preview",
        language = language,
        strings = strings,
        onApplyColor = { picked ->
            selectedColor = picked
            showCustomColorPicker = false
        },
        onDismiss = { showCustomColorPicker = false }
    )
}
