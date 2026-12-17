package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import com.example.data.local.AccountEntity
import com.example.data.model.AccountType
import com.example.localization.AppLanguage
import com.example.localization.StringsProvider
import com.example.ui.components.CardColorMath
import com.example.ui.components.buildCustomCardGradient
import com.example.ui.components.resolveAccountCardGradient
import com.example.ui.screens.AddAccountWizardSheet
import com.example.ui.theme.AmarHisabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomCardColorPickerRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun colorMathParsesHexFormatsAndComputesReadableContrast() {
        assertEquals(Color(0xFF1E40AF), CardColorMath.parseHexColorOrNull("#1E40AF"))
        assertEquals(Color(0xFF1E40AF), CardColorMath.parseHexColorOrNull("1e40af"))
        assertEquals(Color(0xFF00AAFF), CardColorMath.parseHexColorOrNull("#0AF"))
        assertNull(CardColorMath.parseHexColorOrNull("#12"))
        assertNull(CardColorMath.parseHexColorOrNull("#GGGGGG"))
        assertNull(CardColorMath.parseHexColorOrNull(""))

        assertEquals("#1E40AF", CardColorMath.toHexString(Color(0xFF1E40AF)))

        // Round-trip HSV conversion stays faithful
        val hsv = CardColorMath.colorToHsv(Color(0xFF1E40AF))
        val reconstructed = CardColorMath.hsvToColor(hsv.hue, hsv.saturation, hsv.value)
        assertEquals("#1E40AF", CardColorMath.toHexString(reconstructed))

        // Contrast foreground adapts for dark vs bright pastel colors
        assertEquals(Color.White, CardColorMath.contrastForegroundFor(Color(0xFF1E40AF)))
        assertEquals(Color(0xFF0F172A), CardColorMath.contrastForegroundFor(Color(0xFFFEF08A)))
        assertEquals(Color(0xFF0F172A), CardColorMath.contrastForegroundFor(Color.White))
    }

    @Test
    fun resolveAccountCardGradientPreservesBrandDefaultsAndAppliesCustomColors() {
        val defaultCity = AccountEntity(
            id = 1L,
            name = "City Bank",
            type = AccountType.DEBIT_BANK,
            balance = 25000.0,
            bankOrProvider = "City Bank",
            colorArgb = 0xFFC8102EL
        )
        assertEquals(Color(0xFF2563EB), resolveAccountCardGradient(defaultCity).first())

        val customCity = defaultCity.copy(colorArgb = 0xFF0EA5E9L)
        val customGradient = resolveAccountCardGradient(customCity)
        assertEquals(3, customGradient.size)
        assertEquals(buildCustomCardGradient(Color(0xFF0EA5E9)), customGradient)
        assertNotEquals(Color(0xFF2563EB), customGradient.first())

        val defaultBkash = AccountEntity(
            id = 2L,
            name = "bKash",
            type = AccountType.MFS,
            balance = 5000.0,
            bankOrProvider = "bKash",
            colorArgb = 0xFFE2136EL
        )
        assertEquals(Color(0xFFE91E79), resolveAccountCardGradient(defaultBkash).first())

        val customBkash = defaultBkash.copy(colorArgb = 0xFF7C3AEDL)
        assertEquals(buildCustomCardGradient(Color(0xFF7C3AED)), resolveAccountCardGradient(customBkash))
    }

    @Test
    fun wizardCustomColorPickerValidatesHexSwitchesToRgbAndSavesChosenCustomColor() {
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

        // Card Color arrow-tab selector opens the bottom color sheet containing presets + custom color builder
        composeRule.onNodeWithTag("wizard_card_color_picker").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_card_color_selector_card")
            .performScrollTo()
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wizard_card_color_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_card_color_0").assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_card_color_custom_button")
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        // Custom Color Picker Sheet opens with live real-time preview, 2D SV box, and Hue slider
        composeRule.onNodeWithTag("custom_color_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("custom_color_preview_heading").assertIsDisplayed()
        composeRule.onNodeWithText("রিয়েল-টাইম কার্ড প্রিভিউ").assertIsDisplayed()
        composeRule.onNodeWithTag("custom_color_live_card_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("custom_color_sv_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("custom_color_hue_slider").performScrollTo().assertIsDisplayed()

        // Mode switcher smoothly switches to RGB sliders and back
        composeRule.onNodeWithTag("custom_color_mode_rgb").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_color_rgb_panel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("custom_color_rgb_r_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("custom_color_mode_spectrum").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_color_sv_box").performScrollTo().assertIsDisplayed()

        // Invalid HEX shows instant validation error and disables Apply
        composeRule.onNodeWithTag("custom_color_hex_input")
            .performScrollTo()
            .performTextReplacement("#12Z")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_color_hex_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("custom_color_apply_button").performScrollTo().assertIsNotEnabled()

        // Valid custom HEX clears error, updates live badge, and enables "নিশ্চিত করুন"
        composeRule.onNodeWithTag("custom_color_hex_input")
            .performScrollTo()
            .performTextReplacement("#1E40AF")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_color_hex_error").assertDoesNotExist()
        composeRule.onNodeWithTag("custom_color_active_hex_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("custom_color_apply_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        // Modal closes, raw HEX badge stays hidden on Card Color selector, and custom color saves accurately
        composeRule.onNodeWithTag("custom_color_picker_sheet").assertDoesNotExist()
        composeRule.onNodeWithTag("wizard_card_color_picker").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_card_color_hex_badge").assertDoesNotExist()

        composeRule.onNodeWithTag("wizard_save_account_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(savedAccount != null)
        assertEquals(Color(0xFF1E40AF).toArgb().toLong() and 0xFFFFFFFFL, savedAccount!!.colorArgb)
    }
}
