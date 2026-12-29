package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.StringsProvider
import com.example.ui.screens.CategoryCreationCopy
import com.example.ui.screens.CategoryEditorScreen
import com.example.ui.screens.ManagedCategoryIcon
import com.example.ui.screens.SubcategoryEditorScreen
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.LocalCrystalColors

private enum class EntryAddCategoryStep {
    NONE,
    CHOOSE_TYPE,
    CREATE_CATEGORY,
    CREATE_SUBCATEGORY
}

/**
 * Unified, synchronized category selector with full Settings-parity manual
 * Category and Subcategory creation directly from Income, Expense, and Transfer entry.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedCategoryPickerSection(
    transactionType: TransactionType,
    categories: List<ManagedCategoryItem>,
    selectedCategoryId: String,
    language: AppLanguage,
    label: String,
    testTagPrefix: String,
    onSelectCategory: (ManagedCategoryItem) -> Unit,
    onAddCustomCategory: ((ManagedCategoryItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
    autoDetectedBadge: Boolean = false,
    strings: AppStrings = StringsProvider.get(language),
    onSelectSubcategory: ((ManagedCategoryItem, SubcategoryOption) -> Unit)? = null
) {
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla
    var flowStep by remember(transactionType) { mutableStateOf(EntryAddCategoryStep.NONE) }

    val activeCategories = remember(categories) {
        categories.filter { it.isActive }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge
                )
                if (autoDetectedBadge) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isBn) "অটো শনাক্ত" else "Auto",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (onAddCustomCategory != null) {
                val addBtnText = CategoryCreationCopy.newCategoryButton(language)
                Surface(
                    onClick = { flowStep = EntryAddCategoryStep.CHOOSE_TYPE },
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.20f else 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_add_category_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = addBtnText,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = addBtnText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = HindSiliguriFamily
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Multi-line FlowRow of active built-in + custom categories respecting sort & ordering
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            activeCategories.forEach { item ->
                val isSelected = item.id == selectedCategoryId
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategory(item) },
                    leadingIcon = {
                        ManagedCategoryIcon(
                            iconKey = item.iconKey,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else item.accentColor,
                            size = 16.dp
                        )
                    },
                    label = {
                        Text(
                            text = item.label(language),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = item.accentColor.copy(alpha = if (crystal.isDark) 0.24f else 0.16f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.testTag("${testTagPrefix}_managed_cat_${item.id}")
                )
            }
        }
    }

    // Step 1: Choice Dialog — "New Category" or "New Subcategory"
    if (flowStep == EntryAddCategoryStep.CHOOSE_TYPE && onAddCustomCategory != null) {
        val hasAvailableParent = categories.any { it.type == transactionType }
        AlertDialog(
            onDismissRequest = { flowStep = EntryAddCategoryStep.NONE },
            title = {
                Text(
                    text = CategoryCreationCopy.addChoiceDialogTitle(language),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = HindSiliguriFamily
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = CategoryCreationCopy.addChoiceDialogSubtitle(transactionType, language),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = HindSiliguriFamily),
                        color = crystal.mutedText
                    )
                    AddChoiceOptionCard(
                        icon = Icons.Filled.Category,
                        title = CategoryCreationCopy.newCategoryButton(language),
                        subtitle = CategoryCreationCopy.newCategoryOptionSubtitle(language),
                        enabled = true,
                        testTag = "${testTagPrefix}_choice_new_category",
                        onClick = { flowStep = EntryAddCategoryStep.CREATE_CATEGORY }
                    )
                    AddChoiceOptionCard(
                        icon = Icons.Filled.SubdirectoryArrowRight,
                        title = CategoryCreationCopy.newSubcategoryButton(language),
                        subtitle = CategoryCreationCopy.newSubcategoryOptionSubtitle(language),
                        enabled = hasAvailableParent,
                        testTag = "${testTagPrefix}_choice_new_subcategory",
                        onClick = { flowStep = EntryAddCategoryStep.CREATE_SUBCATEGORY }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { flowStep = EntryAddCategoryStep.NONE },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_choice_cancel")
                ) {
                    Text(
                        text = strings.cancel,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = HindSiliguriFamily)
                    )
                }
            },
            modifier = Modifier.testTag("${testTagPrefix}_add_choice_dialog")
        )
    }

    // Step 2A: Full Settings CategoryEditorScreen (reused with zero reduced options)
    if (flowStep == EntryAddCategoryStep.CREATE_CATEGORY && onAddCustomCategory != null) {
        Dialog(
            onDismissRequest = { flowStep = EntryAddCategoryStep.NONE },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            CategoryEditorScreen(
                initialItem = null,
                defaultType = transactionType,
                language = language,
                strings = strings,
                existingCategoriesForValidation = categories,
                allowTypeSwitch = false,
                showCancelButton = true,
                containerColor = MaterialTheme.colorScheme.background,
                onSave = { created ->
                    flowStep = EntryAddCategoryStep.NONE
                    onAddCustomCategory(created)
                    if (created.isActive) {
                        onSelectCategory(created)
                    }
                },
                onDelete = null,
                onBack = { flowStep = EntryAddCategoryStep.NONE }
            )
        }
    }

    // Step 2B: Full SubcategoryEditorScreen (reuses all Settings controls + parent selector)
    if (flowStep == EntryAddCategoryStep.CREATE_SUBCATEGORY && onAddCustomCategory != null) {
        Dialog(
            onDismissRequest = { flowStep = EntryAddCategoryStep.NONE },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            SubcategoryEditorScreen(
                transactionType = transactionType,
                parentCategories = categories,
                initialParentCategoryId = selectedCategoryId,
                initialSubcategory = null,
                allowParentChange = true,
                showCancelButton = true,
                language = language,
                strings = strings,
                onSave = { updatedParent, savedSub ->
                    flowStep = EntryAddCategoryStep.NONE
                    onAddCustomCategory(updatedParent)
                    if (updatedParent.isActive && savedSub.isActive) {
                        if (onSelectSubcategory != null) {
                            onSelectSubcategory(updatedParent, savedSub)
                        } else {
                            onSelectCategory(updatedParent)
                        }
                    }
                },
                onDelete = null,
                onBack = { flowStep = EntryAddCategoryStep.NONE }
            )
        }
    }
}

@Composable
private fun AddChoiceOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = primary.copy(alpha = if (crystal.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, primary.copy(alpha = if (enabled) 0.35f else 0.15f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = primary.copy(alpha = if (crystal.isDark) 0.24f else 0.14f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = HindSiliguriFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = HindSiliguriFamily),
                    color = crystal.mutedText
                )
            }
        }
    }
}
