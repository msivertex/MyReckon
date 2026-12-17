package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppCountry
import com.example.data.model.CardColorCatalog
import com.example.data.model.InternationalBank
import com.example.data.model.InternationalBankCatalog
import com.example.data.model.InternationalMfsCatalog
import com.example.data.model.InternationalMfsProvider
import com.example.localization.AppLanguage
import com.example.localization.BdtFormatter
import com.example.ui.components.CardColorMath
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCrystalColors
import java.util.Locale

data class DetectedBrandColor(
    val color: Color,
    val matchedLabel: String
)

/**
 * Automatically detects brand-matched card colors for built-in or manually typed bank and MFS
 * institution names under the selected country (and globally for multinational institutions).
 */
object BankCardColorDetector {

    private data class BrandKeywordRule(
        val keywords: List<String>,
        val color: Color,
        val displayName: String
    )

    private val globalBrandRules: List<BrandKeywordRule> = listOf(
        // Global & Multinational Banks
        BrandKeywordRule(listOf("hsbc"), Color(0xFFDB0011), "HSBC"),
        BrandKeywordRule(listOf("standard chartered", "scb", "স্ট্যান্ডার্ড চার্টার্ড"), Color(0xFF0F766E), "Standard Chartered"),
        BrandKeywordRule(listOf("citibank", "citi ", "সিটিব্যাংক"), Color(0xFF003B70), "Citibank"),
        BrandKeywordRule(listOf("chase", "jpmorgan", "jp morgan"), Color(0xFF117ACA), "Chase"),
        BrandKeywordRule(listOf("bank of america", "bofa"), Color(0xFFC41230), "Bank of America"),
        BrandKeywordRule(listOf("wells fargo"), Color(0xFFB91C1C), "Wells Fargo"),
        BrandKeywordRule(listOf("barclays"), Color(0xFF0284C7), "Barclays"),
        BrandKeywordRule(listOf("lloyds"), Color(0xFF006A4D), "Lloyds"),
        BrandKeywordRule(listOf("natwest"), Color(0xFF5B21B6), "NatWest"),
        BrandKeywordRule(listOf("santander"), Color(0xFFDC2626), "Santander"),
        BrandKeywordRule(listOf("deutsche bank"), Color(0xFF1E3A8A), "Deutsche Bank"),
        BrandKeywordRule(listOf("ing bank", "ing "), Color(0xFFEA580C), "ING"),
        BrandKeywordRule(listOf("bnp paribas"), Color(0xFF047857), "BNP Paribas"),
        BrandKeywordRule(listOf("dbs", "posb"), Color(0xFFB91C1C), "DBS"),
        BrandKeywordRule(listOf("ocbc"), Color(0xFFDC2626), "OCBC"),
        BrandKeywordRule(listOf("uob"), Color(0xFF1E3A8A), "UOB"),
        BrandKeywordRule(listOf("maybank"), Color(0xFFD97706), "Maybank"),
        BrandKeywordRule(listOf("cimb"), Color(0xFF991B1B), "CIMB"),
        BrandKeywordRule(listOf("public bank"), Color(0xFFB91C1C), "Public Bank"),
        BrandKeywordRule(listOf("rhb"), Color(0xFF0284C7), "RHB"),
        BrandKeywordRule(listOf("amex", "american express"), Color(0xFF0284C7), "American Express"),

        // Middle East / GCC Banks
        BrandKeywordRule(listOf("nbk", "national bank of kuwait", "ন্যাশনাল ব্যাংক অফ কুয়েত"), Color(0xFF0B3D91), "NBK"),
        BrandKeywordRule(listOf("kfh", "kuwait finance house", "কুয়েত ফাইন্যান্স হাউস", "بيت التمويل"), Color(0xFF047857), "KFH"),
        BrandKeywordRule(listOf("boubyan", "বুবিয়ান"), Color(0xFFDC2626), "Boubyan Bank"),
        BrandKeywordRule(listOf("burgan", "বুরগান"), Color(0xFF1D4ED8), "Burgan Bank"),
        BrandKeywordRule(listOf("gulf bank", "গাল্ফ ব্যাংক"), Color(0xFFB91C1C), "Gulf Bank"),
        BrandKeywordRule(listOf("warba", "ওয়ারবা"), Color(0xFF4F46E5), "Warba Bank"),
        BrandKeywordRule(listOf("al rajhi", "alrajhi", "আল রাজি", "الراجحي"), Color(0xFF1E3A8A), "Al Rajhi Bank"),
        BrandKeywordRule(listOf("snb", "saudi national bank", "alahli", "الأهلي"), Color(0xFF047857), "SNB"),
        BrandKeywordRule(listOf("riyad bank", "রিয়াদ ব্যাংক"), Color(0xFF0D9488), "Riyad Bank"),
        BrandKeywordRule(listOf("alinma", "আল-ইনমা"), Color(0xFF78350F), "Alinma Bank"),
        BrandKeywordRule(listOf("emirates nbd", "enbd"), Color(0xFF1D4ED8), "Emirates NBD"),
        BrandKeywordRule(listOf("fab", "first abu dhabi"), Color(0xFF0F2A5F), "FAB"),
        BrandKeywordRule(listOf("adcb", "abu dhabi commercial"), Color(0xFFBE123C), "ADCB"),
        BrandKeywordRule(listOf("dib", "dubai islamic"), Color(0xFF047857), "Dubai Islamic Bank"),
        BrandKeywordRule(listOf("mashreq"), Color(0xFFEA580C), "Mashreq"),
        BrandKeywordRule(listOf("qnb", "qatar national"), Color(0xFF7F1D1D), "QNB"),
        BrandKeywordRule(listOf("cbq", "commercial bank of qatar"), Color(0xFF1E3A8A), "CBQ"),
        BrandKeywordRule(listOf("bank muscat"), Color(0xFFB91C1C), "Bank Muscat"),

        // Bangladesh & South Asia Banks
        BrandKeywordRule(listOf("islami bank", "ibbl", "ইসলামী ব্যাংক", "ইসলামি ব্যাংক"), Color(0xFF15803D), "Islami Bank"),
        BrandKeywordRule(listOf("brac bank", "ব্র্যাক ব্যাংক", "ব্রাক ব্যাংক"), Color(0xFF0284C7), "BRAC Bank"),
        BrandKeywordRule(listOf("dutch-bangla", "dutch bangla", "dbbl", "ডাচ-বাংলা", "ডাচ বাংলা"), Color(0xFF065F46), "Dutch-Bangla Bank"),
        BrandKeywordRule(listOf("city bank", "সিটি ব্যাংক"), Color(0xFFB91C1C), "City Bank"),
        BrandKeywordRule(listOf("eastern bank", "ebl", "ইস্টার্ন ব্যাংক"), Color(0xFFB45309), "Eastern Bank"),
        BrandKeywordRule(listOf("sonali bank", "সোনালী ব্যাংক"), Color(0xFF047857), "Sonali Bank"),
        BrandKeywordRule(listOf("trust bank", "ট্রাস্ট ব্যাংক"), Color(0xFF166534), "Trust Bank"),
        BrandKeywordRule(listOf("prime bank", "প্রাইম ব্যাংক"), Color(0xFF0F766E), "Prime Bank"),
        BrandKeywordRule(listOf("pubali bank", "পূবালী ব্যাংক"), Color(0xFF15803D), "Pubali Bank"),
        BrandKeywordRule(listOf("agrani bank", "অগ্রণী ব্যাংক"), Color(0xFF059669), "Agrani Bank"),
        BrandKeywordRule(listOf("janata bank", "জনতা ব্যাংক"), Color(0xFF047857), "Janata Bank"),
        BrandKeywordRule(listOf("rupali bank", "রূপালী ব্যাংক"), Color(0xFF1E3A8A), "Rupali Bank"),
        BrandKeywordRule(listOf("ucb", "united commercial", "ইউসিবি"), Color(0xFFBE123C), "UCB"),
        BrandKeywordRule(listOf("mtb", "mutual trust", "মিউচুয়াল ট্রাস্ট"), Color(0xFF1D4ED8), "MTB"),
        BrandKeywordRule(listOf("bank asia", "ব্যাংক এশিয়া", "ব্যাংক এশিয়া"), Color(0xFF0369A1), "Bank Asia"),
        BrandKeywordRule(listOf("dhaka bank", "ঢাকা ব্যাংক"), Color(0xFF0F766E), "Dhaka Bank"),
        BrandKeywordRule(listOf("ab bank", "এবি ব্যাংক"), Color(0xFFBE123C), "AB Bank"),
        BrandKeywordRule(listOf("exim bank", "এক্সিম ব্যাংক"), Color(0xFF047857), "EXIM Bank"),
        BrandKeywordRule(listOf("al-arafah", "al arafah", "আল-আরাফাহ"), Color(0xFF15803D), "Al-Arafah Islami Bank"),
        BrandKeywordRule(listOf("shahjalal", "শাহজালাল"), Color(0xFF065F46), "Shahjalal Islami Bank"),
        BrandKeywordRule(listOf("jamuna bank", "যমুনা ব্যাংক"), Color(0xFF1E40AF), "Jamuna Bank"),
        BrandKeywordRule(listOf("southeast bank", "সাউথইস্ট"), Color(0xFF7C2D12), "Southeast Bank"),
        BrandKeywordRule(listOf("hdfc"), Color(0xFF004C8F), "HDFC Bank"),
        BrandKeywordRule(listOf("sbi", "state bank of india"), Color(0xFF1D4ED8), "SBI"),
        BrandKeywordRule(listOf("icici"), Color(0xFFC2410C), "ICICI Bank"),
        BrandKeywordRule(listOf("axis bank"), Color(0xFF97144D), "Axis Bank"),
        BrandKeywordRule(listOf("kotak"), Color(0xFFDC2626), "Kotak Mahindra"),

        // Popular MFS / Digital Wallets
        BrandKeywordRule(listOf("bkash", "বিকাশ"), Color(0xFFE2136E), "bKash"),
        BrandKeywordRule(listOf("nagad", "নগদ"), Color(0xFFF26522), "Nagad"),
        BrandKeywordRule(listOf("rocket", "রকেট"), Color(0xFF8E24AA), "Rocket"),
        BrandKeywordRule(listOf("upay", "উপায়", "উপায়"), Color(0xFF0284C7), "Upay"),
        BrandKeywordRule(listOf("cellfin", "সেলফিন"), Color(0xFF15803D), "CellFin"),
        BrandKeywordRule(listOf("stc pay", "stcpay", "এসটিসি পে"), Color(0xFF6D28D9), "stc pay"),
        BrandKeywordRule(listOf("urpay"), Color(0xFF1D4ED8), "urpay"),
        BrandKeywordRule(listOf("knet", "কেনেট"), Color(0xFF0369A1), "KNET"),
        BrandKeywordRule(listOf("weyay", "ওয়েই"), Color(0xFF0D9488), "Weyay"),
        BrandKeywordRule(listOf("phonepe"), Color(0xFF5F259F), "PhonePe"),
        BrandKeywordRule(listOf("paytm"), Color(0xFF0284C7), "Paytm"),
        BrandKeywordRule(listOf("google pay", "gpay"), Color(0xFF1A73E8), "Google Pay"),
        BrandKeywordRule(listOf("apple pay", "apple cash"), Color(0xFF1E293B), "Apple Pay"),
        BrandKeywordRule(listOf("paypal"), Color(0xFF003087), "PayPal"),
        BrandKeywordRule(listOf("revolut"), Color(0xFF111827), "Revolut"),
        BrandKeywordRule(listOf("wise"), Color(0xFF15803D), "Wise"),
        BrandKeywordRule(listOf("monzo"), Color(0xFFFB7185), "Monzo")
    )

    fun detectForBankName(rawName: String, country: AppCountry): DetectedBrandColor? {
        val needle = rawName.trim()
        if (needle.length < 2) return null

        // 1. Prefer exact or partial match within the selected country's bank directory
        InternationalMfsCatalog.findMatchingBank(country, needle)?.let { bank ->
            return DetectedBrandColor(color = bank.brandColor, matchedLabel = bank.en)
        }

        // 2. Match against all international catalog banks (multinational banks across regions)
        val norm = needle.lowercase(Locale.ROOT)
        InternationalBankCatalog.all.firstOrNull { bank ->
            bank.en.equals(needle, ignoreCase = true) ||
                bank.bn.equals(needle, ignoreCase = true) ||
                bank.shortCode.equals(needle, ignoreCase = true) ||
                (bank.en.length >= 4 && norm.contains(bank.en.lowercase(Locale.ROOT))) ||
                (bank.bn.length >= 3 && norm.contains(bank.bn.lowercase(Locale.ROOT)))
        }?.let { bank ->
            return DetectedBrandColor(color = bank.brandColor, matchedLabel = bank.en)
        }

        // 3. Match against global & regional bank brand color keyword rules
        globalBrandRules.firstOrNull { rule ->
            rule.keywords.any { kw -> norm.contains(kw) }
        }?.let { rule ->
            return DetectedBrandColor(color = rule.color, matchedLabel = rule.displayName)
        }

        return null
    }

    fun detectForMfsName(rawName: String, country: AppCountry): DetectedBrandColor? {
        val needle = rawName.trim()
        if (needle.length < 2) return null

        InternationalMfsCatalog.findMatchingMfs(country, needle)?.let { provider ->
            return DetectedBrandColor(color = provider.brandColor, matchedLabel = provider.en)
        }

        val norm = needle.lowercase(Locale.ROOT)
        InternationalMfsCatalog.allProviders().firstOrNull { provider ->
            provider.en.equals(needle, ignoreCase = true) ||
                provider.bn.equals(needle, ignoreCase = true) ||
                (provider.en.length >= 4 && norm.contains(provider.en.lowercase(Locale.ROOT)))
        }?.let { provider ->
            return DetectedBrandColor(color = provider.brandColor, matchedLabel = provider.en)
        }

        globalBrandRules.firstOrNull { rule ->
            rule.keywords.any { kw -> norm.contains(kw) }
        }?.let { rule ->
            return DetectedBrandColor(color = rule.color, matchedLabel = rule.displayName)
        }

        return null
    }
}

/**
 * Clean arrow-tab selector card for Bank selection inside the New Account Wizard.
 * Replaces horizontal swipeable bank pills so users never trigger accidental horizontal back gestures.
 */
@Composable
internal fun WizardBankSelectorCard(
    selectedCountry: AppCountry,
    selectedBank: InternationalBank?,
    isManualCustomBank: Boolean,
    customBankName: String,
    language: AppLanguage,
    onOpenPicker: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla

    Text(
        text = selectedCountry.bankSelectionHeading(language),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wizard_bank_section_heading")
    )

    val titleText = when {
        isManualCustomBank -> customBankName.trim().ifBlank {
            if (isBn) "ম্যানুয়াল / কাস্টম ব্যাংক" else "Manual / Custom Bank"
        }
        selectedBank != null -> selectedBank.label(language)
        else -> if (isBn) "ব্যাংক নির্বাচন করুন" else "Select Bank"
    }
    val subtitleText = when {
        isManualCustomBank -> if (isBn) {
            "${selectedCountry.flag} কাস্টম ব্যাংক • ট্যাপ করে পরিবর্তন করুন"
        } else {
            "${selectedCountry.flag} Custom Bank • Tap to change"
        }
        selectedBank != null -> {
            "${selectedCountry.flag} ${selectedBank.shortCode} • ${selectedBank.defaultCurrency.code}"
        }
        else -> "${selectedCountry.flag} ${selectedCountry.label(language)} • ${selectedCountry.suggestedCurrency.code}"
    }
    val badgeColor = if (!isManualCustomBank && selectedBank != null) {
        selectedBank.brandColor
    } else {
        MaterialTheme.colorScheme.primary
    }

    Surface(
        color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, crystal.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenPicker)
            .testTag("wizard_bank_selector_card")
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
                        .background(badgeColor.copy(alpha = if (crystal.isDark) 0.28f else 0.16f))
                        .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = if (crystal.isDark) {
                            CardColorMath.contrastForegroundFor(Color(0xFF161C2B))
                        } else {
                            badgeColor
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = if (isBn) "ব্যাংক নির্বাচন করুন" else "Select Bank",
                tint = crystal.mutedText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Searchable bottom sheet picker for Bank selection supporting the active country as well as
 * browsing across all supported countries, plus a Manual / Custom Bank option.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppBankPickerSheet(
    selectedCountry: AppCountry,
    selectedBank: InternationalBank?,
    isManualCustomBank: Boolean,
    language: AppLanguage,
    onSelectBank: (InternationalBank, AppCountry) -> Unit,
    onSelectManual: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla

    var query by remember { mutableStateOf("") }
    var showAllCountries by remember { mutableStateOf(false) }

    val countryBanks = remember(selectedCountry) {
        InternationalBankCatalog.banksForCountry(selectedCountry)
    }
    val allBanks = remember {
        InternationalBankCatalog.all
    }

    val filteredBanks = remember(query, showAllCountries, countryBanks, allBanks, language) {
        val base = if (showAllCountries) allBanks else countryBanks
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) {
            base
        } else {
            val localMatches = base.filter { b ->
                b.en.lowercase(Locale.ROOT).contains(q) ||
                    b.bn.lowercase(Locale.ROOT).contains(q) ||
                    b.shortCode.lowercase(Locale.ROOT).contains(q) ||
                    b.country.label(AppLanguage.EN).lowercase(Locale.ROOT).contains(q) ||
                    b.country.label(AppLanguage.BN).lowercase(Locale.ROOT).contains(q) ||
                    b.country.code.lowercase(Locale.ROOT).contains(q)
            }
            if (localMatches.isNotEmpty() || showAllCountries) {
                localMatches
            } else {
                allBanks.filter { b ->
                    b.en.lowercase(Locale.ROOT).contains(q) ||
                        b.bn.lowercase(Locale.ROOT).contains(q) ||
                        b.shortCode.lowercase(Locale.ROOT).contains(q) ||
                        b.country.label(AppLanguage.EN).lowercase(Locale.ROOT).contains(q) ||
                        b.country.label(AppLanguage.BN).lowercase(Locale.ROOT).contains(q)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("wizard_bank_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "ব্যাংক নির্বাচন করুন" else "Select Bank",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isBn) {
                            "${selectedCountry.flag} ${selectedCountry.label(language)} ও আন্তর্জাতিক ব্যাংকসমূহ"
                        } else {
                            "${selectedCountry.flag} ${selectedCountry.label(language)} & international banks"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("wizard_bank_picker_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isBn) "বন্ধ করুন" else "Close"
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        if (isBn) "ব্যাংক বা দেশের নাম খুঁজুন (যেমন: City, BRAC, NBK)..."
                        else "Search bank or country (e.g. City, BRAC, NBK)..."
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = crystal.mutedText
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = if (isBn) "মুছুন" else "Clear",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_bank_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showAllCountries,
                    onClick = { showAllCountries = false },
                    label = {
                        Text("${selectedCountry.flag} ${selectedCountry.label(language)}")
                    },
                    modifier = Modifier.testTag("wizard_bank_scope_country")
                )
                FilterChip(
                    selected = showAllCountries,
                    onClick = { showAllCountries = true },
                    label = {
                        Text(
                            if (isBn) "সব দেশ (${BdtFormatter.formatNumber(allBanks.size, language)})"
                            else "All Countries (${allBanks.size})"
                        )
                    },
                    modifier = Modifier.testTag("wizard_bank_scope_all")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .testTag("wizard_bank_picker_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                items(filteredBanks, key = { it.id }) { bank ->
                    val bankCountry = bank.country
                    val isSelected = !isManualCustomBank && selectedBank?.id == bank.id
                    Surface(
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                        } else if (crystal.isDark) {
                            Color(0xFF161C2B)
                        } else {
                            crystal.glassSurfaceElevated
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else crystal.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectBank(bank, bankCountry) }
                            .testTag("wizard_bank_${bank.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(bank.brandColor)
                                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = bank.shortCode.take(2).uppercase(Locale.ROOT),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = CardColorMath.contrastForegroundFor(bank.brandColor)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bank.label(language),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${bankCountry.flag} ${bankCountry.label(language)} • ${bank.shortCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = if (isBn) "নির্বাচিত" else "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "manual_custom_bank") {
                    Surface(
                        color = if (isManualCustomBank) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                        } else if (crystal.isDark) {
                            Color(0xFF161C2B)
                        } else {
                            crystal.glassSurfaceElevated
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isManualCustomBank) 1.5.dp else 1.dp,
                            color = if (isManualCustomBank) MaterialTheme.colorScheme.primary else crystal.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onSelectManual)
                            .testTag("wizard_bank_custom")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isBn) "ম্যানুয়াল / কাস্টম ব্যাংক" else "Manual / Custom Bank",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isBn) "তালিকায় না থাকলে নিজের ব্যাংকের নাম লিখুন"
                                        else "Enter a custom bank or card institution name",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText
                                    )
                                }
                            }
                            if (isManualCustomBank) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = if (isBn) "নির্বাচিত" else "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean arrow-tab selector card for MFS / Digital Wallet selection inside the New Account Wizard.
 * Displays authentic styled brand typography on the left and associated bank/company/status
 * aligned in the right-side column with zero logos, country flags, or redundant country names.
 */
@Composable
internal fun WizardMfsSelectorCard(
    selectedCountry: AppCountry,
    selectedMfs: InternationalMfsProvider?,
    isManualCustomMfs: Boolean,
    customMfsName: String,
    language: AppLanguage,
    onOpenPicker: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla

    Text(
        text = InternationalMfsCatalog.mfsSelectionHeading(selectedCountry, language),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wizard_mfs_section_heading")
    )

    val rightOrgLabel = when {
        isManualCustomMfs -> if (isBn) "কাস্টম ওয়ালেট" else "Custom Wallet"
        selectedMfs != null -> resolveMfsRightColumnLabel(selectedMfs, language)
        else -> ""
    }

    Surface(
        color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, crystal.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenPicker)
            .testTag("wizard_mfs_selector_card")
    ) {
        MfsTwoColumnRowContent(
            leftBrandContent = {
                when {
                    !isManualCustomMfs && selectedMfs != null -> {
                        MfsAuthenticBrandNameText(
                            provider = selectedMfs,
                            language = language,
                            isDarkSurface = crystal.isDark,
                            modifier = Modifier.testTag("wizard_mfs_selector_brand")
                        )
                    }
                    isManualCustomMfs -> {
                        Text(
                            text = customMfsName.trim().ifBlank {
                                if (isBn) "ম্যানুয়াল / কাস্টম ওয়ালেট" else "Manual / Custom Wallet"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("wizard_mfs_selector_brand")
                        )
                    }
                    else -> {
                        Text(
                            text = if (isBn) "ওয়ালেট নির্বাচন করুন" else "Select Wallet / MFS",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = crystal.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("wizard_mfs_selector_brand")
                        )
                    }
                }
            },
            rightOrgLabel = rightOrgLabel,
            rightOrgTag = "wizard_mfs_selector_org",
            trailingContent = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (isBn) "ওয়ালেট নির্বাচন করুন" else "Select MFS or Wallet",
                    tint = crystal.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        )
    }
}

/**
 * Searchable bottom sheet picker for MFS & digital wallets supporting the active country as well as
 * browsing across all supported countries, plus a Manual / Custom Wallet option.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppMfsPickerSheet(
    selectedCountry: AppCountry,
    selectedMfs: InternationalMfsProvider?,
    isManualCustomMfs: Boolean,
    language: AppLanguage,
    onSelectProvider: (InternationalMfsProvider, AppCountry) -> Unit,
    onSelectManual: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla

    var query by remember { mutableStateOf("") }
    var showAllCountries by remember { mutableStateOf(false) }

    val countryProviders = remember(selectedCountry) {
        InternationalMfsCatalog.providersForCountry(selectedCountry)
    }
    val allProviders = remember {
        InternationalMfsCatalog.allProviders()
    }

    val filteredProviders = remember(query, showAllCountries, countryProviders, allProviders, language) {
        val base = if (showAllCountries) allProviders else countryProviders
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) {
            base
        } else {
            val matchesProvider: (InternationalMfsProvider) -> Boolean = { p ->
                val c = AppCountry.fromCode(p.countryCode)
                val resolvedOrg = resolveMfsRightColumnLabel(p, language)
                p.en.lowercase(Locale.ROOT).contains(q) ||
                    p.bn.lowercase(Locale.ROOT).contains(q) ||
                    p.parentBankEn.lowercase(Locale.ROOT).contains(q) ||
                    p.parentBankBn.lowercase(Locale.ROOT).contains(q) ||
                    resolvedOrg.lowercase(Locale.ROOT).contains(q) ||
                    c.label(AppLanguage.EN).lowercase(Locale.ROOT).contains(q) ||
                    c.label(AppLanguage.BN).lowercase(Locale.ROOT).contains(q) ||
                    c.code.lowercase(Locale.ROOT).contains(q)
            }
            // If user types a query while scoped to current country and gets 0 local matches,
            // automatically broaden search across all countries so any global wallet is immediately findable.
            val localMatches = base.filter(matchesProvider)
            if (localMatches.isNotEmpty() || showAllCountries) {
                localMatches
            } else {
                allProviders.filter(matchesProvider)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("wizard_mfs_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "এমএফএস / ডিজিটাল ওয়ালেট" else "MFS / Digital Wallet",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (showAllCountries) {
                            if (isBn) "সব দেশ" else "All Countries"
                        } else {
                            selectedCountry.label(language)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = crystal.mutedText,
                        modifier = Modifier.testTag("wizard_mfs_picker_header_subtitle")
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("wizard_mfs_picker_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isBn) "বন্ধ করুন" else "Close"
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        if (isBn) "ওয়ালেট বা ব্যাংক খুঁজুন (যেমন: bKash, KNET, PayPal)..."
                        else "Search wallet or bank (e.g. bKash, KNET, PayPal)..."
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = crystal.mutedText
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = if (isBn) "মুছুন" else "Clear",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_mfs_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showAllCountries,
                    onClick = { showAllCountries = false },
                    label = {
                        Text(selectedCountry.label(language))
                    },
                    modifier = Modifier.testTag("wizard_mfs_scope_country")
                )
                FilterChip(
                    selected = showAllCountries,
                    onClick = { showAllCountries = true },
                    label = {
                        Text(
                            if (isBn) "সব দেশ (${BdtFormatter.formatNumber(allProviders.size, language)})"
                            else "All Countries (${allProviders.size})"
                        )
                    },
                    modifier = Modifier.testTag("wizard_mfs_scope_all")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .testTag("wizard_mfs_picker_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                items(filteredProviders, key = { it.id }) { provider ->
                    val providerCountry = AppCountry.fromCode(provider.countryCode)
                    val isSelected = !isManualCustomMfs && selectedMfs?.id == provider.id
                    val rightOrgLabel = resolveMfsRightColumnLabel(provider, language)
                    Surface(
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                        } else if (crystal.isDark) {
                            Color(0xFF161C2B)
                        } else {
                            crystal.glassSurfaceElevated
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else crystal.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectProvider(provider, providerCountry) }
                            .testTag("wizard_mfs_${provider.id}")
                    ) {
                        MfsTwoColumnRowContent(
                            leftBrandContent = {
                                MfsAuthenticBrandNameText(
                                    provider = provider,
                                    language = language,
                                    isDarkSurface = crystal.isDark,
                                    modifier = Modifier.testTag("wizard_mfs_brand_${provider.id}")
                                )
                            },
                            rightOrgLabel = rightOrgLabel,
                            rightOrgTag = "wizard_mfs_org_${provider.id}",
                            trailingContent = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = if (isBn) "নির্বাচিত" else "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        )
                    }
                }

                item(key = "manual_custom_wallet") {
                    Surface(
                        color = if (isManualCustomMfs) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
                        } else if (crystal.isDark) {
                            Color(0xFF161C2B)
                        } else {
                            crystal.glassSurfaceElevated
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isManualCustomMfs) 1.5.dp else 1.dp,
                            color = if (isManualCustomMfs) MaterialTheme.colorScheme.primary else crystal.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onSelectManual)
                            .testTag("wizard_mfs_custom")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isBn) "ম্যানুয়াল / কাস্টম ওয়ালেট" else "Manual / Custom Wallet",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isBn) "তালিকায় না থাকলে নিজের ওয়ালেটের নাম লিখুন"
                                        else "Enter a custom wallet or mobile money name",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText
                                    )
                                }
                            }
                            if (isManualCustomMfs) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = if (isBn) "নির্বাচিত" else "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean arrow-tab selector card for Card Color inside the New Account Wizard.
 * Shows the active color dot, auto-detected bank brand state (when matched), HEX badge,
 * and right arrow (>) that opens the expandable bottom Card Color sheet.
 */
@Composable
internal fun WizardCardColorSelectorCard(
    selectedColor: Color,
    customPickedColor: Color?,
    isAutoDetected: Boolean,
    autoDetectedBrandName: String?,
    language: AppLanguage,
    onOpenColorSheet: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla
    val isCustomActive = customPickedColor != null && selectedColor.toArgb() == customPickedColor.toArgb()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wizard_card_color_picker"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (isBn) "কার্ডের রঙ (Card Color)" else "Card Color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        val titleLabel = when {
            isAutoDetected && !autoDetectedBrandName.isNullOrBlank() -> if (isBn) {
                "$autoDetectedBrandName ব্র্যান্ড রঙ"
            } else {
                "$autoDetectedBrandName Brand Color"
            }
            isCustomActive -> if (isBn) "কাস্টম কার্ড রঙ" else "Custom Card Color"
            else -> if (isBn) "নির্বাচিত কার্ড রঙ" else "Selected Card Color"
        }
        val subtitleLabel = if (isBn) {
            "ট্যাপ করে প্রিসেট বা কাস্টম রঙ নির্বাচন করুন"
        } else {
            "Tap to pick a preset or build a custom color"
        }

        Surface(
            color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, crystal.glassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenColorSheet)
                .testTag("wizard_card_color_selector_card")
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
                            .clip(CircleShape)
                            .background(selectedColor)
                            .border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = CardColorMath.contrastForegroundFor(selectedColor),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (isBn) "কার্ডের রঙ নির্বাচন করুন" else "Choose card color",
                    tint = crystal.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Expandable bottom sheet for selecting a preset Card Color or opening the manual Custom Card
 * Color Builder, plus 1-tap reset back to an auto-detected bank brand color.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun WizardCardColorPickerSheet(
    selectedColor: Color,
    customPickedColor: Color?,
    autoDetectedColor: DetectedBrandColor?,
    isManualOverride: Boolean,
    language: AppLanguage,
    onSelectPreset: (Color) -> Unit,
    onSelectCustomSwatch: (Color) -> Unit,
    onResetToAutoColor: () -> Unit,
    onOpenCustomPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crystal = LocalCrystalColors.current
    val isBn = language.isBangla
    val customWheelBrush = remember { Brush.sweepGradient(CardColorMath.rainbowSpectrumColors) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("wizard_card_color_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "কার্ডের রঙ নির্বাচন করুন" else "Choose Card Color",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isBn) "প্রিসেট শেড বেছে নিন অথবা কাস্টম রঙ তৈরি করুন"
                        else "Pick a preset shade or create your own custom color",
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(selectedColor)
                        .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                )
            }

            // Optional 1-tap restore to auto-detected bank brand color if user overrode it
            if (autoDetectedColor != null && isManualOverride) {
                Surface(
                    onClick = onResetToAutoColor,
                    shape = RoundedCornerShape(14.dp),
                    color = autoDetectedColor.color.copy(alpha = if (crystal.isDark) 0.22f else 0.12f),
                    border = BorderStroke(1.dp, autoDetectedColor.color.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("wizard_card_color_reset_auto")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(autoDetectedColor.color)
                                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                        )
                        Text(
                            text = if (isBn) {
                                "${autoDetectedColor.matchedLabel} অটো রঙ ব্যবহার করুন"
                            } else {
                                "Use ${autoDetectedColor.matchedLabel} Auto Color"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Preset swatches in a clean multi-row FlowRow (no accidental horizontal swipe conflicts)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CardColorCatalog.swatches.forEachIndexed { idx, swatch ->
                    val isSelectedColor = selectedColor.toArgb() == swatch.toArgb()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSelectPreset(swatch) }
                            .testTag("wizard_card_color_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isSelectedColor) 40.dp else 34.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (isSelectedColor) 2.5.dp else 1.dp,
                                    color = if (isSelectedColor) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        Color.White.copy(alpha = 0.45f)
                                    },
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelectedColor) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = if (isBn) "নির্বাচিত রঙ" else "Selected color",
                                    tint = CardColorMath.contrastForegroundFor(swatch),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (customPickedColor != null) {
                    val isCustomActive = selectedColor.toArgb() == customPickedColor.toArgb()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSelectCustomSwatch(customPickedColor) }
                            .testTag("wizard_card_color_custom_active"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isCustomActive) 40.dp else 34.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (isCustomActive) 2.5.dp else 1.5.dp,
                                    brush = customWheelBrush,
                                    shape = CircleShape
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(customPickedColor),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCustomActive) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = if (isBn) "কাস্টম নির্বাচিত রঙ" else "Selected custom color",
                                    tint = CardColorMath.contrastForegroundFor(customPickedColor),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Prominent Manual Custom Color Builder CTA card
            Surface(
                onClick = onOpenCustomPicker,
                shape = RoundedCornerShape(16.dp),
                color = if (crystal.isDark) Color(0xFF161C2B) else crystal.glassSurfaceElevated,
                border = BorderStroke(1.dp, crystal.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("wizard_card_color_custom_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(width = 2.5.dp, brush = customWheelBrush, shape = CircleShape)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(if (crystal.isDark) Color(0xFF161F31) else Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = if (isBn) "কাস্টম রঙ নির্বাচন করুন" else "Pick custom card color",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "কাস্টম কার্ড রঙ তৈরি করুন" else "Create Custom Card Color",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isBn) "কালার হুইল ও HEX কোড দিয়ে নিজের পছন্দের রঙ বানান"
                            else "Fine-tune hue, saturation, brightness or HEX code",
                            style = MaterialTheme.typography.bodySmall,
                            color = crystal.mutedText
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = crystal.mutedText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
