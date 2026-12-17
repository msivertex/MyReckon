package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.data.firebase.FirestorePayloadMapper
import com.example.data.local.AccountEntity
import com.example.data.model.AccountType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.screens.AddAccountWizardSheet
import com.example.ui.theme.AmarHisabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class AddAccountNumberFieldRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun accountNumberFieldAdaptsDynamicallyAcrossBankCreditMfsAndCashAndSyncsPreview() {
        var savedAccount: AccountEntity? = null

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                AddAccountWizardSheet(
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onDismiss = {},
                    onSaveAccount = { savedAccount = it },
                    defaultCurrencyCode = "BDT",
                    userCountryCode = "BD"
                )
            }
        }

        composeRule.waitForIdle()

        // 1. Default Debit / Bank shows "কার্ড নাম্বার অথবা একাউন্টের নাম্বার" (and not old label)
        composeRule.onNodeWithText("মোবাইল নম্বর বা শেষ ৪ ডিজিট").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_account_number_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("কার্ড নাম্বার অথবা একাউন্টের নাম্বার").assertIsDisplayed()

        // Typing a full card number updates real-time card preview with its last 4 digits
        composeRule.onNodeWithTag("wizard_account_number_input")
            .performTextReplacement("4532 1234 5678 9012")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_live_card_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("••••  ••••  ••••  9012").assertIsDisplayed()

        // 2. Credit Card keeps "কার্ড নাম্বার অথবা একাউন্টের নাম্বার"
        composeRule.onNodeWithTag("wizard_type_CREDIT_CARD").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_account_number_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("কার্ড নাম্বার অথবা একাউন্টের নাম্বার").assertIsDisplayed()

        // 3. MFS switches label to "মোবাইল নাম্বার" and syncs live preview
        composeRule.onNodeWithTag("wizard_type_MFS").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_account_number_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("মোবাইল নাম্বার").assertIsDisplayed()
        composeRule.onNodeWithText("কার্ড নাম্বার অথবা একাউন্টের নাম্বার").assertDoesNotExist()

        composeRule.onNodeWithTag("wizard_account_number_input")
            .performTextReplacement("01711-556677")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_live_card_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("••••  6677").assertIsDisplayed()

        // 4. Cash hides the input field completely and does not leak stale digits on save
        composeRule.onNodeWithTag("wizard_type_CASH").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_account_number_input").assertDoesNotExist()

        composeRule.onNodeWithTag("wizard_save_account_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertNotNull(savedAccount)
        assertEquals(AccountType.CASH, savedAccount!!.type)
        assertEquals("BDT", savedAccount!!.accountNumberLast4)
    }

    @Test
    fun firestoreMapperPreservesTrailingDigitsWithinRuleLimit() {
        val account = AccountEntity(
            id = 7L,
            name = "City Visa",
            type = AccountType.CREDIT_CARD,
            balance = 12000.0,
            creditLimit = 100000.0,
            bankOrProvider = "City Bank",
            cardNetwork = "Visa",
            accountNumberLast4 = "4532 1234 5678 9012",
            colorArgb = 0xFF1E40AFL,
            currencyCode = "BDT"
        )
        val createMap = FirestorePayloadMapper.accountCreateMap("uid_123", account)
        val stored = createMap["accountNumberLast4"] as String
        assertEquals(8, stored.length)
        assertEquals("678 9012", stored)
    }

    @Test
    fun balanceLabelShowsSingleDynamicCurrencyCodeInBanglaCreateAndCountrySwitch() {
        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = true) {
                AddAccountWizardSheet(
                    language = AppLanguage.BN,
                    strings = StringsProvider.bangla,
                    onDismiss = {},
                    onSaveAccount = {},
                    defaultCurrencyCode = "BDT",
                    userCountryCode = "BD"
                )
            }
        }
        composeRule.waitForIdle()

        // Default BD / BDT shows single "(BDT)" tag, never "(BDT) (BDT)"
        composeRule.onNodeWithTag("wizard_balance_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("বর্তমান ব্যালেন্স (BDT)").assertIsDisplayed()
        composeRule.onNodeWithText("বর্তমান ব্যালেন্স (BDT) (BDT)").assertDoesNotExist()

        // Switch country to Kuwait (KW / KWD) via arrow-tab Country Picker Sheet -> single "(KWD)" tag
        composeRule.onNodeWithTag("wizard_selected_country_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_country_picker_search").performTextReplacement("Kuwait")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_country_option_KW").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_balance_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("বর্তমান ব্যালেন্স (KWD)").assertIsDisplayed()
        composeRule.onNodeWithText("বর্তমান ব্যালেন্স (BDT) (KWD)").assertDoesNotExist()
        composeRule.onNodeWithText("বর্তমান ব্যালেন্স (BDT)").assertDoesNotExist()
    }

    @Test
    fun editModeShowsSingleActiveCurrencyCodeInEnglishAndDeduplicatesRedundantTags() {
        val kwdAccount = AccountEntity(
            id = 42L,
            name = "KFH Salary",
            type = AccountType.DEBIT_BANK,
            balance = 620.5,
            creditLimit = 0.0,
            bankOrProvider = "Kuwait Finance House",
            cardNetwork = "Mastercard",
            accountNumberLast4 = "4412",
            colorArgb = 0xFF047857L,
            currencyCode = "KWD"
        )

        composeRule.setContent {
            AmarHisabTheme(darkTheme = true, isBangla = false) {
                AddAccountWizardSheet(
                    language = AppLanguage.EN,
                    strings = StringsProvider.english,
                    onDismiss = {},
                    onSaveAccount = {},
                    existingAccount = kwdAccount,
                    defaultCurrencyCode = "BDT",
                    userCountryCode = "BD"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wizard_balance_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Current Balance (KWD)").assertIsDisplayed()
        composeRule.onNodeWithText("Current Balance (BDT) (KWD)").assertDoesNotExist()

        // Defensive helper verification
        assertEquals(
            "বর্তমান ব্যালেন্স (KWD)",
            com.example.ui.screens.formatSingleCurrencyInputLabel("বর্তমান ব্যালেন্স (BDT)", "KWD")
        )
        assertEquals(
            "Current Balance (BDT)",
            com.example.ui.screens.formatSingleCurrencyInputLabel("Current Balance (BDT) (USD)", "bdt")
        )
    }
}
