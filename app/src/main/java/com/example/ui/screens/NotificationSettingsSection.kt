package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.DevicePermissionsHelper
import com.example.core.DeviceTimeContext
import com.example.core.HapticStyle
import com.example.core.LocalAppHaptics
import com.example.core.LocalRuntimeEnvironment
import com.example.data.local.UserPrefs
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.localization.BdtFormatter
import com.example.localization.NotificationBatch1Strings
import com.example.localization.NotificationBatch2Strings
import com.example.localization.NotificationBatch3Strings
import com.example.notifications.AmarHisabNotificationManager
import com.example.notifications.NotificationBatch2Triggers
import com.example.notifications.NotificationTimeCalculator
import com.example.notifications.RecurringBillCycle
import com.example.notifications.RecurringBillItem
import com.example.notifications.VoiceAlertHonorific
import com.example.notifications.VoiceAlertScriptBuilder
import com.example.ui.theme.LocalCrystalColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class FinancialAlertDetail {
    VOICE_ALERT,
    DAILY_REMINDER,
    DUES_REMINDER,
    RECURRING_BILLS
}

private enum class ReminderTimePickerTarget {
    DAILY_LOGGING,
    DUES_PAYMENT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsSection(
    prefs: UserPrefs,
    strings: AppStrings,
    deviceTimeContext: DeviceTimeContext,
    onSetNotifications: (budget: Boolean, credit: Boolean, loan: Boolean) -> Unit,
    onSetDailyReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onSetLoanDayBefore: (enabled: Boolean) -> Unit,
    onSetHighSpendAlert: (enabled: Boolean) -> Unit,
    onSetLoanReminderTime: (hour: Int, minute: Int) -> Unit = { _, _ -> },
    onSetVoiceAlertEnabled: (Boolean) -> Unit = {},
    onSetVoiceAlertHonorific: (VoiceAlertHonorific) -> Unit = {},
    onNotificationPermissionChanged: (Boolean) -> Unit = {},
    onSetAppUpdateNotif: (Boolean) -> Unit = {},
    onSetRecurringBillNotif: (Boolean) -> Unit = {},
    onSetCategoryBudgetNotif: (Boolean) -> Unit = {},
    onSetSyncProblemNotif: (Boolean) -> Unit = {},
    onSetUnusualSpendNotif: (Boolean) -> Unit = {},
    onSetLowWalletBalanceNotif: (Boolean) -> Unit = {},
    onSetLowWalletBalanceThreshold: (Double) -> Unit = {},
    onSetSavingsGoalNotif: (Boolean) -> Unit = {},
    onSetPeriodicSummaryNotif: (Boolean) -> Unit = {},
    onSetBackupNotif: (Boolean) -> Unit = {},
    onUpsertRecurringBill: (RecurringBillItem) -> Unit = {},
    onDeleteRecurringBill: (String) -> Unit = {},
    activeDetail: FinancialAlertDetail? = null,
    onActiveDetailChange: ((FinancialAlertDetail?) -> Unit)? = null
) {
    val crystal = LocalCrystalColors.current
    val context = LocalContext.current
    val haptics = LocalAppHaptics.current
    val runtimeEnv = LocalRuntimeEnvironment.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isBn = prefs.language.isBangla
    val refined = strings.settingsRefinement
    val resolvedNotifLang = remember(prefs.language, prefs.hasExplicitLanguage) {
        NotificationBatch1Strings.resolveLanguage(
            appLanguage = prefs.language,
            hasExplicitAppLanguage = prefs.hasExplicitLanguage
        )
    }
    val batch1Strings = remember(resolvedNotifLang) {
        NotificationBatch1Strings.forLanguage(resolvedNotifLang)
    }
    val batch2Strings = remember(resolvedNotifLang) {
        NotificationBatch2Strings.forLanguage(resolvedNotifLang)
    }
    val batch3Strings = remember(resolvedNotifLang) {
        NotificationBatch3Strings.forLanguage(resolvedNotifLang)
    }
    val adaptiveVoicePolicy = remember(runtimeEnv, prefs.language) {
        AmarHisabNotificationManager.resolveAdaptiveVoiceAlertPolicy(runtimeEnv, prefs.language)
    }

    var internalActiveDetail by rememberSaveable { mutableStateOf<FinancialAlertDetail?>(null) }
    val isHoistedNavigation = onActiveDetailChange != null
    val currentDetail = if (isHoistedNavigation) activeDetail else internalActiveDetail
    val setDetail: (FinancialAlertDetail?) -> Unit = { next ->
        if (onActiveDetailChange != null) {
            onActiveDetailChange(next)
        } else {
            internalActiveDetail = next
        }
    }

    if (!isHoistedNavigation) {
        BackHandler(enabled = currentDetail != null) {
            setDetail(null)
        }
    }

    var isSystemNotifGranted by remember {
        mutableStateOf(DevicePermissionsHelper.isNotificationGranted(context))
    }
    var activeTimePickerTarget by remember { mutableStateOf<ReminderTimePickerTarget?>(null) }
    var showAddRecurringBillDialog by remember { mutableStateOf(false) }

    // Ensure high-priority Android notification channels stay initialized and localized automatically
    LaunchedEffect(context, prefs.language) {
        AmarHisabNotificationManager.ensureChannels(context, prefs.language)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val effectiveGranted = granted || DevicePermissionsHelper.isNotificationGranted(context)
        isSystemNotifGranted = effectiveGranted
        onNotificationPermissionChanged(effectiveGranted)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val refreshed = DevicePermissionsHelper.isNotificationGranted(context)
                if (refreshed != isSystemNotifGranted) {
                    isSystemNotifGranted = refreshed
                    onNotificationPermissionChanged(refreshed)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val ensureNotifPermissionIfEnabling: (Boolean) -> Unit = { enabling ->
        if (enabling && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isSystemNotifGranted) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val formattedDailyTime = remember(prefs.notifDailyReminderHour, prefs.notifDailyReminderMinute, prefs.language) {
        NotificationTimeCalculator.formatLocalTimeLabel(
            hour = prefs.notifDailyReminderHour,
            minute = prefs.notifDailyReminderMinute,
            language = prefs.language
        )
    }
    val formattedLoanTime = remember(prefs.notifLoanReminderHour, prefs.notifLoanReminderMinute, prefs.language) {
        NotificationTimeCalculator.formatLocalTimeLabel(
            hour = prefs.notifLoanReminderHour,
            minute = prefs.notifLoanReminderMinute,
            language = prefs.language
        )
    }

    val voiceAlertTitle = remember(prefs.language) {
        VoiceAlertScriptBuilder.featureTitle(prefs.language)
    }
    val voiceHonorificLabel = remember(prefs.voiceAlertHonorific, prefs.language) {
        VoiceAlertScriptBuilder.honorificLabel(prefs.voiceAlertHonorific, prefs.language)
    }
    val dailyReminderTitle = batch3Strings.dailySettingTitle
    val duesReminderTitle = batch3Strings.duesSettingTitle

    AnimatedContent(
        targetState = currentDetail,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "financialAlertDetailTransition"
    ) { detail ->
        when (detail) {
            null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_financial_alerts_main_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Clean Section Header (no manual Test Notification button)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = refined.financialAlertsGroupTitle,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Standard Notification Permission Prompt (shown only if OS notifications are off; never redirects to separate alarm settings)
                    NotificationPermissionBanners(
                        isBn = isBn,
                        isSystemNotifGranted = isSystemNotifGranted,
                        onRequestNotifPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                runCatching {
                                    context.startActivity(DevicePermissionsHelper.createNotificationSettingsIntent(context))
                                }
                            }
                        }
                    )

                    // Serial 1: App Update Notification
                    NotifToggleRow(
                        label = batch1Strings.appUpdateSettingTitle,
                        subtitle = batch1Strings.appUpdateSettingSubtitle,
                        icon = Icons.Filled.SystemUpdate,
                        iconTint = MaterialTheme.colorScheme.primary,
                        checked = prefs.notifAppUpdateEnabled,
                        testTag = "settings_toggle_app_update_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetAppUpdateNotif(enabled)
                        }
                    )

                    // Serial 2: Daily Expense & Income Reminder (tapping opens detail panel)
                    ReminderOptionNavCard(
                        title = dailyReminderTitle,
                        subtitle = if (prefs.notifDailyReminderEnabled) {
                            batch3Strings.formatDailySubtitleOn(formattedDailyTime)
                        } else {
                            batch3Strings.dailySettingSubtitleOff
                        },
                        icon = Icons.Filled.Alarm,
                        iconTint = MaterialTheme.colorScheme.primary,
                        enabled = prefs.notifDailyReminderEnabled,
                        isBn = isBn,
                        cardTestTag = "settings_daily_reminder_card",
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            setDetail(FinancialAlertDetail.DAILY_REMINDER)
                        }
                    )

                    // Serial 3: Voice Alert (tapping opens detail panel)
                    ReminderOptionNavCard(
                        title = voiceAlertTitle,
                        subtitle = if (prefs.voiceAlertEnabled) {
                            batch3Strings.formatVoiceSubtitleOn(voiceHonorificLabel, formattedDailyTime)
                        } else {
                            batch3Strings.voiceSettingSubtitleOff
                        },
                        icon = Icons.Filled.RecordVoiceOver,
                        iconTint = MaterialTheme.colorScheme.primary,
                        enabled = prefs.voiceAlertEnabled,
                        isBn = isBn,
                        cardTestTag = "settings_voice_alert_card",
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            setDetail(FinancialAlertDetail.VOICE_ALERT)
                        }
                    )

                    // Serial 4: Dues & Payment Reminder (tapping opens detail panel)
                    ReminderOptionNavCard(
                        title = duesReminderTitle,
                        subtitle = if (prefs.notifLoanReminders) {
                            batch3Strings.formatDuesSubtitleOn(
                                timeLabel = formattedLoanTime,
                                dayBeforeEnabled = prefs.notifLoanDayBeforeEnabled
                            )
                        } else {
                            batch3Strings.duesSettingSubtitleOff
                        },
                        icon = Icons.AutoMirrored.Filled.EventNote,
                        iconTint = crystal.assetGreen,
                        enabled = prefs.notifLoanReminders,
                        isBn = isBn,
                        cardTestTag = "settings_loan_reminder_card",
                        onClick = { setDetail(FinancialAlertDetail.DUES_REMINDER) }
                    )

                    // Serial 5: Recurring Bill / Subscription Reminder (inline toggle + tap to manage bills)
                    val activeBillsCount = prefs.recurringBills.count { it.isActive }
                    val recurringSubtitle = if (activeBillsCount > 0) {
                        val countStr = BdtFormatter.formatNumber(activeBillsCount, resolvedNotifLang)
                        "${batch1Strings.formatRecurringBillCount(countStr)} • ${batch1Strings.recurringBillSettingSubtitle}"
                    } else {
                        batch1Strings.recurringBillSettingSubtitle
                    }
                    Surface(
                        color = crystal.glassSurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, crystal.glassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) {
                                haptics.trigger(HapticStyle.LIGHT_TAP)
                                setDetail(FinancialAlertDetail.RECURRING_BILLS)
                            }
                            .testTag("settings_recurring_bill_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = crystal.assetGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Repeat,
                                    contentDescription = null,
                                    tint = crystal.assetGreen,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = batch1Strings.recurringBillSettingTitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = recurringSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = crystal.mutedText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = prefs.notifRecurringBillEnabled,
                                onCheckedChange = { enabled ->
                                    haptics.trigger(HapticStyle.TOGGLE)
                                    ensureNotifPermissionIfEnabling(enabled)
                                    onSetRecurringBillNotif(enabled)
                                },
                                modifier = Modifier.testTag("settings_toggle_recurring_bill_alert")
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = crystal.mutedText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Serial 6: Monthly Budget Limit Threshold Alert (Immediate)
                    NotifToggleRow(
                        label = batch3Strings.monthlyBudgetSettingTitle,
                        subtitle = batch3Strings.monthlyBudgetSettingSubtitle,
                        icon = Icons.Filled.PieChart,
                        iconTint = MaterialTheme.colorScheme.primary,
                        checked = prefs.notifBudgetAlerts,
                        testTag = "settings_toggle_budget_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetNotifications(enabled, prefs.notifCreditAlerts, prefs.notifLoanReminders)
                        }
                    )

                    // Serial 7: Category Budget Alert (80% warning & 100% exceeded)
                    NotifToggleRow(
                        label = batch1Strings.categoryBudgetSettingTitle,
                        subtitle = batch1Strings.categoryBudgetSettingSubtitle,
                        icon = Icons.Filled.Category,
                        iconTint = crystal.warningAmber,
                        checked = prefs.notifCategoryBudgetEnabled,
                        testTag = "settings_toggle_category_budget_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetCategoryBudgetNotif(enabled)
                        }
                    )

                    // Serial 8: Credit Card Utilization Alert (Immediate)
                    NotifToggleRow(
                        label = batch3Strings.creditCardSettingTitle,
                        subtitle = batch3Strings.creditCardSettingSubtitle,
                        icon = Icons.Filled.CreditCard,
                        iconTint = crystal.warningAmber,
                        checked = prefs.notifCreditAlerts,
                        testTag = "settings_toggle_credit_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetNotifications(prefs.notifBudgetAlerts, enabled, prefs.notifLoanReminders)
                        }
                    )

                    // Serial 9: High Daily Spend Alert (Immediate)
                    NotifToggleRow(
                        label = batch3Strings.highDailySpendSettingTitle,
                        subtitle = batch3Strings.highDailySpendSettingSubtitle,
                        icon = Icons.Filled.LocalFireDepartment,
                        iconTint = crystal.liabilityRed,
                        checked = prefs.notifHighSpendAlertEnabled,
                        testTag = "settings_toggle_high_spend_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetHighSpendAlert(enabled)
                        }
                    )

                    // Serial 10: Unusual Spend Alert
                    NotifToggleRow(
                        label = batch2Strings.unusualSpendSettingTitle,
                        subtitle = batch2Strings.unusualSpendSettingSubtitle,
                        icon = Icons.Filled.TrendingUp,
                        iconTint = crystal.warningAmber,
                        checked = prefs.notifUnusualSpendEnabled,
                        testTag = "settings_toggle_unusual_spend_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetUnusualSpendNotif(enabled)
                        }
                    )

                    // Serial 11: Low Wallet Balance Alert (+ inline editable threshold amount)
                    val effectiveLowThreshold = remember(prefs.notifLowWalletBalanceThreshold, prefs.mainCurrencyCode) {
                        if (prefs.notifLowWalletBalanceThreshold > 0.0) {
                            prefs.notifLowWalletBalanceThreshold
                        } else {
                            NotificationBatch2Triggers.defaultLowBalanceThreshold(prefs.mainCurrencyCode)
                        }
                    }
                    var lowThresholdDraft by remember(effectiveLowThreshold, prefs.mainCurrencyCode) {
                        val formatted = if (effectiveLowThreshold % 1.0 == 0.0) {
                            effectiveLowThreshold.toLong().toString()
                        } else {
                            effectiveLowThreshold.toString()
                        }
                        mutableStateOf(formatted)
                    }
                    val commitLowThreshold: () -> Unit = {
                        val parsed = lowThresholdDraft.trim().replace(",", "").toDoubleOrNull()
                        if (parsed != null && parsed.isFinite() && parsed > 0.0) {
                            onSetLowWalletBalanceThreshold(parsed)
                        }
                    }
                    Surface(
                        color = crystal.glassSurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, crystal.glassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_low_wallet_balance_card")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = crystal.warningAmber.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = crystal.warningAmber,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = batch2Strings.lowWalletSettingTitle,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = batch2Strings.lowWalletSettingSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = prefs.notifLowWalletBalanceEnabled,
                                    onCheckedChange = { enabled ->
                                        haptics.trigger(HapticStyle.TOGGLE)
                                        ensureNotifPermissionIfEnabling(enabled)
                                        onSetLowWalletBalanceNotif(enabled)
                                    },
                                    modifier = Modifier.testTag("settings_toggle_low_wallet_balance_alert")
                                )
                            }

                            HorizontalDivider(
                                color = crystal.glassBorder.copy(alpha = 0.6f),
                                thickness = 0.8.dp,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (prefs.notifLowWalletBalanceEnabled) 1f else 0.55f)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = lowThresholdDraft,
                                    onValueChange = { raw ->
                                        val filtered = raw.filter { it.isDigit() || it == '.' }
                                        if (filtered.count { it == '.' } <= 1) {
                                            lowThresholdDraft = filtered
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = batch2Strings.formatLowWalletThresholdLabel(prefs.mainCurrencyCode),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    singleLine = true,
                                    enabled = prefs.notifLowWalletBalanceEnabled,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { commitLowThreshold() }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_low_wallet_threshold_input")
                                )
                                FilledTonalButton(
                                    onClick = {
                                        haptics.trigger(HapticStyle.LIGHT_TAP)
                                        commitLowThreshold()
                                    },
                                    enabled = prefs.notifLowWalletBalanceEnabled &&
                                        (lowThresholdDraft.trim().toDoubleOrNull()?.let { it > 0.0 } == true),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_low_wallet_threshold_save")
                                ) {
                                    Text(
                                        text = batch2Strings.lowWalletThresholdSaveButton,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Serial 12: Savings Goal Near / Complete Alert
                    NotifToggleRow(
                        label = batch2Strings.savingsGoalSettingTitle,
                        subtitle = batch2Strings.savingsGoalSettingSubtitle,
                        icon = Icons.Filled.Flag,
                        iconTint = crystal.assetGreen,
                        checked = prefs.notifSavingsGoalEnabled,
                        testTag = "settings_toggle_savings_goal_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetSavingsGoalNotif(enabled)
                        }
                    )

                    // Serial 13: Weekly & Monthly Summary
                    NotifToggleRow(
                        label = batch2Strings.periodicSummarySettingTitle,
                        subtitle = batch2Strings.periodicSummarySettingSubtitle,
                        icon = Icons.Filled.BarChart,
                        iconTint = MaterialTheme.colorScheme.primary,
                        checked = prefs.notifPeriodicSummaryEnabled,
                        testTag = "settings_toggle_periodic_summary_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetPeriodicSummaryNotif(enabled)
                        }
                    )

                    // Serial 14: Backup Reminder & User Backup/Export Result
                    NotifToggleRow(
                        label = batch3Strings.backupSettingTitle,
                        subtitle = batch3Strings.backupSettingSubtitle,
                        icon = Icons.Filled.Backup,
                        iconTint = MaterialTheme.colorScheme.primary,
                        checked = prefs.notifBackupEnabled,
                        testTag = "settings_toggle_backup_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetBackupNotif(enabled)
                        }
                    )

                    // Serial 15: Sync Problem (Failure Only)
                    NotifToggleRow(
                        label = batch1Strings.syncProblemSettingTitle,
                        subtitle = batch1Strings.syncProblemSettingSubtitle,
                        icon = Icons.Filled.CloudOff,
                        iconTint = crystal.liabilityRed,
                        checked = prefs.notifSyncProblemEnabled,
                        testTag = "settings_toggle_sync_problem_alert",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetSyncProblemNotif(enabled)
                        }
                    )
                }
            }

            FinancialAlertDetail.VOICE_ALERT -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_voice_alert_detail_panel"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isHoistedNavigation) {
                        StandaloneDetailHeader(
                            title = voiceAlertTitle,
                            closeDescription = strings.close,
                            onBack = { setDetail(null) }
                        )
                    }

                    // Clean minimal Voice Alert controls: ONLY ON/OFF Toggle + Sir/Madam Selector
                    Surface(
                        color = crystal.glassSurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, crystal.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // 1. ON / OFF Toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = voiceAlertTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            color = if (prefs.voiceAlertEnabled) {
                                                crystal.assetGreenBg
                                            } else {
                                                crystal.glassSurface
                                            },
                                            shape = CircleShape,
                                            border = BorderStroke(
                                                0.8.dp,
                                                if (prefs.voiceAlertEnabled) crystal.assetGreen.copy(alpha = 0.4f) else crystal.glassBorder
                                            )
                                        ) {
                                            Text(
                                                text = if (prefs.voiceAlertEnabled) {
                                                    if (isBn) "চালু" else "ON"
                                                } else {
                                                    if (isBn) "বন্ধ" else "OFF"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (prefs.voiceAlertEnabled) crystal.assetGreen else crystal.mutedText,
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                                    .testTag("voice_alert_status_pill")
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (prefs.voiceAlertEnabled) {
                                            if (isBn) {
                                                "বন্ধ করুন • প্রতিদিন $formattedDailyTime • ${adaptiveVoicePolicy.deliveryHint}"
                                            } else {
                                                "Turn off • Daily $formattedDailyTime • ${adaptiveVoicePolicy.deliveryHint}"
                                            }
                                        } else {
                                            if (isBn) {
                                                "চালু করুন • ${adaptiveVoicePolicy.deliveryHint}"
                                            } else {
                                                "Turn on • ${adaptiveVoicePolicy.deliveryHint}"
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = prefs.voiceAlertEnabled,
                                    onCheckedChange = { enabled ->
                                        haptics.trigger(HapticStyle.TOGGLE)
                                        ensureNotifPermissionIfEnabling(enabled)
                                        onSetVoiceAlertEnabled(enabled)
                                    },
                                    modifier = Modifier.testTag("settings_toggle_voice_alert")
                                )
                            }

                            HorizontalDivider(
                                color = crystal.glassBorder.copy(alpha = 0.65f),
                                thickness = 0.8.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )

                            // 2. Sir / Madam Selector directly below the ON/OFF toggle
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                                    .testTag("voice_alert_honorific_section"),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (isBn) "স্যার / ম্যাডাম" else "Sir / Madam",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VoiceHonorificOptionCard(
                                        primaryLabel = if (isBn) "স্যার" else "Sir",
                                        secondaryLabel = if (isBn) {
                                            "Sir"
                                        } else if (prefs.language != AppLanguage.EN) {
                                            VoiceAlertScriptBuilder.honorificLabel(VoiceAlertHonorific.SIR, prefs.language)
                                        } else {
                                            null
                                        },
                                        selected = prefs.voiceAlertHonorific == VoiceAlertHonorific.SIR,
                                        testTag = "voice_alert_honorific_sir",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            haptics.trigger(HapticStyle.TOGGLE)
                                            onSetVoiceAlertHonorific(VoiceAlertHonorific.SIR)
                                        }
                                    )
                                    VoiceHonorificOptionCard(
                                        primaryLabel = if (isBn) "ম্যাডাম" else "Madam",
                                        secondaryLabel = if (isBn) {
                                            "Madam"
                                        } else if (prefs.language != AppLanguage.EN) {
                                            VoiceAlertScriptBuilder.honorificLabel(VoiceAlertHonorific.MADAM, prefs.language)
                                        } else {
                                            null
                                        },
                                        selected = prefs.voiceAlertHonorific == VoiceAlertHonorific.MADAM,
                                        testTag = "voice_alert_honorific_madam",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            haptics.trigger(HapticStyle.TOGGLE)
                                            onSetVoiceAlertHonorific(VoiceAlertHonorific.MADAM)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FinancialAlertDetail.DAILY_REMINDER -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_daily_reminder_detail_panel"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isHoistedNavigation) {
                        StandaloneDetailHeader(
                            title = dailyReminderTitle,
                            closeDescription = strings.close,
                            onBack = { setDetail(null) }
                        )
                    }

                    // Permission prompt if system notifications are currently blocked
                    NotificationPermissionBanners(
                        isBn = isBn,
                        isSystemNotifGranted = isSystemNotifGranted,
                        onRequestNotifPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                runCatching {
                                    context.startActivity(DevicePermissionsHelper.createNotificationSettingsIntent(context))
                                }
                            }
                        }
                    )

                    // Integrated Daily Reminder Switch + Daily Reminder Time right below it
                    Surface(
                        color = crystal.glassSurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, crystal.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Alarm,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dailyReminderTitle,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isBn) {
                                            "সারাদিন কোনো হিসাব না লিখলে প্রতিদিন $formattedDailyTime-য় ফোনের নোটিফিকেশন বারে মনে করিয়ে দেবে"
                                        } else {
                                            "Reminds you in your status bar at $formattedDailyTime local time if no entry is logged that day"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = crystal.mutedText
                                    )
                                }
                                Switch(
                                    checked = prefs.notifDailyReminderEnabled,
                                    onCheckedChange = { enabled ->
                                        ensureNotifPermissionIfEnabling(enabled)
                                        onSetDailyReminder(
                                            enabled,
                                            prefs.notifDailyReminderHour,
                                            prefs.notifDailyReminderMinute
                                        )
                                    },
                                    modifier = Modifier.testTag("settings_toggle_daily_reminder")
                                )
                            }

                            HorizontalDivider(
                                color = crystal.glassBorder.copy(alpha = 0.65f),
                                thickness = 0.8.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )

                            NestedReminderTimeRow(
                                title = if (isBn) "দৈনিক রিমাইন্ডারের সময়" else "Daily Reminder Time",
                                subtitle = if (isBn) {
                                    "ডিফল্ট: রাত ৯:০০টা"
                                } else {
                                    "Default: 9:00 PM"
                                },
                                formattedTime = formattedDailyTime,
                                accentColor = MaterialTheme.colorScheme.primary,
                                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                dimmed = !prefs.notifDailyReminderEnabled,
                                testTag = "settings_daily_reminder_time_row",
                                onClick = { activeTimePickerTarget = ReminderTimePickerTarget.DAILY_LOGGING }
                            )
                        }
                    }
                }
            }

            FinancialAlertDetail.DUES_REMINDER -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_loan_reminder_detail_panel"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isHoistedNavigation) {
                        StandaloneDetailHeader(
                            title = duesReminderTitle,
                            closeDescription = strings.close,
                            onBack = { setDetail(null) }
                        )
                    }

                    NotificationPermissionBanners(
                        isBn = isBn,
                        isSystemNotifGranted = isSystemNotifGranted,
                        onRequestNotifPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                runCatching {
                                    context.startActivity(DevicePermissionsHelper.createNotificationSettingsIntent(context))
                                }
                            }
                        }
                    )

                    // Integrated Dues & Payment Switch + 1-Day-Before Reminder + Dues Reminder Time
                    Surface(
                        color = crystal.glassSurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, crystal.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = crystal.assetGreen.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.EventNote,
                                        contentDescription = null,
                                        tint = crystal.assetGreen,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Text(
                                    text = duesReminderTitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = prefs.notifLoanReminders,
                                    onCheckedChange = { enabled ->
                                        ensureNotifPermissionIfEnabling(enabled)
                                        onSetNotifications(prefs.notifBudgetAlerts, prefs.notifCreditAlerts, enabled)
                                    },
                                    modifier = Modifier.testTag("settings_toggle_loan_reminder"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = crystal.assetGreen
                                    )
                                )
                            }

                            HorizontalDivider(
                                color = crystal.glassBorder.copy(alpha = 0.65f),
                                thickness = 0.8.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .alpha(if (prefs.notifLoanReminders) 1f else 0.6f)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("settings_loan_day_before_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = crystal.assetGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isBn) "১ দিন আগে আগাম রিমাইন্ডার" else "1-Day-Before Reminder",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = prefs.notifLoanDayBeforeEnabled,
                                    onCheckedChange = { enabled ->
                                        ensureNotifPermissionIfEnabling(enabled)
                                        onSetLoanDayBefore(enabled)
                                    },
                                    modifier = Modifier.testTag("settings_toggle_loan_day_before"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = crystal.assetGreen
                                    )
                                )
                            }

                            HorizontalDivider(
                                color = crystal.glassBorder.copy(alpha = 0.65f),
                                thickness = 0.8.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )

                            NestedReminderTimeRow(
                                title = if (isBn) "দেনা-পাওনা রিমাইন্ডারের সময়" else "Dues Reminder Time",
                                subtitle = if (isBn) {
                                    "নির্ধারিত তারিখ ও ১ দিন আগের রিমাইন্ডারে প্রযোজ্য"
                                } else {
                                    "Applies to due-day & 1-day-before alerts"
                                },
                                formattedTime = formattedLoanTime,
                                accentColor = crystal.assetGreen,
                                badgeContainerColor = crystal.assetGreenBg,
                                badgeContentColor = crystal.assetGreen,
                                dimmed = !prefs.notifLoanReminders,
                                testTag = "settings_loan_reminder_time_row",
                                onClick = { activeTimePickerTarget = ReminderTimePickerTarget.DUES_PAYMENT }
                            )
                        }
                    }
                }
            }

            FinancialAlertDetail.RECURRING_BILLS -> {
                val dateFmt = remember(deviceTimeContext.timeZone) {
                    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
                        timeZone = deviceTimeContext.timeZone
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_recurring_bills_detail_panel"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isHoistedNavigation) {
                        StandaloneDetailHeader(
                            title = batch1Strings.recurringBillSettingTitle,
                            closeDescription = strings.close,
                            onBack = { setDetail(null) }
                        )
                    }

                    NotificationPermissionBanners(
                        isBn = isBn,
                        isSystemNotifGranted = isSystemNotifGranted,
                        onRequestNotifPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                runCatching {
                                    context.startActivity(DevicePermissionsHelper.createNotificationSettingsIntent(context))
                                }
                            }
                        }
                    )

                    NotifToggleRow(
                        label = batch1Strings.recurringBillSettingTitle,
                        subtitle = batch1Strings.recurringBillSettingSubtitle,
                        icon = Icons.Filled.Repeat,
                        iconTint = crystal.assetGreen,
                        checked = prefs.notifRecurringBillEnabled,
                        testTag = "settings_toggle_recurring_bill_detail",
                        onCheckedChange = { enabled ->
                            ensureNotifPermissionIfEnabling(enabled)
                            onSetRecurringBillNotif(enabled)
                        }
                    )

                    Button(
                        onClick = {
                            haptics.trigger(HapticStyle.LIGHT_TAP)
                            showAddRecurringBillDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_add_recurring_bill_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = batch1Strings.recurringBillsAddButton,
                            modifier = Modifier.padding(start = 8.dp),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }

                    if (prefs.recurringBills.isEmpty()) {
                        Surface(
                            color = crystal.glassSurfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, crystal.glassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = batch1Strings.recurringBillsEmptyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = crystal.mutedText,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            prefs.recurringBills.forEach { bill ->
                                val effectiveDue = bill.effectiveDueDateMillis(
                                    nowMillis = deviceTimeContext.epochMillis,
                                    timeZone = deviceTimeContext.timeZone
                                )
                                val dueLabel = dateFmt.format(Date(effectiveDue))
                                val cycleLabel = when (bill.cycle) {
                                    RecurringBillCycle.MONTHLY -> batch1Strings.recurringBillCycleMonthly
                                    RecurringBillCycle.WEEKLY -> batch1Strings.recurringBillCycleWeekly
                                    RecurringBillCycle.YEARLY -> batch1Strings.recurringBillCycleYearly
                                }
                                val amountLabel = bill.amount?.takeIf { it > 0.0 }?.let { amt ->
                                    BdtFormatter.formatCurrency(
                                        amount = amt,
                                        currencyCode = bill.currencyCode.ifBlank { prefs.mainCurrencyCode },
                                        language = resolvedNotifLang
                                    )
                                }
                                Surface(
                                    color = crystal.glassSurfaceElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, crystal.glassBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_recurring_bill_item_${bill.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 60.dp)
                                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bill.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    if (!amountLabel.isNullOrBlank()) {
                                                        append(amountLabel)
                                                        append(" • ")
                                                    }
                                                    append(cycleLabel)
                                                    append(" • ")
                                                    append(dueLabel)
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = crystal.mutedText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                haptics.trigger(HapticStyle.LIGHT_TAP)
                                                onDeleteRecurringBill(bill.id)
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("settings_delete_recurring_bill_${bill.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = batch1Strings.recurringBillDeleteContentDesc,
                                                tint = crystal.liabilityRed,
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
        }
    }

    activeTimePickerTarget?.let { target ->
        val isDailyTarget = target == ReminderTimePickerTarget.DAILY_LOGGING
        val timePickerState = rememberTimePickerState(
            initialHour = if (isDailyTarget) prefs.notifDailyReminderHour else prefs.notifLoanReminderHour,
            initialMinute = if (isDailyTarget) prefs.notifDailyReminderMinute else prefs.notifLoanReminderMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { activeTimePickerTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = if (isDailyTarget) {
                        if (isBn) "দৈনিক রিমাইন্ডারের সময় বেছে নিন" else "Choose Daily Reminder Time"
                    } else {
                        if (isBn) "দেনা-পাওনা রিমাইন্ডারের সময় বেছে নিন" else "Choose Dues Reminder Time"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ensureNotifPermissionIfEnabling(true)
                        if (isDailyTarget) {
                            onSetDailyReminder(true, timePickerState.hour, timePickerState.minute)
                        } else {
                            onSetLoanReminderTime(timePickerState.hour, timePickerState.minute)
                        }
                        activeTimePickerTarget = null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_time_picker_confirm")
                ) {
                    Text(if (isBn) "সংরক্ষণ করুন" else "Save Time")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { activeTimePickerTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showAddRecurringBillDialog) {
        var billName by remember { mutableStateOf("") }
        var billAmountText by remember { mutableStateOf("") }
        var selectedCycle by remember { mutableStateOf(RecurringBillCycle.MONTHLY) }
        var dueDateMillis by remember {
            mutableLongStateOf(deviceTimeContext.epochMillis + 86_400_000L)
        }
        var showDatePicker by remember { mutableStateOf(false) }
        val dueDateLabel = remember(dueDateMillis, deviceTimeContext.timeZone) {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
                timeZone = deviceTimeContext.timeZone
            }.format(Date(dueDateMillis))
        }

        AlertDialog(
            onDismissRequest = { showAddRecurringBillDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.testTag("settings_add_recurring_bill_dialog"),
            title = {
                Text(
                    text = batch1Strings.recurringBillsAddButton,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = billName,
                        onValueChange = { billName = it },
                        label = { Text(batch1Strings.recurringBillNameLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recurring_bill_name_input")
                    )
                    OutlinedTextField(
                        value = billAmountText,
                        onValueChange = { raw ->
                            billAmountText = raw.filter { it.isDigit() || it == '.' }
                        },
                        label = { Text(batch1Strings.recurringBillAmountLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recurring_bill_amount_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RecurringBillCycle.entries.forEach { cycle ->
                            val label = when (cycle) {
                                RecurringBillCycle.MONTHLY -> batch1Strings.recurringBillCycleMonthly
                                RecurringBillCycle.WEEKLY -> batch1Strings.recurringBillCycleWeekly
                                RecurringBillCycle.YEARLY -> batch1Strings.recurringBillCycleYearly
                            }
                            FilterChip(
                                selected = selectedCycle == cycle,
                                onClick = { selectedCycle = cycle },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("recurring_bill_date_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${batch1Strings.recurringBillDueDateLabel}: $dueDateLabel",
                            modifier = Modifier.padding(start = 8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = billName.trim().isNotEmpty(),
                    onClick = {
                        val trimmed = billName.trim()
                        if (trimmed.isNotEmpty()) {
                            ensureNotifPermissionIfEnabling(true)
                            val parsedAmt = billAmountText.trim().toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
                            onUpsertRecurringBill(
                                RecurringBillItem(
                                    id = UUID.randomUUID().toString(),
                                    name = trimmed,
                                    amount = parsedAmt,
                                    currencyCode = prefs.mainCurrencyCode,
                                    nextDueDateMillis = dueDateMillis,
                                    cycle = selectedCycle,
                                    isActive = true
                                )
                            )
                            showAddRecurringBillDialog = false
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("recurring_bill_save_button")
                ) {
                    Text(batch1Strings.recurringBillSaveButton)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddRecurringBillDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(batch1Strings.recurringBillCancelButton)
                }
            }
        )

        if (showDatePicker) {
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    Button(
                        onClick = {
                            datePickerState.selectedDateMillis?.let { dueDateMillis = it }
                            showDatePicker = false
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(batch1Strings.recurringBillSaveButton)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDatePicker = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(batch1Strings.recurringBillCancelButton)
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }
    }
}

@Composable
private fun StandaloneDetailHeader(
    title: String,
    closeDescription: String,
    onBack: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_alert_detail_back_button")
        ) {
            Surface(
                shape = CircleShape,
                color = crystal.glassSurfaceElevated,
                border = BorderStroke(1.dp, crystal.glassBorder),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = closeDescription,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NotificationPermissionBanners(
    isBn: Boolean,
    isSystemNotifGranted: Boolean,
    onRequestNotifPermission: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    if (!isSystemNotifGranted) {
        Surface(
            color = crystal.warningAmberBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, crystal.warningAmber.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsOff,
                    contentDescription = null,
                    tint = crystal.warningAmber,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "সিস্টেম নোটিফিকেশন বন্ধ আছে" else "System Notifications Paused",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isBn) {
                            "অ্যাপ বন্ধ থাকলেও ফোনের স্ট্যাটাস বারে স্বয়ংক্রিয় রিমাইন্ডার পেতে অনুমতি দিন।"
                        } else {
                            "Allow notifications so reminders arrive automatically in your phone's status bar even when the app is closed."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = crystal.mutedText
                    )
                }
                FilledTonalButton(
                    onClick = onRequestNotifPermission,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_notif_permission_button")
                ) {
                    Text(if (isBn) "অনুমতি দিন" else "Allow")
                }
            }
        }
    }
}

@Composable
private fun ReminderOptionNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    enabled: Boolean,
    isBn: Boolean,
    cardTestTag: String,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    Surface(
        color = crystal.glassSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, crystal.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(cardTestTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = iconTint.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = crystal.mutedText
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (enabled) iconTint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = if (enabled) iconTint.copy(alpha = 0.3f) else crystal.glassBorder
                    )
                ) {
                    Text(
                        text = if (enabled) {
                            if (isBn) "চালু" else "ON"
                        } else {
                            if (isBn) "বন্ধ" else "OFF"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = if (enabled) iconTint else crystal.mutedText,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
    }
}

@Composable
private fun NestedReminderTimeRow(
    title: String,
    subtitle: String,
    formattedTime: String,
    accentColor: Color,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    dimmed: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .alpha(if (dimmed) 0.6f else 1f)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.AccessTime,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = crystal.mutedText
            )
        }
        Surface(
            color = badgeContainerColor,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.25f))
        ) {
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = badgeContentColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun NotifToggleRow(
    label: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val crystal = LocalCrystalColors.current
    val haptics = LocalAppHaptics.current
    Surface(
        color = crystal.glassSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, crystal.glassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = iconTint.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = crystal.mutedText
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { next ->
                    haptics.trigger(HapticStyle.TOGGLE)
                    onCheckedChange(next)
                },
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun VoiceHonorificOptionCard(
    primaryLabel: String,
    secondaryLabel: String?,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalColors.current
    val primary = MaterialTheme.colorScheme.primary
    val containerColor = if (selected) {
        primary.copy(alpha = if (crystal.isDark) 0.22f else 0.12f)
    } else {
        crystal.glassSurface
    }
    val borderColor = if (selected) primary else crystal.glassBorder

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 54.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!secondaryLabel.isNullOrBlank() && !secondaryLabel.equals(primaryLabel, ignoreCase = true)) {
                    Text(
                        text = secondaryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = crystal.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = primaryLabel,
                    tint = primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

