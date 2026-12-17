package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AccountEntity
import com.example.data.market.MarketSnapshot
import com.example.data.model.AccountNameResolver
import com.example.data.model.AccountType
import com.example.data.model.AppCountry
import com.example.data.model.AppCurrency
import com.example.data.model.BankSubtype
import com.example.data.model.BusinessSectorCatalog
import com.example.data.model.BusinessSectorPreset
import com.example.data.model.CardColorCatalog
import com.example.data.model.CardNetwork
import com.example.data.model.CardPatternTheme
import com.example.data.model.CountryBankingSubtypes
import com.example.data.model.InternationalBank
import com.example.data.model.InternationalBankCatalog
import com.example.data.model.InternationalMfsCatalog
import com.example.data.model.InternationalMfsProvider
import com.example.data.model.MfsSubtype
import com.example.data.model.defaultColorForCash
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.ui.components.AccountVisualCard
import com.example.ui.components.AppCountryPickerSheet
import com.example.ui.components.CardColorMath
import com.example.ui.components.CustomCardColorPickerSheet
import com.example.ui.components.LocalBalancesHidden
import com.example.ui.components.StandardCardMetrics
import com.example.ui.components.WizardCardPatternSelectorSection
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddAccountWizardSheet(
    language: AppLanguage,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSaveAccount: (AccountEntity) -> Unit,
    defaultCurrencyCode: String = "BDT",
    secondaryCurrencyCode: String = "",
    userCountryCode: String = "BD",
    marketSnapshot: MarketSnapshot = MarketSnapshot.defaultReference(),
    existingAccount: AccountEntity? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val isEditing = existingAccount != null

    val init = remember(userCountryCode, existingAccount?.id) {
        buildWizardInitialSnapshot(existingAccount = existingAccount, userCountryCode = userCountryCode)
    }
    val wizard = remember(init.existingId, init.initialCountry) {
        AddAccountWizardState(init = init, defaultCurrencyCode = defaultCurrencyCode)
    }

    val autoDetectedBrandColor: DetectedBrandColor? = remember(
        wizard.selectedType,
        wizard.selectedBank,
        wizard.isManualCustomBank,
        wizard.customBankName,
        wizard.selectedMfs,
        wizard.isManualCustomMfs,
        wizard.customMfsName,
        wizard.selectedCountry,
        language
    ) {
        resolveAutoDetectedBrandColor(
            selectedType = wizard.selectedType,
            selectedBank = wizard.selectedBank,
            isManualCustomBank = wizard.isManualCustomBank,
            customBankName = wizard.customBankName,
            selectedMfs = wizard.selectedMfs,
            isManualCustomMfs = wizard.isManualCustomMfs,
            customMfsName = wizard.customMfsName,
            selectedCountry = wizard.selectedCountry,
            language = language
        )
    }

    val defaultTitle = wizard.resolveDefaultTitle(language)
    val previewAccount = wizard.buildPreviewAccount(language, defaultTitle)
    var creditLimitValidationError by remember(wizard.selectedType) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("add_account_wizard_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isEditing) {
                    if (language == AppLanguage.BN) "অ্যাকাউন্ট / কার্ড সম্পাদনা করুন" else "Edit Account / Card"
                } else {
                    strings.addAccountWizardTitle
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Live Real-Time Card Preview
            Text(
                text = strings.liveCardPreview,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalBalancesHidden provides false) {
                    AccountVisualCard(
                        account = previewAccount,
                        language = language,
                        strings = strings,
                        compact = true,
                        modifier = Modifier
                            .widthIn(max = StandardCardMetrics.MAX_COMPACT_CARD_WIDTH)
                            .fillMaxWidth()
                            .testTag("wizard_live_card_preview")
                    )
                }
            }

            // Account Type Selector (wrap layout so all 8 types remain visible in exact order without horizontal swiping)
            Text(
                text = strings.accountTypeLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_account_type_wrap"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    AccountType.CASH to strings.typeCash,
                    AccountType.DEBIT_BANK to strings.typeDebitBank,
                    AccountType.CREDIT_CARD to strings.typeCreditCard,
                    AccountType.PREPAID_CARD to strings.typePrepaidCard,
                    AccountType.MFS to strings.typeMfs,
                    AccountType.DIGITAL_WALLET to strings.typeDigitalWallet,
                    AccountType.INVESTMENT to strings.typeInvestment,
                    AccountType.BUSINESS to strings.typeBusiness
                ).forEach { (type, label) ->
                    FilterChip(
                        selected = wizard.selectedType == type,
                        onClick = { wizard.selectAccountType(type) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("wizard_type_${type.name}")
                    )
                }
            }

            // Conditional Wizard Fields per Account Type
            when (wizard.selectedType) {
                AccountType.DEBIT_BANK, AccountType.CREDIT_CARD, AccountType.PREPAID_CARD -> {
                    WizardCountrySelectorBlock(
                        selectedCountry = wizard.selectedCountry,
                        language = language,
                        strings = strings,
                        onOpenPicker = { wizard.showCountryPicker = true },
                        onSelectCountry = wizard::applySelectedCountry
                    )
                    WizardBankSelectorCard(
                        selectedCountry = wizard.selectedCountry,
                        selectedBank = wizard.selectedBank,
                        isManualCustomBank = wizard.isManualCustomBank,
                        customBankName = wizard.customBankName,
                        language = language,
                        onOpenPicker = { wizard.showBankPicker = true }
                    )

                    if (wizard.isManualCustomBank) {
                        OutlinedTextField(
                            value = wizard.customBankName,
                            onValueChange = wizard::updateCustomBankName,
                            label = {
                                Text(
                                    if (language == AppLanguage.BN) {
                                        "ব্যাংক বা কার্ড প্রতিষ্ঠানের নাম লিখুন"
                                    } else {
                                        "Enter Bank / Card Institution Name"
                                    }
                                )
                            },
                            placeholder = {
                                Text(
                                    if (language == AppLanguage.BN) {
                                        "যেমন: Citizens Bank, Private Card..."
                                    } else {
                                        "e.g. Citizens Bank, Local Private Bank..."
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_custom_bank_input")
                        )
                    }

                    WizardCardColorSelectorCard(
                        selectedColor = wizard.selectedCardColor,
                        customPickedColor = wizard.customPickedColor,
                        isAutoDetected = !wizard.hasManualColorOverride &&
                            autoDetectedBrandColor != null &&
                            wizard.selectedCardColor.toArgb() == autoDetectedBrandColor.color.toArgb(),
                        autoDetectedBrandName = autoDetectedBrandColor?.matchedLabel,
                        language = language,
                        onOpenColorSheet = { wizard.showColorPaletteSheet = true }
                    )

                    WizardCardPatternSelectorSection(
                        selectedPattern = wizard.cardPattern,
                        baseCardColor = wizard.selectedCardColor,
                        language = language,
                        onSelectPattern = wizard::selectPattern
                    )

                    if (wizard.selectedType == AccountType.DEBIT_BANK) {
                        WizardBankSubtypeSelectorSection(
                            heading = strings.accountSubtype,
                            selectedCountry = wizard.selectedCountry,
                            selectedSubtype = wizard.bankSubtype,
                            language = language,
                            onSelectSubtype = { wizard.bankSubtype = it }
                        )
                    }

                    Text(
                        text = strings.cardNetworkLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CardNetwork.entries.forEach { network ->
                            FilterChip(
                                selected = wizard.selectedNetwork == network,
                                onClick = { wizard.selectedNetwork = network },
                                label = { Text(network.label) }
                            )
                        }
                    }
                }

                AccountType.MFS, AccountType.DIGITAL_WALLET -> {
                    val isDigitalWallet = wizard.selectedType == AccountType.DIGITAL_WALLET
                    WizardCountrySelectorBlock(
                        selectedCountry = wizard.selectedCountry,
                        language = language,
                        strings = strings,
                        onOpenPicker = { wizard.showCountryPicker = true },
                        onSelectCountry = wizard::applySelectedCountry
                    )

                    WizardMfsSelectorCard(
                        selectedCountry = wizard.selectedCountry,
                        selectedMfs = wizard.selectedMfs,
                        isManualCustomMfs = wizard.isManualCustomMfs,
                        customMfsName = wizard.customMfsName,
                        language = language,
                        onOpenPicker = { wizard.showMfsPicker = true }
                    )

                    if (wizard.isManualCustomMfs) {
                        OutlinedTextField(
                            value = wizard.customMfsName,
                            onValueChange = wizard::updateCustomMfsName,
                            label = {
                                Text(
                                    if (isDigitalWallet) {
                                        if (language == AppLanguage.BN) {
                                            "ডিজিটাল ওয়ালেটের নাম লিখুন"
                                        } else {
                                            "Enter Digital Wallet Name"
                                        }
                                    } else {
                                        if (language == AppLanguage.BN) {
                                            "এমএফএস বা ডিজিটাল ওয়ালেটের নাম লিখুন"
                                        } else {
                                            "Enter MFS / Digital Wallet Name"
                                        }
                                    }
                                )
                            },
                            placeholder = {
                                Text(
                                    if (isDigitalWallet) {
                                        if (language == AppLanguage.BN) {
                                            "যেমন: PayPal, Wise, Apple Pay, Google Pay..."
                                        } else {
                                            "e.g. PayPal, Wise, Apple Pay, Revolut..."
                                        }
                                    } else {
                                        if (language == AppLanguage.BN) {
                                            "যেমন: Local Wallet, Mobile Pay..."
                                        } else {
                                            "e.g. Local Mobile Pay, Digital Wallet..."
                                        }
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_custom_mfs_input")
                        )
                    }

                    WizardCardColorSelectorCard(
                        selectedColor = wizard.selectedCardColor,
                        customPickedColor = wizard.customPickedColor,
                        isAutoDetected = !wizard.hasManualColorOverride &&
                            autoDetectedBrandColor != null &&
                            wizard.selectedCardColor.toArgb() == autoDetectedBrandColor.color.toArgb(),
                        autoDetectedBrandName = autoDetectedBrandColor?.matchedLabel,
                        language = language,
                        onOpenColorSheet = { wizard.showColorPaletteSheet = true }
                    )

                    WizardCardPatternSelectorSection(
                        selectedPattern = wizard.cardPattern,
                        baseCardColor = wizard.selectedCardColor,
                        language = language,
                        onSelectPattern = wizard::selectPattern
                    )

                    WizardMfsSubtypeSelectorSection(
                        selectedCountry = wizard.selectedCountry,
                        selectedMfsSubtype = wizard.mfsSubtype,
                        language = language,
                        isDigitalWallet = isDigitalWallet,
                        onSelectMfsSubtype = { wizard.mfsSubtype = it }
                    )
                }

                AccountType.INVESTMENT, AccountType.BUSINESS -> {
                    val isBusiness = wizard.selectedType == AccountType.BUSINESS
                    val sectorPresets = remember(wizard.selectedType) {
                        BusinessSectorCatalog.presetsFor(wizard.selectedType)
                    }
                    WizardCountrySelectorBlock(
                        selectedCountry = wizard.selectedCountry,
                        language = language,
                        strings = strings,
                        headingOverride = if (language.isBangla) {
                            "দেশ ও মুদ্রা (Country / Currency)"
                        } else {
                            "Country / Currency"
                        },
                        onOpenPicker = { wizard.showCountryPicker = true },
                        onSelectCountry = wizard::applySelectedCountry
                    )
                    Text(
                        text = if (isBusiness) {
                            strings.businessSectorHeading
                        } else if (language == AppLanguage.BN) {
                            "ইনভেস্টমেন্টের খাত নির্বাচন"
                        } else {
                            "Select Investment Sector"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("wizard_investment_sector_heading")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sectorPresets.forEach { sector ->
                            FilterChip(
                                selected = !wizard.isManualCustomSector && wizard.selectedBusinessSector?.id == sector.id,
                                onClick = { wizard.selectBusinessSector(sector) },
                                label = { Text(sector.label(language)) },
                                modifier = Modifier.testTag("wizard_sector_${sector.id}")
                            )
                        }

                        FilterChip(
                            selected = wizard.isManualCustomSector,
                            onClick = { wizard.isManualCustomSector = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(strings.customSectorOptionLabel) },
                            modifier = Modifier.testTag("wizard_sector_custom")
                        )
                    }

                    if (wizard.isManualCustomSector) {
                        OutlinedTextField(
                            value = wizard.customSectorName,
                            onValueChange = { wizard.customSectorName = it.take(60) },
                            label = {
                                Text(
                                    if (isBusiness) {
                                        if (language == AppLanguage.BN) {
                                            "ব্যবসার কাস্টম খাতের নাম লিখুন"
                                        } else {
                                            "Enter Custom Business Sector"
                                        }
                                    } else {
                                        if (language == AppLanguage.BN) {
                                            "ইনভেস্টমেন্টের কাস্টম খাতের নাম লিখুন"
                                        } else {
                                            "Enter Custom Investment Sector"
                                        }
                                    }
                                )
                            },
                            placeholder = {
                                Text(
                                    if (isBusiness) {
                                        if (language == AppLanguage.BN) {
                                            "যেমন: রেস্টুরেন্ট, গার্মেন্টস, সফটওয়্যার এজেন্সি..."
                                        } else {
                                            "e.g. Restaurant, Garments, Software Agency..."
                                        }
                                    } else {
                                        if (language == AppLanguage.BN) {
                                            "যেমন: জমি, সঞ্চয়পত্র, স্টক পোর্টফোলিও..."
                                        } else {
                                            "e.g. Land, Savings Bond, Stock Portfolio..."
                                        }
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_custom_sector_input")
                        )
                    }

                    WizardCardColorSelectorCard(
                        selectedColor = wizard.selectedCardColor,
                        customPickedColor = wizard.customPickedColor,
                        isAutoDetected = false,
                        autoDetectedBrandName = null,
                        language = language,
                        onOpenColorSheet = { wizard.showColorPaletteSheet = true }
                    )
                }

                AccountType.CASH -> {
                    WizardCountrySelectorBlock(
                        selectedCountry = wizard.selectedCountry,
                        language = language,
                        strings = strings,
                        headingOverride = if (language.isBangla) {
                            "দেশ ও মুদ্রা (Country / Currency)"
                        } else {
                            "Country / Currency"
                        },
                        onOpenPicker = { wizard.showCountryPicker = true },
                        onSelectCountry = wizard::applySelectedCountry
                    )
                }
            }

            OutlinedTextField(
                value = wizard.customName,
                onValueChange = { wizard.customName = it },
                label = {
                    Text(
                        when (wizard.selectedType) {
                            AccountType.BUSINESS -> strings.businessNameLabel
                            AccountType.INVESTMENT -> if (language == AppLanguage.BN) {
                                "ইনভেস্টমেন্ট বা প্রজেক্টের নাম"
                            } else {
                                "Investment / Portfolio Name"
                            }
                            else -> strings.walletNameLabel
                        }
                    )
                },
                placeholder = { Text(defaultTitle) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_name_input")
            )

            if (wizard.selectedType.isInvestmentOrBusiness) {
                OutlinedTextField(
                    value = wizard.investmentReferenceNote,
                    onValueChange = { wizard.investmentReferenceNote = it.take(80) },
                    label = { Text(strings.referenceNoteOptionalLabel) },
                    placeholder = {
                        Text(
                            if (language == AppLanguage.BN) {
                                "যেমন: পার্টনারশিপ ৫০%, শপ নং-১২, বিনিয়োগ নোট..."
                            } else {
                                "e.g. Partner 50%, Store #12, Venture Note..."
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_investment_note_input")
                )
            } else if (wizard.selectedType != AccountType.CASH) {
                val numberFieldLabel = when (wizard.selectedType) {
                    AccountType.MFS -> strings.mobileNumberLabel
                    AccountType.DIGITAL_WALLET -> if (language == AppLanguage.BN) {
                        "ওয়ালেট আইডি বা শেষ ৪ ডিজিট"
                    } else {
                        "Wallet ID or Last 4 Digits"
                    }
                    AccountType.DEBIT_BANK, AccountType.CREDIT_CARD, AccountType.PREPAID_CARD ->
                        strings.cardOrAccountNumberLabel
                    AccountType.CASH, AccountType.INVESTMENT, AccountType.BUSINESS -> ""
                }
                val numberFieldPlaceholder = when (wizard.selectedType) {
                    AccountType.MFS -> when (wizard.selectedCountry.code) {
                        "BD" -> "01711-XXXXXX"
                        "IN" -> "+91 98XXX-XXXXX"
                        "KW" -> "+965 XXXX-XXXX"
                        "SA" -> "+966 5X-XXX-XXXX"
                        "AE" -> "+971 5X-XXX-XXXX"
                        else -> if (language == AppLanguage.BN) "মোবাইল নাম্বার লিখুন" else "Enter mobile number"
                    }
                    AccountType.DIGITAL_WALLET -> if (language == AppLanguage.BN) {
                        "যেমন: user@email বা শেষ ৪ ডিজিট"
                    } else {
                        "e.g. Wallet ID, handle, or last 4 digits"
                    }
                    AccountType.CREDIT_CARD, AccountType.PREPAID_CARD -> if (language == AppLanguage.BN) {
                        "যেমন: 4532 •••• 4829 বা শেষ ৪ ডিজিট"
                    } else {
                        "e.g. 4532 •••• 4829 or last 4 digits"
                    }
                    else -> if (language == AppLanguage.BN) {
                        "যেমন: 1029 •••• 4829 বা শেষ ৪ ডিজিট"
                    } else {
                        "e.g. 1029 •••• 4829 or last 4 digits"
                    }
                }
                OutlinedTextField(
                    value = wizard.digitsOrMobile,
                    onValueChange = { wizard.digitsOrMobile = it.take(24) },
                    label = { Text(numberFieldLabel) },
                    placeholder = { Text(numberFieldPlaceholder) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = when (wizard.selectedType) {
                            AccountType.MFS -> KeyboardType.Phone
                            AccountType.DIGITAL_WALLET -> KeyboardType.Text
                            else -> KeyboardType.Number
                        }
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_account_number_input")
                )
            }

            if (wizard.selectedType == AccountType.CREDIT_CARD || wizard.selectedType == AccountType.PREPAID_CARD) {
                val isCreditCard = wizard.selectedType == AccountType.CREDIT_CARD
                val secondaryCurrencyOptions = remember(wizard.selectedCurrency) {
                    listOf(
                        AppCurrency.USD,
                        AppCurrency.EUR,
                        AppCurrency.GBP,
                        AppCurrency.AED,
                        AppCurrency.SAR,
                        AppCurrency.SGD,
                        AppCurrency.BDT
                    ).filter { it.code != wizard.selectedCurrency.code }
                }

                // Multi-Currency Toggle Switch for Credit Card & Prepaid Card
                Surface(
                    color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (wizard.isMultiCurrency) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
                        } else {
                            crystal.glassBorder
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { wizard.toggleMultiCurrency(!wizard.isMultiCurrency) }
                        .testTag("wizard_multi_currency_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (language == AppLanguage.BN) {
                                    "মাল্টি-কারেন্সি (Multi-Currency)"
                                } else {
                                    "Multi-Currency"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isCreditCard) {
                                    if (language == AppLanguage.BN) {
                                        "দ্বিতীয় মুদ্রার (${wizard.secondaryCardCurrency.code}) লিমিট ও বকেয়া যুক্ত করুন"
                                    } else {
                                        "Enable secondary currency (${wizard.secondaryCardCurrency.code}) limit & due"
                                    }
                                } else {
                                    if (language == AppLanguage.BN) {
                                        "দ্বিতীয় মুদ্রার (${wizard.secondaryCardCurrency.code}) টপ-আপ ও ব্যালেন্স যুক্ত করুন"
                                    } else {
                                        "Enable secondary currency (${wizard.secondaryCardCurrency.code}) top-up & balance"
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = crystal.mutedText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = wizard.isMultiCurrency,
                            onCheckedChange = { wizard.toggleMultiCurrency(it) },
                            modifier = Modifier.testTag("wizard_multi_currency_switch")
                        )
                    }
                }

                if (wizard.isMultiCurrency) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("wizard_secondary_currency_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        secondaryCurrencyOptions.forEach { currencyOption ->
                            FilterChip(
                                selected = wizard.secondaryCardCurrency.code == currencyOption.code,
                                onClick = { wizard.secondaryCardCurrency = currencyOption },
                                label = { Text("${currencyOption.flag} ${currencyOption.code}") },
                                modifier = Modifier.testTag("wizard_secondary_currency_${currencyOption.code}")
                            )
                        }
                    }
                }

                if (isCreditCard) {
                    val isCreditLimitMissing = previewAccount.creditLimit <= 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = wizard.creditLimitText,
                            onValueChange = {
                                wizard.creditLimitText = it.filter { ch -> ch.isDigit() || ch == '.' }
                                if ((wizard.creditLimitText.toDoubleOrNull() ?: 0.0) > 0.0) {
                                    creditLimitValidationError = false
                                }
                            },
                            label = {
                                Text("${formatSingleCurrencyInputLabel(strings.creditLimitLabel, wizard.selectedCurrency.code)} *")
                            },
                            placeholder = { Text("0") },
                            isError = creditLimitValidationError && isCreditLimitMissing,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wizard_credit_limit_input")
                        )
                        OutlinedTextField(
                            value = wizard.balanceText,
                            onValueChange = { wizard.balanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = {
                                Text(formatSingleCurrencyInputLabel(strings.outstandingBalanceLabel, wizard.selectedCurrency.code))
                            },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wizard_balance_input")
                        )
                    }

                    if (creditLimitValidationError && isCreditLimitMissing) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "ক্রেডিট কার্ডের জন্য ক্রেডিট লিমিট প্রদান আবশ্যক"
                            } else {
                                "Credit limit is required for Credit Cards"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = crystal.liabilityRed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_credit_limit_error")
                        )
                    }

                    if (wizard.isMultiCurrency) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = wizard.secondaryCreditLimitText,
                                onValueChange = { wizard.secondaryCreditLimitText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = {
                                    Text(formatSingleCurrencyInputLabel(strings.creditLimitLabel, wizard.secondaryCardCurrency.code))
                                },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wizard_secondary_credit_limit_input")
                            )
                            OutlinedTextField(
                                value = wizard.secondaryBalanceText,
                                onValueChange = { wizard.secondaryBalanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = {
                                    Text(formatSingleCurrencyInputLabel(strings.outstandingBalanceLabel, wizard.secondaryCardCurrency.code))
                                },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wizard_secondary_balance_input")
                            )
                        }
                    }

                    if (previewAccount.creditLimit > 0.0) {
                        val util = previewAccount.utilizationPercent
                        val isOverLimit = previewAccount.isOverCreditLimit
                        val isAtLimit = previewAccount.isAtCreditLimit
                        val isHealthy = util <= 30 && !isOverLimit && !isAtLimit
                        val containerColor = when {
                            isOverLimit || isAtLimit -> crystal.liabilityRedBg
                            isHealthy -> crystal.assetGreenBg
                            else -> crystal.warningAmberBg
                        }
                        val contentColor = when {
                            isOverLimit || isAtLimit -> crystal.liabilityRed
                            isHealthy -> crystal.assetGreen
                            else -> crystal.warningAmber
                        }
                        Surface(
                            color = containerColor,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.creditUtilization}: ${BdtFormatter.formatPercent(util, language)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = contentColor
                                )
                                Text(
                                    text = when {
                                        isOverLimit -> if (language == AppLanguage.BN) "লিমিট অতিক্রম" else "Over Limit"
                                        isAtLimit -> if (language == AppLanguage.BN) "লিমিট পূর্ণ" else "Limit Reached"
                                        util <= 30 -> strings.statusHealthy
                                        util <= 70 -> strings.statusModerate
                                        else -> strings.statusHigh
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = contentColor
                                )
                            }
                        }
                    }
                } else {
                    // Prepaid Card reloadable/top-up balance fields
                    val prepaidBaseLabel = if (language == AppLanguage.BN) {
                        "টপ-আপ / বর্তমান ব্যালেন্স"
                    } else {
                        "Top-Up / Available Balance"
                    }
                    OutlinedTextField(
                        value = wizard.balanceText,
                        onValueChange = { wizard.balanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(formatSingleCurrencyInputLabel(prepaidBaseLabel, wizard.selectedCurrency.code)) },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_balance_input")
                    )

                    if (wizard.isMultiCurrency) {
                        OutlinedTextField(
                            value = wizard.secondaryBalanceText,
                            onValueChange = { wizard.secondaryBalanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = {
                                Text(formatSingleCurrencyInputLabel(prepaidBaseLabel, wizard.secondaryCardCurrency.code))
                            },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_secondary_balance_input")
                        )
                    }
                }
            } else {
                val balanceFieldLabel = if (wizard.selectedType.isInvestmentOrBusiness) {
                    formatSingleCurrencyInputLabel(strings.investedCapitalLabel, wizard.selectedCurrency.code)
                } else {
                    formatSingleCurrencyInputLabel(strings.initialBalanceLabel, wizard.selectedCurrency.code)
                }
                OutlinedTextField(
                    value = wizard.balanceText,
                    onValueChange = { wizard.balanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(balanceFieldLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_balance_input")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    if (wizard.selectedType == AccountType.CREDIT_CARD && previewAccount.creditLimit <= 0.0) {
                        creditLimitValidationError = true
                        return@Button
                    }
                    creditLimitValidationError = false
                    onSaveAccount(previewAccount)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("wizard_save_account_button")
            ) {
                Text(strings.saveAccount, style = MaterialTheme.typography.titleSmall)
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (wizard.showCountryPicker) {
        AppCountryPickerSheet(
            title = strings.bankCountryRegionLabel,
            subtitle = if (language == AppLanguage.BN) {
                "দেশ নির্বাচন করলে সংশ্লিষ্ট দেশের প্রধান ব্যাংক, এমএফএস ও মুদ্রা স্বয়ংক্রিয়ভাবে দেখানো হবে"
            } else {
                "Selecting a country automatically loads its local banks, MFS wallets, and default currency"
            },
            selectedCountry = wizard.selectedCountry,
            language = language,
            onSelect = { chosen ->
                wizard.applySelectedCountry(chosen)
                wizard.showCountryPicker = false
            },
            onDismiss = { wizard.showCountryPicker = false }
        )
    }

    if (wizard.showBankPicker) {
        AppBankPickerSheet(
            selectedCountry = wizard.selectedCountry,
            selectedBank = wizard.selectedBank,
            isManualCustomBank = wizard.isManualCustomBank,
            language = language,
            onSelectBank = { bank, bankCountry ->
                wizard.selectBankFromPicker(bank, bankCountry)
            },
            onSelectManual = {
                wizard.selectManualBank()
            },
            onDismiss = { wizard.showBankPicker = false }
        )
    }

    if (wizard.showMfsPicker) {
        AppMfsPickerSheet(
            selectedCountry = wizard.selectedCountry,
            selectedMfs = wizard.selectedMfs,
            isManualCustomMfs = wizard.isManualCustomMfs,
            language = language,
            onSelectProvider = { provider, providerCountry ->
                wizard.selectMfsFromPicker(provider, providerCountry)
            },
            onSelectManual = {
                wizard.isManualCustomMfs = true
                wizard.showMfsPicker = false
            },
            onDismiss = { wizard.showMfsPicker = false }
        )
    }

    if (wizard.showColorPaletteSheet) {
        WizardCardColorPickerSheet(
            selectedColor = wizard.selectedCardColor,
            customPickedColor = wizard.customPickedColor,
            autoDetectedColor = autoDetectedBrandColor,
            isManualOverride = wizard.hasManualColorOverride,
            language = language,
            onSelectPreset = wizard::selectColorPreset,
            onSelectCustomSwatch = wizard::selectCustomColorSwatch,
            onResetToAutoColor = { wizard.resetToAutoColor(autoDetectedBrandColor) },
            onOpenCustomPicker = {
                wizard.showColorPaletteSheet = false
                wizard.showCustomColorPicker = true
            },
            onDismiss = { wizard.showColorPaletteSheet = false }
        )
    }

    if (wizard.showCustomColorPicker) {
        CustomCardColorPickerSheet(
            initialColor = wizard.selectedCardColor,
            previewAccount = previewAccount,
            language = language,
            strings = strings,
            onApplyColor = wizard::applyCustomColor,
            onDismiss = { wizard.showCustomColorPicker = false }
        )
    }
}

@Composable
private fun WizardCountrySelectorBlock(
    selectedCountry: AppCountry,
    language: AppLanguage,
    strings: AppStrings,
    onOpenPicker: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onSelectCountry: (AppCountry) -> Unit,
    headingOverride: String? = null
) {
    val crystal = LocalCrystalColors.current

    Text(
        text = headingOverride ?: strings.bankCountryRegionLabel,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )

    // Active Country Card (tappable arrow tab opening the searchable 195-country bottom picker sheet)
    Surface(
        color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, crystal.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenPicker)
            .testTag("wizard_selected_country_card")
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
                    Text(text = selectedCountry.flag, fontSize = 20.sp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedCountry.label(language),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${selectedCountry.group.label(language)} • ${selectedCountry.suggestedCurrency.code}",
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = strings.bankCountryRegionLabel,
                tint = crystal.mutedText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private val TRAILING_CURRENCY_TAG_REGEX = Regex("""(\s*\([A-Z]{3}\))+\s*$""")

/**
 * Formats an account/card input label with exactly one dynamic currency code matching the
 * currently selected country/card currency (e.g. "বর্তমান ব্যালেন্স (KWD)" or "Current Balance (BDT)"),
 * stripping any redundant trailing currency tag so two currency codes never appear side by side.
 */
internal fun formatSingleCurrencyInputLabel(baseLabel: String, currencyCode: String): String {
    val cleanBase = baseLabel.replace(TRAILING_CURRENCY_TAG_REGEX, "").trim()
    val normalizedCode = currencyCode.trim().uppercase()
    return if (normalizedCode.isBlank()) cleanBase else "$cleanBase ($normalizedCode)"
}

private data class WizardInitialSnapshot(
    val existingId: Long,
    val initialCountry: AppCountry,
    val initialType: AccountType,
    val initialBank: InternationalBank?,
    val initialManualCustomBank: Boolean,
    val initialCustomBankName: String,
    val initialMfs: InternationalMfsProvider?,
    val initialManualCustomMfs: Boolean,
    val initialCustomMfsName: String,
    val initialBusinessSector: BusinessSectorPreset?,
    val initialManualCustomSector: Boolean,
    val initialCustomSectorName: String,
    val initialInvestmentReferenceNote: String,
    val initialCardColor: Color,
    val initialCustomPickedColor: Color?,
    val initialHasManualColorOverride: Boolean,
    val initialCurrency: AppCurrency,
    val initialBankSubtype: BankSubtype,
    val initialMfsSubtype: MfsSubtype,
    val initialCardPattern: CardPatternTheme,
    val initialManualPatternOverride: Boolean,
    val initialNetwork: CardNetwork,
    val initialCustomName: String,
    val initialDigitsOrMobile: String,
    val initialBalanceText: String,
    val initialCreditLimitText: String,
    val initialMultiCurrency: Boolean,
    val initialSecondaryCurrency: AppCurrency,
    val initialSecondaryBalanceText: String,
    val initialSecondaryCreditLimitText: String
)

private fun buildWizardInitialSnapshot(
    existingAccount: AccountEntity?,
    userCountryCode: String
): WizardInitialSnapshot {
    val profileCountry = AppCountry.fromCode(userCountryCode)
    val initialCountry = if (existingAccount != null) {
        InternationalMfsCatalog.resolveCountryForExistingAccount(existingAccount, profileCountry)
    } else {
        profileCountry
    }
    val initialBanks = InternationalBankCatalog.banksForCountry(initialCountry)
    val initialMfsList = InternationalMfsCatalog.providersForCountry(initialCountry)
    val initialType = existingAccount?.type ?: AccountType.DEBIT_BANK

    val isExistingBank = existingAccount != null && existingAccount.type.isBankOrCard
    val matchedExistingBank = if (existingAccount != null && existingAccount.type.isBankOrCard) {
        InternationalMfsCatalog.findMatchingBank(initialCountry, existingAccount.bankOrProvider)
    } else null

    val isExistingMfs = existingAccount != null && existingAccount.type.isWallet
    val matchedExistingMfs = if (existingAccount != null && existingAccount.type.isWallet) {
        InternationalMfsCatalog.findMatchingMfs(initialCountry, existingAccount.bankOrProvider)
    } else null

    val isExistingInvestment = existingAccount != null && existingAccount.type.isInvestmentOrBusiness
    val matchedExistingSector = if (existingAccount != null && existingAccount.type.isInvestmentOrBusiness) {
        BusinessSectorCatalog.findMatchingSector(existingAccount.bankOrProvider)
    } else null

    val initialCardColor = if (existingAccount != null) {
        Color(existingAccount.colorArgb.toInt())
    } else {
        initialBanks.firstOrNull()?.brandColor ?: CardColorCatalog.swatches.first()
    }

    val initialCustomPickedColor = existingAccount?.let { existing ->
        val savedColor = Color(existing.colorArgb.toInt())
        val matchesPreset = CardColorCatalog.swatches.any { it.toArgb() == savedColor.toArgb() }
        val matchesBrand = (matchedExistingBank?.brandColor?.toArgb() == savedColor.toArgb()) ||
            (matchedExistingMfs?.brandColor?.toArgb() == savedColor.toArgb()) ||
            (matchedExistingSector?.accentColor?.toArgb() == savedColor.toArgb())
        if (!matchesPreset && !matchesBrand && existing.type != AccountType.CASH) savedColor else null
    }

    val initialBankSubtype = if (existingAccount != null && existingAccount.type == AccountType.DEBIT_BANK) {
        BankSubtype.fromStored(existingAccount.accountSubtype) ?: BankSubtype.SALARY
    } else {
        BankSubtype.SALARY
    }
    val initialMfsSubtype = if (existingAccount != null && existingAccount.type.isWallet) {
        MfsSubtype.fromStored(existingAccount.accountSubtype) ?: MfsSubtype.PERSONAL
    } else {
        MfsSubtype.PERSONAL
    }
    val hasStoredPattern = existingAccount != null && existingAccount.cardPattern.isNotBlank()
    val initialCardPattern = if (existingAccount != null && existingAccount.cardPattern.isNotBlank()) {
        CardPatternTheme.fromStored(existingAccount.cardPattern, existingAccount.type)
    } else {
        CardPatternTheme.defaultFor(initialType)
    }

    val initialNetwork = CardNetwork.entries.firstOrNull {
        existingAccount?.cardNetwork?.equals(it.label, ignoreCase = true) == true
    } ?: CardNetwork.VISA

    val initialBalanceText = existingAccount?.let {
        if (it.balance == 0.0) "" else it.balance.toBigDecimal().stripTrailingZeros().toPlainString()
    } ?: ""
    val initialCreditLimitText = existingAccount?.takeIf { it.creditLimit > 0.0 }?.creditLimit
        ?.toBigDecimal()?.stripTrailingZeros()?.toPlainString()
        ?: if (existingAccount != null && existingAccount.type == AccountType.CREDIT_CARD) "" else "100000"
    val resolvedInitialCurrency = if (existingAccount != null) {
        AppCurrency.fromCode(existingAccount.currencyCode)
    } else {
        initialCountry.suggestedCurrency
    }
    val initialMultiCurrency = existingAccount?.hasActiveMultiCurrency == true
    val defaultSecondaryCurrency = if (resolvedInitialCurrency.code != AppCurrency.USD.code) {
        AppCurrency.USD
    } else {
        AppCurrency.EUR
    }
    val initialSecondaryCurrency = existingAccount?.effectiveSecondaryCurrencyCode
        ?.takeIf { it.isNotBlank() }
        ?.let { AppCurrency.fromCodeOrNull(it) }
        ?: defaultSecondaryCurrency
    val initialSecondaryBalanceText = existingAccount
        ?.takeIf { it.hasActiveMultiCurrency && it.secondaryBalance > 0.0 }
        ?.secondaryBalance?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: ""
    val initialSecondaryCreditLimitText = existingAccount
        ?.takeIf { it.hasActiveMultiCurrency && it.secondaryCreditLimit > 0.0 }
        ?.secondaryCreditLimit?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: ""

    return WizardInitialSnapshot(
        existingId = existingAccount?.id ?: 0L,
        initialCountry = initialCountry,
        initialType = initialType,
        initialBank = when {
            matchedExistingBank != null -> matchedExistingBank
            isExistingBank -> null
            else -> initialBanks.firstOrNull()
        },
        initialManualCustomBank = if (isExistingBank) matchedExistingBank == null else initialBanks.isEmpty(),
        initialCustomBankName = if (existingAccount != null && isExistingBank && matchedExistingBank == null) existingAccount.bankOrProvider else "",
        initialMfs = when {
            matchedExistingMfs != null -> matchedExistingMfs
            isExistingMfs -> null
            else -> initialMfsList.firstOrNull()
        },
        initialManualCustomMfs = if (isExistingMfs) matchedExistingMfs == null else initialMfsList.isEmpty(),
        initialCustomMfsName = if (existingAccount != null && isExistingMfs && matchedExistingMfs == null) existingAccount.bankOrProvider else "",
        initialBusinessSector = when {
            matchedExistingSector != null -> matchedExistingSector
            isExistingInvestment -> null
            else -> BusinessSectorCatalog.presetsFor(initialType).first()
        },
        initialManualCustomSector = isExistingInvestment && matchedExistingSector == null,
        initialCustomSectorName = if (existingAccount != null && isExistingInvestment && matchedExistingSector == null) existingAccount.bankOrProvider else "",
        initialInvestmentReferenceNote = if (existingAccount != null && isExistingInvestment) existingAccount.accountSubtype else "",
        initialCardColor = initialCardColor,
        initialCustomPickedColor = initialCustomPickedColor,
        initialHasManualColorOverride = existingAccount != null,
        initialCurrency = resolvedInitialCurrency,
        initialBankSubtype = initialBankSubtype,
        initialMfsSubtype = initialMfsSubtype,
        initialCardPattern = initialCardPattern,
        initialManualPatternOverride = hasStoredPattern,
        initialNetwork = initialNetwork,
        initialCustomName = existingAccount?.name ?: "",
        initialDigitsOrMobile = existingAccount?.accountNumberLast4 ?: "",
        initialBalanceText = initialBalanceText,
        initialCreditLimitText = initialCreditLimitText,
        initialMultiCurrency = initialMultiCurrency,
        initialSecondaryCurrency = initialSecondaryCurrency,
        initialSecondaryBalanceText = initialSecondaryBalanceText,
        initialSecondaryCreditLimitText = initialSecondaryCreditLimitText
    )
}

private fun resolveAutoDetectedBrandColor(
    selectedType: AccountType,
    selectedBank: InternationalBank?,
    isManualCustomBank: Boolean,
    customBankName: String,
    selectedMfs: InternationalMfsProvider?,
    isManualCustomMfs: Boolean,
    customMfsName: String,
    selectedCountry: AppCountry,
    language: AppLanguage
): DetectedBrandColor? = when (selectedType) {
    AccountType.DEBIT_BANK, AccountType.CREDIT_CARD, AccountType.PREPAID_CARD -> {
        if (!isManualCustomBank && selectedBank != null) {
            DetectedBrandColor(selectedBank.brandColor, selectedBank.label(language))
        } else {
            BankCardColorDetector.detectForBankName(customBankName, selectedCountry)
        }
    }
    AccountType.MFS, AccountType.DIGITAL_WALLET -> {
        if (!isManualCustomMfs && selectedMfs != null) {
            DetectedBrandColor(selectedMfs.brandColor, selectedMfs.label(language))
        } else {
            BankCardColorDetector.detectForMfsName(customMfsName, selectedCountry)
        }
    }
    else -> null
}

private class AddAccountWizardState(
    private val init: WizardInitialSnapshot,
    private val defaultCurrencyCode: String
) {
    var selectedType by mutableStateOf(init.initialType)
    var selectedCountry by mutableStateOf(init.initialCountry)
    var selectedBank by mutableStateOf(init.initialBank)
    var isManualCustomBank by mutableStateOf(init.initialManualCustomBank)
    var customBankName by mutableStateOf(init.initialCustomBankName)

    var selectedMfs by mutableStateOf(init.initialMfs)
    var isManualCustomMfs by mutableStateOf(init.initialManualCustomMfs)
    var customMfsName by mutableStateOf(init.initialCustomMfsName)

    var selectedBusinessSector by mutableStateOf(init.initialBusinessSector)
    var isManualCustomSector by mutableStateOf(init.initialManualCustomSector)
    var customSectorName by mutableStateOf(init.initialCustomSectorName)
    var investmentReferenceNote by mutableStateOf(init.initialInvestmentReferenceNote)

    var selectedCardColor by mutableStateOf(init.initialCardColor)
    var customPickedColor by mutableStateOf(init.initialCustomPickedColor)
    var showCustomColorPicker by mutableStateOf(false)
    var showColorPaletteSheet by mutableStateOf(false)
    var showBankPicker by mutableStateOf(false)
    var showMfsPicker by mutableStateOf(false)
    var hasManualColorOverride by mutableStateOf(init.initialHasManualColorOverride)

    var selectedCurrency by mutableStateOf(init.initialCurrency)
    var showCountryPicker by mutableStateOf(false)

    var bankSubtype by mutableStateOf(init.initialBankSubtype)
    var mfsSubtype by mutableStateOf(init.initialMfsSubtype)
    var cardPattern by mutableStateOf(init.initialCardPattern)
    var hasManualPatternOverride by mutableStateOf(init.initialManualPatternOverride)

    var selectedNetwork by mutableStateOf(init.initialNetwork)
    var customName by mutableStateOf(init.initialCustomName)
    var digitsOrMobile by mutableStateOf(init.initialDigitsOrMobile)
    var balanceText by mutableStateOf(init.initialBalanceText)
    var creditLimitText by mutableStateOf(init.initialCreditLimitText)
    var isMultiCurrency by mutableStateOf(init.initialMultiCurrency)
    var secondaryCardCurrency by mutableStateOf(init.initialSecondaryCurrency)
    var secondaryBalanceText by mutableStateOf(init.initialSecondaryBalanceText)
    var secondaryCreditLimitText by mutableStateOf(init.initialSecondaryCreditLimitText)

    private fun ensureDistinctSecondaryCurrency() {
        if (secondaryCardCurrency.code.equals(selectedCurrency.code, ignoreCase = true)) {
            secondaryCardCurrency = if (selectedCurrency.code != AppCurrency.USD.code) {
                AppCurrency.USD
            } else {
                AppCurrency.EUR
            }
        }
    }

    fun toggleMultiCurrency(enabled: Boolean) {
        isMultiCurrency = enabled
        if (enabled) {
            ensureDistinctSecondaryCurrency()
        }
    }

    fun selectPattern(pattern: CardPatternTheme) {
        cardPattern = pattern
        hasManualPatternOverride = true
    }

    fun applySelectedCountry(country: AppCountry) {
        selectedCountry = country
        selectedCurrency = country.suggestedCurrency
        ensureDistinctSecondaryCurrency()

        val countryBanks = InternationalBankCatalog.banksForCountry(country)
        if (countryBanks.isNotEmpty()) {
            isManualCustomBank = false
            selectedBank = countryBanks.first()
        } else {
            isManualCustomBank = true
            selectedBank = null
        }

        val countryMfs = InternationalMfsCatalog.providersForCountry(country)
        if (countryMfs.isNotEmpty()) {
            isManualCustomMfs = false
            selectedMfs = countryMfs.first()
        } else {
            isManualCustomMfs = true
            selectedMfs = null
        }

        hasManualColorOverride = false
        selectedCardColor = when (selectedType) {
            AccountType.MFS, AccountType.DIGITAL_WALLET ->
                countryMfs.firstOrNull()?.brandColor ?: CardColorCatalog.swatches.first()
            AccountType.DEBIT_BANK, AccountType.CREDIT_CARD, AccountType.PREPAID_CARD ->
                countryBanks.firstOrNull()?.brandColor ?: CardColorCatalog.swatches.first()
            AccountType.INVESTMENT, AccountType.BUSINESS ->
                selectedBusinessSector?.accentColor ?: BusinessSectorCatalog.presetsFor(selectedType).first().accentColor
            AccountType.CASH -> defaultColorForCash()
        }
    }

    fun selectAccountType(type: AccountType) {
        selectedType = type
        if (!hasManualPatternOverride) {
            cardPattern = CardPatternTheme.defaultFor(type)
        }
        selectedCurrency = when (type) {
            AccountType.CASH,
            AccountType.MFS,
            AccountType.DIGITAL_WALLET,
            AccountType.DEBIT_BANK,
            AccountType.CREDIT_CARD,
            AccountType.PREPAID_CARD -> selectedCountry.suggestedCurrency
            AccountType.INVESTMENT,
            AccountType.BUSINESS -> AppCurrency.fromCodeOrNull(defaultCurrencyCode)
                ?: selectedCountry.suggestedCurrency
        }
        ensureDistinctSecondaryCurrency()
        when (type) {
            AccountType.MFS, AccountType.DIGITAL_WALLET -> {
                val countryMfs = InternationalMfsCatalog.providersForCountry(selectedCountry)
                if (selectedMfs == null && !isManualCustomMfs) {
                    selectedMfs = countryMfs.firstOrNull()
                }
                if (!hasManualColorOverride) {
                    selectedMfs?.let { selectedCardColor = it.brandColor }
                }
            }
            AccountType.DEBIT_BANK, AccountType.CREDIT_CARD, AccountType.PREPAID_CARD -> {
                if (!hasManualColorOverride) {
                    selectedBank?.let { selectedCardColor = it.brandColor }
                }
            }
            AccountType.INVESTMENT, AccountType.BUSINESS -> {
                val availableSectors = BusinessSectorCatalog.presetsFor(type)
                if (!isManualCustomSector &&
                    (selectedBusinessSector == null || availableSectors.none { it.id == selectedBusinessSector?.id })
                ) {
                    selectedBusinessSector = availableSectors.first()
                }
                if (!hasManualColorOverride) {
                    selectedBusinessSector?.let { selectedCardColor = it.accentColor }
                }
            }
            AccountType.CASH -> Unit
        }
    }

    fun updateCustomBankName(next: String) {
        val trimmed = next.take(60)
        customBankName = trimmed
        BankCardColorDetector.detectForBankName(trimmed, selectedCountry)?.let { detected ->
            if (!hasManualColorOverride) {
                selectedCardColor = detected.color
            }
        }
    }

    fun updateCustomMfsName(next: String) {
        val trimmed = next.take(60)
        customMfsName = trimmed
        BankCardColorDetector.detectForMfsName(trimmed, selectedCountry)?.let { detected ->
            if (!hasManualColorOverride) {
                selectedCardColor = detected.color
            }
        }
    }

    fun selectBusinessSector(sector: BusinessSectorPreset) {
        isManualCustomSector = false
        selectedBusinessSector = sector
        selectedCardColor = sector.accentColor
    }

    fun selectBankFromPicker(bank: InternationalBank, bankCountry: AppCountry) {
        selectedCountry = bankCountry
        selectedCurrency = bank.defaultCurrency
        ensureDistinctSecondaryCurrency()
        isManualCustomBank = false
        selectedBank = bank
        hasManualColorOverride = false
        selectedCardColor = bank.brandColor
        showBankPicker = false
    }

    fun selectManualBank() {
        isManualCustomBank = true
        BankCardColorDetector.detectForBankName(customBankName, selectedCountry)?.let { detected ->
            if (!hasManualColorOverride) {
                selectedCardColor = detected.color
            }
        }
        showBankPicker = false
    }

    fun selectMfsFromPicker(provider: InternationalMfsProvider, providerCountry: AppCountry) {
        selectedCountry = providerCountry
        selectedCurrency = providerCountry.suggestedCurrency
        isManualCustomMfs = false
        selectedMfs = provider
        hasManualColorOverride = false
        selectedCardColor = provider.brandColor
        showMfsPicker = false
    }

    fun selectColorPreset(swatch: Color) {
        selectedCardColor = swatch
        hasManualColorOverride = true
        showColorPaletteSheet = false
    }

    fun selectCustomColorSwatch(customColor: Color) {
        if (selectedCardColor.toArgb() == customColor.toArgb()) {
            showColorPaletteSheet = false
            showCustomColorPicker = true
        } else {
            selectedCardColor = customColor
            hasManualColorOverride = true
            showColorPaletteSheet = false
        }
    }

    fun resetToAutoColor(autoDetected: DetectedBrandColor?) {
        autoDetected?.let { detected ->
            selectedCardColor = detected.color
            hasManualColorOverride = false
        }
        showColorPaletteSheet = false
    }

    fun applyCustomColor(chosenColor: Color) {
        selectedCardColor = chosenColor
        hasManualColorOverride = true
        customPickedColor = if (CardColorCatalog.swatches.none { it.toArgb() == chosenColor.toArgb() }) {
            chosenColor
        } else {
            null
        }
        showCustomColorPicker = false
    }

    fun resolveProvider(language: AppLanguage): String {
        val manualFallbackLabel = if (language == AppLanguage.BN) "কাস্টম ব্যাংক" else "Custom Bank"
        val manualMfsFallbackLabel = if (language == AppLanguage.BN) "কাস্টম ওয়ালেট" else "Custom Wallet"
        val manualSectorFallbackLabel = if (selectedType == AccountType.BUSINESS) {
            if (language == AppLanguage.BN) "কাস্টম বিজনেস" else "Custom Business"
        } else {
            if (language == AppLanguage.BN) "কাস্টম ইনভেস্টমেন্ট" else "Custom Investment"
        }
        return when (selectedType) {
            AccountType.DEBIT_BANK, AccountType.CREDIT_CARD, AccountType.PREPAID_CARD -> {
                val bank = selectedBank
                if (isManualCustomBank || bank == null) {
                    customBankName.trim().ifBlank { manualFallbackLabel }
                } else {
                    bank.label(language)
                }
            }
            AccountType.MFS, AccountType.DIGITAL_WALLET -> {
                val mfs = selectedMfs
                if (isManualCustomMfs || mfs == null) {
                    customMfsName.trim().ifBlank { manualMfsFallbackLabel }
                } else {
                    mfs.label(language)
                }
            }
            AccountType.INVESTMENT, AccountType.BUSINESS -> {
                val sector = selectedBusinessSector
                if (isManualCustomSector || sector == null) {
                    customSectorName.trim().ifBlank { manualSectorFallbackLabel }
                } else {
                    sector.label(language)
                }
            }
            AccountType.CASH -> if (language == AppLanguage.BN) "নগদ টাকা" else "Physical Cash"
        }
    }

    fun resolveSubtype(language: AppLanguage): String = when (selectedType) {
        AccountType.DEBIT_BANK -> CountryBankingSubtypes.localizedLabel(bankSubtype, language, selectedCountry)
        AccountType.MFS, AccountType.DIGITAL_WALLET -> mfsSubtype.label(language)
        AccountType.INVESTMENT, AccountType.BUSINESS -> investmentReferenceNote.trim().take(80)
        else -> ""
    }

    fun resolveNetwork(): String = if (selectedType.isBankOrCard) {
        selectedNetwork.label
    } else ""

    fun resolveDefaultTitle(language: AppLanguage): String = AccountNameResolver.defaultAccountName(
        type = selectedType,
        bankOrProvider = resolveProvider(language),
        accountSubtype = resolveSubtype(language),
        cardNetwork = resolveNetwork(),
        currencyCode = selectedCurrency.code,
        language = language
    )

    fun buildPreviewAccount(language: AppLanguage, defaultTitle: String): AccountEntity {
        val previewColor = if (selectedType == AccountType.CASH) {
            defaultColorForCash()
        } else {
            selectedCardColor
        }
        val parsedBalance = (balanceText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        val parsedLimit = (creditLimitText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        val multiEnabled = isMultiCurrency &&
            (selectedType == AccountType.CREDIT_CARD || selectedType == AccountType.PREPAID_CARD)
        val resolvedSecondaryCode = if (multiEnabled) {
            if (secondaryCardCurrency.code.equals(selectedCurrency.code, ignoreCase = true)) {
                if (selectedCurrency.code != AppCurrency.USD.code) AppCurrency.USD.code else AppCurrency.EUR.code
            } else {
                secondaryCardCurrency.code
            }
        } else {
            ""
        }
        val parsedSecondaryBalance = if (multiEnabled) {
            (secondaryBalanceText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        } else {
            0.0
        }
        val parsedSecondaryLimit = if (multiEnabled && selectedType == AccountType.CREDIT_CARD) {
            (secondaryCreditLimitText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        } else {
            0.0
        }
        val trimmedCustomName = customName.trim()
        return AccountEntity(
            id = init.existingId,
            name = trimmedCustomName.ifBlank { defaultTitle },
            type = selectedType,
            balance = parsedBalance,
            creditLimit = if (selectedType == AccountType.CREDIT_CARD) parsedLimit else 0.0,
            bankOrProvider = resolveProvider(language),
            accountSubtype = resolveSubtype(language),
            cardNetwork = resolveNetwork(),
            accountNumberLast4 = when (selectedType) {
                AccountType.CASH -> selectedCurrency.code
                AccountType.INVESTMENT, AccountType.BUSINESS -> ""
                else -> digitsOrMobile.trim().ifBlank {
                    when (selectedType) {
                        AccountType.MFS -> if (selectedCountry.code == "BD") "017XX-XXXX" else selectedCountry.code
                        AccountType.DIGITAL_WALLET -> selectedCountry.code
                        else -> "4829"
                    }
                }
            },
            colorArgb = previewColor.toArgb().toLong() and 0xFFFFFFFFL,
            currencyCode = selectedCurrency.code,
            cardPattern = if (selectedType == AccountType.CASH || selectedType.isInvestmentOrBusiness) {
                ""
            } else {
                cardPattern.id
            },
            isMultiCurrency = multiEnabled,
            secondaryCurrencyCode = resolvedSecondaryCode,
            secondaryBalance = parsedSecondaryBalance,
            secondaryCreditLimit = parsedSecondaryLimit
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WizardBankSubtypeSelectorSection(
    heading: String,
    selectedCountry: AppCountry,
    selectedSubtype: BankSubtype,
    language: AppLanguage,
    onSelectSubtype: (BankSubtype) -> Unit
) {
    val countryBankSubtypes = remember(selectedCountry) {
        CountryBankingSubtypes.optionsForCountry(selectedCountry)
    }
    Text(
        text = heading,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wizard_bank_subtype_wrap"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        countryBankSubtypes.forEach { subtype ->
            FilterChip(
                selected = selectedSubtype == subtype,
                onClick = { onSelectSubtype(subtype) },
                label = {
                    Text(
                        CountryBankingSubtypes.localizedLabel(
                            subtype = subtype,
                            language = language,
                            country = selectedCountry
                        )
                    )
                },
                modifier = Modifier.testTag("wizard_bank_subtype_${subtype.name}")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WizardMfsSubtypeSelectorSection(
    selectedCountry: AppCountry,
    selectedMfsSubtype: MfsSubtype,
    language: AppLanguage,
    isDigitalWallet: Boolean = false,
    onSelectMfsSubtype: (MfsSubtype) -> Unit
) {
    val countryMfsSubtypes = remember(selectedCountry) {
        MfsSubtype.optionsForCountry(selectedCountry)
    }
    Text(
        text = if (isDigitalWallet) {
            if (language.isBangla) {
                "ডিজিটাল ওয়ালেটের ধরন (Wallet Sub-Category)"
            } else {
                "Digital Wallet Type"
            }
        } else {
            if (language.isBangla) {
                "এমএফএস অ্যাকাউন্টের ধরন (MFS Sub-Category)"
            } else {
                "MFS Account Type"
            }
        },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wizard_mfs_subtype_wrap"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        countryMfsSubtypes.forEach { mfsSub ->
            FilterChip(
                selected = selectedMfsSubtype == mfsSub,
                onClick = { onSelectMfsSubtype(mfsSub) },
                label = { Text(mfsSub.label(language)) },
                modifier = Modifier.testTag("wizard_mfs_subtype_${mfsSub.id}")
            )
        }
    }
}

