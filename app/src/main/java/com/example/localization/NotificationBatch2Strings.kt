package com.example.localization

import java.util.Locale

data class NotificationBatch2LocalizedStrings(
    // Serial 10: Unusual spend
    val unusualSpendSettingTitle: String,
    val unusualSpendSettingSubtitle: String,
    val unusualSpendNotifTitle: String,
    val unusualSpendNotifBodyTemplate: String,

    // Serial 11: Low wallet balance
    val lowWalletSettingTitle: String,
    val lowWalletSettingSubtitle: String,
    val lowWalletThresholdLabelTemplate: String,
    val lowWalletThresholdSaveButton: String,
    val lowWalletNotifTitle: String,
    val lowWalletNotifBodyTemplate: String,

    // Serial 12: Savings goal near / complete
    val savingsGoalSettingTitle: String,
    val savingsGoalSettingSubtitle: String,
    val savingsGoalNearTitleTemplate: String,
    val savingsGoalNearBodyTemplate: String,
    val savingsGoalCompleteTitleTemplate: String,
    val savingsGoalCompleteBodyTemplate: String,

    // Serial 13: Weekly & monthly summary
    val periodicSummarySettingTitle: String,
    val periodicSummarySettingSubtitle: String,
    val periodicSummaryChannelName: String,
    val weeklySummaryNotifTitle: String,
    val monthlySummaryNotifTitle: String,
    val summaryBodyTemplate: String
) {
    fun formatUnusualSpendBody(amountLabel: String, categoryLabel: String): String =
        unusualSpendNotifBodyTemplate
            .replace("%1\$s", amountLabel)
            .replace("%2\$s", categoryLabel)

    fun formatLowWalletThresholdLabel(currencyCode: String): String =
        lowWalletThresholdLabelTemplate.replace("%s", currencyCode)

    fun formatLowWalletBody(walletName: String, balanceLabel: String): String =
        lowWalletNotifBodyTemplate
            .replace("%1\$s", walletName)
            .replace("%2\$s", balanceLabel)

    fun formatSavingsGoalTitle(goalName: String, pctLabel: String, complete: Boolean): String {
        val template = if (complete) savingsGoalCompleteTitleTemplate else savingsGoalNearTitleTemplate
        return template
            .replace("%1\$s", goalName)
            .replace("%2\$s", pctLabel)
    }

    fun formatSavingsGoalBody(savedLabel: String, targetLabel: String, complete: Boolean): String {
        val template = if (complete) savingsGoalCompleteBodyTemplate else savingsGoalNearBodyTemplate
        return template
            .replace("%1\$s", savedLabel)
            .replace("%2\$s", targetLabel)
    }

    fun formatSummaryBody(incomeLabel: String, expenseLabel: String, netLabel: String): String =
        summaryBodyTemplate
            .replace("%1\$s", incomeLabel)
            .replace("%2\$s", expenseLabel)
            .replace("%3\$s", netLabel)
}

object NotificationBatch2Strings {

    fun resolveLanguage(
        appLanguage: AppLanguage,
        hasExplicitAppLanguage: Boolean,
        deviceLocale: Locale = Locale.getDefault()
    ): AppLanguage = AppUpdateStrings.resolveLanguage(
        appLanguage = appLanguage,
        hasExplicitAppLanguage = hasExplicitAppLanguage,
        deviceLocale = deviceLocale
    )

    fun forLanguage(language: AppLanguage): NotificationBatch2LocalizedStrings = when (language) {
        AppLanguage.BN -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "অস্বাভাবিক খরচ",
            unusualSpendSettingSubtitle = "কোনো একটি খরচ আপনার স্বাভাবিক খরচের চেয়ে অনেক বেশি হলে জানাবে",
            unusualSpendNotifTitle = "অস্বাভাবিক খরচ",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — এই খরচটি স্বাভাবিকের চেয়ে বেশি।",
            lowWalletSettingTitle = "ওয়ালেটে কম ব্যালেন্স",
            lowWalletSettingSubtitle = "কোনো ওয়ালেটের ব্যালেন্স নির্ধারিত সীমায় বা নিচে নামলে একবার জানাবে",
            lowWalletThresholdLabelTemplate = "সতর্কতা সীমা (%s)",
            lowWalletThresholdSaveButton = "সেভ",
            lowWalletNotifTitle = "ওয়ালেটে কম ব্যালেন্স",
            lowWalletNotifBodyTemplate = "%1\$s-এর বর্তমান ব্যালেন্স %2\$s।",
            savingsGoalSettingTitle = "সঞ্চয় লক্ষ্যের অগ্রগতি",
            savingsGoalSettingSubtitle = "সঞ্চয় লক্ষ্য ৯০% বা ১০০% পূর্ণ হলে জানাবে",
            savingsGoalNearTitleTemplate = "%1\$s প্রায় পূর্ণ (%2\$s)",
            savingsGoalNearBodyTemplate = "%2\$s লক্ষ্যের মধ্যে %1\$s জমেছে। আর একটু বাকি!",
            savingsGoalCompleteTitleTemplate = "%1\$s পূর্ণ হয়েছে! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "আপনি %2\$s সঞ্চয় লক্ষ্যের মধ্যে %1\$s অর্জন করেছেন।",
            periodicSummarySettingTitle = "সাপ্তাহিক ও মাসিক সারসংক্ষেপ",
            periodicSummarySettingSubtitle = "প্রতি সপ্তাহ ও মাসে আয়, খরচ ও নিট হিসাবের সারসংক্ষেপ জানাবে",
            periodicSummaryChannelName = "সাপ্তাহিক ও মাসিক সারসংক্ষেপ",
            weeklySummaryNotifTitle = "সাপ্তাহিক সারসংক্ষেপ",
            monthlySummaryNotifTitle = "মাসিক সারসংক্ষেপ",
            summaryBodyTemplate = "আয় %1\$s • খরচ %2\$s • নিট %3\$s"
        )

        AppLanguage.EN -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Unusual spend",
            unusualSpendSettingSubtitle = "Alerts when a single expense is much higher than your usual spend",
            unusualSpendNotifTitle = "Unusual spend",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — this expense is higher than usual.",
            lowWalletSettingTitle = "Low wallet balance",
            lowWalletSettingSubtitle = "Notifies once when a wallet drops to or below your threshold",
            lowWalletThresholdLabelTemplate = "Alert threshold (%s)",
            lowWalletThresholdSaveButton = "Save",
            lowWalletNotifTitle = "Low wallet balance",
            lowWalletNotifBodyTemplate = "%1\$s balance is now %2\$s.",
            savingsGoalSettingTitle = "Savings goal progress",
            savingsGoalSettingSubtitle = "Notifies when a savings goal reaches 90% or is completed",
            savingsGoalNearTitleTemplate = "%1\$s is nearly reached (%2\$s)",
            savingsGoalNearBodyTemplate = "Saved %1\$s of %2\$s. Almost there!",
            savingsGoalCompleteTitleTemplate = "%1\$s completed! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "You saved %1\$s of your %2\$s goal.",
            periodicSummarySettingTitle = "Weekly & monthly summary",
            periodicSummarySettingSubtitle = "Recaps your income, expenses, and net balance each week and month",
            periodicSummaryChannelName = "Weekly & Monthly Summaries",
            weeklySummaryNotifTitle = "Weekly summary",
            monthlySummaryNotifTitle = "Monthly summary",
            summaryBodyTemplate = "Income %1\$s • Expense %2\$s • Net %3\$s"
        )

        AppLanguage.AR -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "إنفاق غير معتاد",
            unusualSpendSettingSubtitle = "تنبيه عند تسجيل مصروف أعلى بكثير من إنفاقك المعتاد",
            unusualSpendNotifTitle = "إنفاق غير معتاد",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — هذا المصروف أعلى من المعتاد.",
            lowWalletSettingTitle = "رصيد محفظة منخفض",
            lowWalletSettingSubtitle = "ينبهك مرة واحدة عند انخفاض رصيد المحفظة إلى الحد المحدد أو دونه",
            lowWalletThresholdLabelTemplate = "حد التنبيه (%s)",
            lowWalletThresholdSaveButton = "حفظ",
            lowWalletNotifTitle = "رصيد محفظة منخفض",
            lowWalletNotifBodyTemplate = "رصيد %1\$s الآن %2\$s.",
            savingsGoalSettingTitle = "تقدم هدف الادخار",
            savingsGoalSettingSubtitle = "ينبهك عند وصول هدف الادخار إلى 90% أو اكتماله",
            savingsGoalNearTitleTemplate = "%1\$s قريب من الاكتمال (%2\$s)",
            savingsGoalNearBodyTemplate = "تم ادخار %1\$s من %2\$s. اقتربت من الهدف!",
            savingsGoalCompleteTitleTemplate = "اكتمل %1\$s! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "لقد ادخرت %1\$s من هدفك %2\$s.",
            periodicSummarySettingTitle = "الملخص الأسبوعي والشهري",
            periodicSummarySettingSubtitle = "ملخص للدخل والمصروفات والصافي كل أسبوع وشهر",
            periodicSummaryChannelName = "الملخصات الأسبوعية والشهرية",
            weeklySummaryNotifTitle = "الملخص الأسبوعي",
            monthlySummaryNotifTitle = "الملخص الشهري",
            summaryBodyTemplate = "الدخل %1\$s • المصروف %2\$s • الصافي %3\$s"
        )

        AppLanguage.HI -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "असामान्य खर्च",
            unusualSpendSettingSubtitle = "जब कोई खर्च आपके सामान्य खर्च से काफी अधिक हो तो अलर्ट मिलेगा",
            unusualSpendNotifTitle = "असामान्य खर्च",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — यह खर्च सामान्य से अधिक है।",
            lowWalletSettingTitle = "कम वॉलेट बैलेंस",
            lowWalletSettingSubtitle = "वॉलेट बैलेंस तय सीमा पर या उससे कम होने पर एक बार सूचना देगा",
            lowWalletThresholdLabelTemplate = "अलर्ट सीमा (%s)",
            lowWalletThresholdSaveButton = "सेव करें",
            lowWalletNotifTitle = "कम वॉलेट बैलेंस",
            lowWalletNotifBodyTemplate = "%1\$s का बैलेंस अब %2\$s है।",
            savingsGoalSettingTitle = "बचत लक्ष्य प्रगति",
            savingsGoalSettingSubtitle = "बचत लक्ष्य 90% या 100% पूरा होने पर सूचित करेगा",
            savingsGoalNearTitleTemplate = "%1\$s लगभग पूरा (%2\$s)",
            savingsGoalNearBodyTemplate = "%2\$s में से %1\$s की बचत हुई। लगभग पहुंच गए!",
            savingsGoalCompleteTitleTemplate = "%1\$s पूरा हुआ! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "आपने %2\$s लक्ष्य में से %1\$s बचा लिए हैं।",
            periodicSummarySettingTitle = "साप्ताहिक और मासिक सारांश",
            periodicSummarySettingSubtitle = "हर सप्ताह और महीने आय, खर्च और शुद्ध बचत का सारांश",
            periodicSummaryChannelName = "साप्ताहिक और मासिक सारांश",
            weeklySummaryNotifTitle = "साप्ताहिक सारांश",
            monthlySummaryNotifTitle = "मासिक सारांश",
            summaryBodyTemplate = "आय %1\$s • खर्च %2\$s • शुद्ध %3\$s"
        )

        AppLanguage.UR -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "غیر معمولی خرچ",
            unusualSpendSettingSubtitle = "جب کوئی خرچ آپ کے معمول کے خرچ سے کافی زیادہ ہو تو اطلاع دے گا",
            unusualSpendNotifTitle = "غیر معمولی خرچ",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — یہ خرچ معمول سے زیادہ ہے۔",
            lowWalletSettingTitle = "کم والیٹ بیلنس",
            lowWalletSettingSubtitle = "والیٹ کا بیلنس مقررہ حد یا اس سے کم ہونے پر ایک بار اطلاع دے گا",
            lowWalletThresholdLabelTemplate = "اطلاع کی حد (%s)",
            lowWalletThresholdSaveButton = "محفوظ کریں",
            lowWalletNotifTitle = "کم والیٹ بیلنس",
            lowWalletNotifBodyTemplate = "%1\$s کا موجودہ بیلنس %2\$s ہے۔",
            savingsGoalSettingTitle = "بچت ہدف کی پیشرفت",
            savingsGoalSettingSubtitle = "بچت کا ہدف 90% یا 100% مکمل ہونے پر اطلاع دے گا",
            savingsGoalNearTitleTemplate = "%1\$s تکمیل کے قریب (%2\$s)",
            savingsGoalNearBodyTemplate = "%2\$s میں سے %1\$s بچا لیے گئے۔ بس تھوڑا باقی!",
            savingsGoalCompleteTitleTemplate = "%1\$s مکمل ہو گیا! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "آپ نے اپنے %2\$s ہدف میں سے %1\$s بچا لیے۔",
            periodicSummarySettingTitle = "ہفتہ وار اور ماہانہ خلاصہ",
            periodicSummarySettingSubtitle = "ہر ہفتے اور مہینے آمدنی، اخراجات اور خالص بیلنس کا خلاصہ",
            periodicSummaryChannelName = "ہفتہ وار اور ماہانہ خلاصے",
            weeklySummaryNotifTitle = "ہفتہ وار خلاصہ",
            monthlySummaryNotifTitle = "ماہانہ خلاصہ",
            summaryBodyTemplate = "آمدنی %1\$s • خرچ %2\$s • خالص %3\$s"
        )

        AppLanguage.MS -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Perbelanjaan luar biasa",
            unusualSpendSettingSubtitle = "Amaran apabila satu perbelanjaan jauh lebih tinggi daripada biasa",
            unusualSpendNotifTitle = "Perbelanjaan luar biasa",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — perbelanjaan ini lebih tinggi daripada biasa.",
            lowWalletSettingTitle = "Baki dompet rendah",
            lowWalletSettingSubtitle = "Memberitahu sekali apabila baki dompet turun ke atau di bawah had anda",
            lowWalletThresholdLabelTemplate = "Had amaran (%s)",
            lowWalletThresholdSaveButton = "Simpan",
            lowWalletNotifTitle = "Baki dompet rendah",
            lowWalletNotifBodyTemplate = "Baki %1\$s kini %2\$s.",
            savingsGoalSettingTitle = "Kemajuan sasaran simpanan",
            savingsGoalSettingSubtitle = "Memberitahu apabila sasaran simpanan mencapai 90% atau selesai",
            savingsGoalNearTitleTemplate = "%1\$s hampir tercapai (%2\$s)",
            savingsGoalNearBodyTemplate = "Disimpan %1\$s daripada %2\$s. Hampir siap!",
            savingsGoalCompleteTitleTemplate = "%1\$s tercapai! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Anda telah menyimpan %1\$s daripada sasaran %2\$s.",
            periodicSummarySettingTitle = "Ringkasan mingguan & bulanan",
            periodicSummarySettingSubtitle = "Ringkasan pendapatan, perbelanjaan dan baki bersih setiap minggu dan bulan",
            periodicSummaryChannelName = "Ringkasan Mingguan & Bulanan",
            weeklySummaryNotifTitle = "Ringkasan mingguan",
            monthlySummaryNotifTitle = "Ringkasan bulanan",
            summaryBodyTemplate = "Pendapatan %1\$s • Perbelanjaan %2\$s • Bersih %3\$s"
        )

        AppLanguage.IT -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Spesa insolita",
            unusualSpendSettingSubtitle = "Avvisa quando una singola spesa è molto più alta del solito",
            unusualSpendNotifTitle = "Spesa insolita",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — questa spesa è più alta del solito.",
            lowWalletSettingTitle = "Saldo portafoglio basso",
            lowWalletSettingSubtitle = "Avvisa una volta quando un portafoglio scende sotto la soglia",
            lowWalletThresholdLabelTemplate = "Soglia avviso (%s)",
            lowWalletThresholdSaveButton = "Salva",
            lowWalletNotifTitle = "Saldo portafoglio basso",
            lowWalletNotifBodyTemplate = "Il saldo di %1\$s ora è %2\$s.",
            savingsGoalSettingTitle = "Progresso obiettivo risparmio",
            savingsGoalSettingSubtitle = "Avvisa quando un obiettivo raggiunge il 90% o è completato",
            savingsGoalNearTitleTemplate = "%1\$s quasi raggiunto (%2\$s)",
            savingsGoalNearBodyTemplate = "Risparmiati %1\$s su %2\$s. Ci sei quasi!",
            savingsGoalCompleteTitleTemplate = "%1\$s completato! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Hai risparmiato %1\$s sul tuo obiettivo di %2\$s.",
            periodicSummarySettingTitle = "Riepilogo settimanale e mensile",
            periodicSummarySettingSubtitle = "Riepilogo di entrate, uscite e saldo netto ogni settimana e mese",
            periodicSummaryChannelName = "Riepiloghi settimanali e mensili",
            weeklySummaryNotifTitle = "Riepilogo settimanale",
            monthlySummaryNotifTitle = "Riepilogo mensile",
            summaryBodyTemplate = "Entrate %1\$s • Uscite %2\$s • Netto %3\$s"
        )

        AppLanguage.ES -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Gasto inusual",
            unusualSpendSettingSubtitle = "Avisa cuando un gasto es mucho mayor de lo habitual",
            unusualSpendNotifTitle = "Gasto inusual",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — este gasto es más alto de lo habitual.",
            lowWalletSettingTitle = "Saldo bajo en cartera",
            lowWalletSettingSubtitle = "Avisa una vez cuando una cartera baja hasta tu límite o menos",
            lowWalletThresholdLabelTemplate = "Límite de alerta (%s)",
            lowWalletThresholdSaveButton = "Guardar",
            lowWalletNotifTitle = "Saldo bajo en cartera",
            lowWalletNotifBodyTemplate = "El saldo de %1\$s ahora es %2\$s.",
            savingsGoalSettingTitle = "Progreso de meta de ahorro",
            savingsGoalSettingSubtitle = "Avisa cuando una meta alcanza el 90% o se completa",
            savingsGoalNearTitleTemplate = "%1\$s casi alcanzada (%2\$s)",
            savingsGoalNearBodyTemplate = "Ahorrado %1\$s de %2\$s. ¡Ya casi llegas!",
            savingsGoalCompleteTitleTemplate = "¡%1\$s completada! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Ahorraste %1\$s de tu meta de %2\$s.",
            periodicSummarySettingTitle = "Resumen semanal y mensual",
            periodicSummarySettingSubtitle = "Resumen de ingresos, gastos y neto cada semana y mes",
            periodicSummaryChannelName = "Resúmenes semanales y mensuales",
            weeklySummaryNotifTitle = "Resumen semanal",
            monthlySummaryNotifTitle = "Resumen mensual",
            summaryBodyTemplate = "Ingresos %1\$s • Gastos %2\$s • Neto %3\$s"
        )

        AppLanguage.FR -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Dépense inhabituelle",
            unusualSpendSettingSubtitle = "Alerte lorsqu'une dépense est bien plus élevée que d'habitude",
            unusualSpendNotifTitle = "Dépense inhabituelle",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — cette dépense est plus élevée que d'habitude.",
            lowWalletSettingTitle = "Solde de portefeuille bas",
            lowWalletSettingSubtitle = "Prévient une fois lorsqu'un portefeuille passe sous votre seuil",
            lowWalletThresholdLabelTemplate = "Seuil d'alerte (%s)",
            lowWalletThresholdSaveButton = "Enregistrer",
            lowWalletNotifTitle = "Solde de portefeuille bas",
            lowWalletNotifBodyTemplate = "Le solde de %1\$s est maintenant de %2\$s.",
            savingsGoalSettingTitle = "Objectif d'épargne",
            savingsGoalSettingSubtitle = "Prévient lorsqu'un objectif atteint 90 % ou est terminé",
            savingsGoalNearTitleTemplate = "%1\$s presque atteint (%2\$s)",
            savingsGoalNearBodyTemplate = "%1\$s épargnés sur %2\$s. Vous y êtes presque !",
            savingsGoalCompleteTitleTemplate = "%1\$s atteint ! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Vous avez épargné %1\$s sur votre objectif de %2\$s.",
            periodicSummarySettingTitle = "Résumé hebdomadaire et mensuel",
            periodicSummarySettingSubtitle = "Bilan des revenus, dépenses et solde net chaque semaine et mois",
            periodicSummaryChannelName = "Résumés hebdomadaires et mensuels",
            weeklySummaryNotifTitle = "Résumé hebdomadaire",
            monthlySummaryNotifTitle = "Résumé mensuel",
            summaryBodyTemplate = "Revenus %1\$s • Dépenses %2\$s • Net %3\$s"
        )

        AppLanguage.DE -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Ungewöhnliche Ausgabe",
            unusualSpendSettingSubtitle = "Meldet, wenn eine einzelne Ausgabe deutlich höher als üblich ist",
            unusualSpendNotifTitle = "Ungewöhnliche Ausgabe",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — diese Ausgabe ist höher als üblich.",
            lowWalletSettingTitle = "Niedriges Guthaben",
            lowWalletSettingSubtitle = "Benachrichtigt einmalig, wenn ein Konto auf oder unter deinen Grenzwert fällt",
            lowWalletThresholdLabelTemplate = "Warnschwelle (%s)",
            lowWalletThresholdSaveButton = "Speichern",
            lowWalletNotifTitle = "Niedriges Guthaben",
            lowWalletNotifBodyTemplate = "Der Kontostand von %1\$s beträgt jetzt %2\$s.",
            savingsGoalSettingTitle = "Sparziel-Fortschritt",
            savingsGoalSettingSubtitle = "Benachrichtigt bei 90 % oder vollständig erreichtem Sparziel",
            savingsGoalNearTitleTemplate = "%1\$s fast erreicht (%2\$s)",
            savingsGoalNearBodyTemplate = "%1\$s von %2\$s gespart. Fast geschafft!",
            savingsGoalCompleteTitleTemplate = "%1\$s erreicht! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Du hast %1\$s deines Ziels %2\$s gespart.",
            periodicSummarySettingTitle = "Wochen- & Monatsübersicht",
            periodicSummarySettingSubtitle = "Zusammenfassung von Einnahmen, Ausgaben und Netto jede Woche und jeden Monat",
            periodicSummaryChannelName = "Wochen- & Monatsübersichten",
            weeklySummaryNotifTitle = "Wochenübersicht",
            monthlySummaryNotifTitle = "Monatsübersicht",
            summaryBodyTemplate = "Einnahmen %1\$s • Ausgaben %2\$s • Netto %3\$s"
        )

        AppLanguage.PT -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Gasto incomum",
            unusualSpendSettingSubtitle = "Avisa quando uma despesa é muito maior do que o habitual",
            unusualSpendNotifTitle = "Gasto incomum",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — esta despesa é maior do que o habitual.",
            lowWalletSettingTitle = "Saldo baixo na carteira",
            lowWalletSettingSubtitle = "Notifica uma vez quando o saldo cai para o limite ou abaixo",
            lowWalletThresholdLabelTemplate = "Limite de alerta (%s)",
            lowWalletThresholdSaveButton = "Salvar",
            lowWalletNotifTitle = "Saldo baixo na carteira",
            lowWalletNotifBodyTemplate = "O saldo de %1\$s agora é %2\$s.",
            savingsGoalSettingTitle = "Progresso da meta de economia",
            savingsGoalSettingSubtitle = "Notifica quando uma meta atinge 90% ou é concluída",
            savingsGoalNearTitleTemplate = "%1\$s quase concluída (%2\$s)",
            savingsGoalNearBodyTemplate = "Economizado %1\$s de %2\$s. Quase lá!",
            savingsGoalCompleteTitleTemplate = "%1\$s concluída! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Você economizou %1\$s da sua meta de %2\$s.",
            periodicSummarySettingTitle = "Resumo semanal e mensal",
            periodicSummarySettingSubtitle = "Resumo de receitas, despesas e saldo líquido toda semana e mês",
            periodicSummaryChannelName = "Resumos semanais e mensais",
            weeklySummaryNotifTitle = "Resumo semanal",
            monthlySummaryNotifTitle = "Resumo mensal",
            summaryBodyTemplate = "Receitas %1\$s • Despesas %2\$s • Líquido %3\$s"
        )

        AppLanguage.JA -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "通常より多い支出",
            unusualSpendSettingSubtitle = "1回の支出が普段より大幅に高いときに通知します",
            unusualSpendNotifTitle = "通常より多い支出",
            unusualSpendNotifBodyTemplate = "%1\$s（%2\$s）— 普段より高い支出です。",
            lowWalletSettingTitle = "残高低下アラート",
            lowWalletSettingSubtitle = "口座残高が設定金額以下になったときに一度だけ通知します",
            lowWalletThresholdLabelTemplate = "通知しきい値 (%s)",
            lowWalletThresholdSaveButton = "保存",
            lowWalletNotifTitle = "残高低下アラート",
            lowWalletNotifBodyTemplate = "%1\$sの残高が%2\$sになりました。",
            savingsGoalSettingTitle = "貯蓄目標の進捗",
            savingsGoalSettingSubtitle = "貯蓄目標が90%または100%に達したときに通知します",
            savingsGoalNearTitleTemplate = "%1\$sがもうすぐ達成（%2\$s）",
            savingsGoalNearBodyTemplate = "%2\$sのうち%1\$sを貯蓄しました。あと少しです！",
            savingsGoalCompleteTitleTemplate = "%1\$sを達成しました！（%2\$s）",
            savingsGoalCompleteBodyTemplate = "目標%2\$sに対して%1\$sを貯蓄しました。",
            periodicSummarySettingTitle = "週間・月間サマリー",
            periodicSummarySettingSubtitle = "毎週・毎月の収入、支出、収支をまとめてお知らせします",
            periodicSummaryChannelName = "週間・月間サマリー",
            weeklySummaryNotifTitle = "週間サマリー",
            monthlySummaryNotifTitle = "月間サマリー",
            summaryBodyTemplate = "収入 %1\$s • 支出 %2\$s • 収支 %3\$s"
        )

        AppLanguage.KO -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "평소보다 큰 지출",
            unusualSpendSettingSubtitle = "단일 지출이 평소보다 훨씬 클 때 알림을 보냅니다",
            unusualSpendNotifTitle = "평소보다 큰 지출",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — 평소보다 높은 지출입니다.",
            lowWalletSettingTitle = "지갑 잔액 부족",
            lowWalletSettingSubtitle = "지갑 잔액이 설정 기준 이하로 떨어지면 한 번 알려줍니다",
            lowWalletThresholdLabelTemplate = "알림 기준 (%s)",
            lowWalletThresholdSaveButton = "저장",
            lowWalletNotifTitle = "지갑 잔액 부족",
            lowWalletNotifBodyTemplate = "%1\$s 잔액이 %2\$s입니다.",
            savingsGoalSettingTitle = "저축 목표 진행률",
            savingsGoalSettingSubtitle = "저축 목표가 90% 또는 100%에 도달하면 알려줍니다",
            savingsGoalNearTitleTemplate = "%1\$s 달성 임박 (%2\$s)",
            savingsGoalNearBodyTemplate = "%2\$s 중 %1\$s 저축했습니다. 거의 다 왔어요!",
            savingsGoalCompleteTitleTemplate = "%1\$s 달성 완료! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "목표 %2\$s 중 %1\$s을 저축했습니다.",
            periodicSummarySettingTitle = "주간 및 월간 요약",
            periodicSummarySettingSubtitle = "매주 및 매월 수입, 지출, 순잔액을 요약해 드립니다",
            periodicSummaryChannelName = "주간 및 월간 요약",
            weeklySummaryNotifTitle = "주간 요약",
            monthlySummaryNotifTitle = "월간 요약",
            summaryBodyTemplate = "수입 %1\$s • 지출 %2\$s • 순액 %3\$s"
        )

        AppLanguage.TR -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Olağan dışı harcama",
            unusualSpendSettingSubtitle = "Tek bir harcama normal harcamandan çok yüksekse uyarır",
            unusualSpendNotifTitle = "Olağan dışı harcama",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — bu harcama normalden yüksek.",
            lowWalletSettingTitle = "Düşük cüzdan bakiyesi",
            lowWalletSettingSubtitle = "Cüzdan bakiyesi belirlediğin sınıra veya altına inince bir kez bildirir",
            lowWalletThresholdLabelTemplate = "Uyarı eşiği (%s)",
            lowWalletThresholdSaveButton = "Kaydet",
            lowWalletNotifTitle = "Düşük cüzdan bakiyesi",
            lowWalletNotifBodyTemplate = "%1\$s bakiyesi şu an %2\$s.",
            savingsGoalSettingTitle = "Birikim hedefi ilerlemesi",
            savingsGoalSettingSubtitle = "Birikim hedefi %90'a ulaştığında veya tamamlandığında bildirir",
            savingsGoalNearTitleTemplate = "%1\$s neredeyse tamam (%2\$s)",
            savingsGoalNearBodyTemplate = "%2\$s hedefin %1\$s kadarı birikti. Az kaldı!",
            savingsGoalCompleteTitleTemplate = "%1\$s tamamlandı! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "%2\$s hedefinin %1\$s kadarını biriktirdin.",
            periodicSummarySettingTitle = "Haftalık ve aylık özet",
            periodicSummarySettingSubtitle = "Her hafta ve ay gelir, gider ve net bakiyeni özetler",
            periodicSummaryChannelName = "Haftalık ve Aylık Özetler",
            weeklySummaryNotifTitle = "Haftalık özet",
            monthlySummaryNotifTitle = "Aylık özet",
            summaryBodyTemplate = "Gelir %1\$s • Gider %2\$s • Net %3\$s"
        )

        AppLanguage.ID -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Pengeluaran tidak biasa",
            unusualSpendSettingSubtitle = "Memberi tahu saat satu pengeluaran jauh lebih tinggi dari biasanya",
            unusualSpendNotifTitle = "Pengeluaran tidak biasa",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — pengeluaran ini lebih tinggi dari biasanya.",
            lowWalletSettingTitle = "Saldo dompet rendah",
            lowWalletSettingSubtitle = "Memberi tahu sekali saat saldo dompet turun ke atau di bawah batas",
            lowWalletThresholdLabelTemplate = "Batas peringatan (%s)",
            lowWalletThresholdSaveButton = "Simpan",
            lowWalletNotifTitle = "Saldo dompet rendah",
            lowWalletNotifBodyTemplate = "Saldo %1\$s sekarang %2\$s.",
            savingsGoalSettingTitle = "Progres target tabungan",
            savingsGoalSettingSubtitle = "Memberi tahu saat target tabungan mencapai 90% atau selesai",
            savingsGoalNearTitleTemplate = "%1\$s hampir tercapai (%2\$s)",
            savingsGoalNearBodyTemplate = "Terkumpul %1\$s dari %2\$s. Sedikit lagi!",
            savingsGoalCompleteTitleTemplate = "%1\$s tercapai! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Kamu menabung %1\$s dari target %2\$s.",
            periodicSummarySettingTitle = "Ringkasan mingguan & bulanan",
            periodicSummarySettingSubtitle = "Ringkasan pemasukan, pengeluaran, dan bersih tiap minggu dan bulan",
            periodicSummaryChannelName = "Ringkasan Mingguan & Bulanan",
            weeklySummaryNotifTitle = "Ringkasan mingguan",
            monthlySummaryNotifTitle = "Ringkasan bulanan",
            summaryBodyTemplate = "Pemasukan %1\$s • Pengeluaran %2\$s • Bersih %3\$s"
        )

        AppLanguage.FIL -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Hindi karaniwang gastos",
            unusualSpendSettingSubtitle = "Nag-aabiso kapag mas mataas kaysa karaniwan ang isang gastos",
            unusualSpendNotifTitle = "Hindi karaniwang gastos",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — mas mataas ang gastos na ito kaysa karaniwan.",
            lowWalletSettingTitle = "Mababang balanse ng wallet",
            lowWalletSettingSubtitle = "Nag-aabiso nang isang beses kapag bumaba ang balanse sa itinakdang limit",
            lowWalletThresholdLabelTemplate = "Limit ng alerto (%s)",
            lowWalletThresholdSaveButton = "I-save",
            lowWalletNotifTitle = "Mababang balanse ng wallet",
            lowWalletNotifBodyTemplate = "Ang balanse ng %1\$s ay %2\$s na lang.",
            savingsGoalSettingTitle = "Usad ng layunin sa ipon",
            savingsGoalSettingSubtitle = "Nag-aabiso kapag umabot sa 90% o natapos ang layunin sa ipon",
            savingsGoalNearTitleTemplate = "Malapit nang maabot ang %1\$s (%2\$s)",
            savingsGoalNearBodyTemplate = "Nakaipon ng %1\$s sa %2\$s. Kaunti na lang!",
            savingsGoalCompleteTitleTemplate = "Nakumpleto ang %1\$s! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Nakaipon ka ng %1\$s mula sa layuning %2\$s.",
            periodicSummarySettingTitle = "Lingguhan at buwanang buod",
            periodicSummarySettingSubtitle = "Buod ng kita, gastos, at netong balanse bawat linggo at buwan",
            periodicSummaryChannelName = "Lingguhan at Buwanang Buod",
            weeklySummaryNotifTitle = "Lingguhang buod",
            monthlySummaryNotifTitle = "Buwanang buod",
            summaryBodyTemplate = "Kita %1\$s • Gastos %2\$s • Neto %3\$s"
        )

        AppLanguage.ZH -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "异常支出",
            unusualSpendSettingSubtitle = "当单笔支出远高于平时消费水平时提醒您",
            unusualSpendNotifTitle = "异常支出",
            unusualSpendNotifBodyTemplate = "%1\$s（%2\$s）— 此笔支出高于平时。",
            lowWalletSettingTitle = "钱包余额偏低",
            lowWalletSettingSubtitle = "当账户余额降至您设置的阈值或以下时提醒一次",
            lowWalletThresholdLabelTemplate = "提醒阈值 (%s)",
            lowWalletThresholdSaveButton = "保存",
            lowWalletNotifTitle = "钱包余额偏低",
            lowWalletNotifBodyTemplate = "%1\$s 当前余额为 %2\$s。",
            savingsGoalSettingTitle = "储蓄目标进度",
            savingsGoalSettingSubtitle = "当储蓄目标达到 90% 或完成时通知您",
            savingsGoalNearTitleTemplate = "%1\$s 即将达成（%2\$s）",
            savingsGoalNearBodyTemplate = "已存 %1\$s / %2\$s，就差一点了！",
            savingsGoalCompleteTitleTemplate = "%1\$s 已达成！（%2\$s）",
            savingsGoalCompleteBodyTemplate = "您已为 %2\$s 目标存入 %1\$s。",
            periodicSummarySettingTitle = "每周与每月摘要",
            periodicSummarySettingSubtitle = "每周和每月汇总您的收入、支出与净结余",
            periodicSummaryChannelName = "每周与每月摘要",
            weeklySummaryNotifTitle = "每周摘要",
            monthlySummaryNotifTitle = "每月摘要",
            summaryBodyTemplate = "收入 %1\$s • 支出 %2\$s • 净结余 %3\$s"
        )

        AppLanguage.RU -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "Необычная трата",
            unusualSpendSettingSubtitle = "Предупреждает, если одна трата намного выше обычной",
            unusualSpendNotifTitle = "Необычная трата",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — эта трата выше обычной.",
            lowWalletSettingTitle = "Низкий баланс кошелька",
            lowWalletSettingSubtitle = "Уведомляет один раз, когда баланс опускается до порога или ниже",
            lowWalletThresholdLabelTemplate = "Порог уведомления (%s)",
            lowWalletThresholdSaveButton = "Сохранить",
            lowWalletNotifTitle = "Низкий баланс кошелька",
            lowWalletNotifBodyTemplate = "Баланс %1\$s сейчас %2\$s.",
            savingsGoalSettingTitle = "Прогресс цели накоплений",
            savingsGoalSettingSubtitle = "Уведомляет при достижении 90% или 100% цели накоплений",
            savingsGoalNearTitleTemplate = "%1\$s почти достигнута (%2\$s)",
            savingsGoalNearBodyTemplate = "Накоплено %1\$s из %2\$s. Почти готово!",
            savingsGoalCompleteTitleTemplate = "%1\$s достигнута! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "Вы накопили %1\$s из цели %2\$s.",
            periodicSummarySettingTitle = "Итоги недели и месяца",
            periodicSummarySettingSubtitle = "Сводка доходов, расходов и остатка каждую неделю и месяц",
            periodicSummaryChannelName = "Еженедельные и ежемесячные итоги",
            weeklySummaryNotifTitle = "Итоги недели",
            monthlySummaryNotifTitle = "Итоги месяца",
            summaryBodyTemplate = "Доход %1\$s • Расход %2\$s • Итог %3\$s"
        )

        AppLanguage.NE -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "असामान्य खर्च",
            unusualSpendSettingSubtitle = "कुनै एक खर्च सामान्यभन्दा धेरै बढी भएमा जानकारी दिनेछ",
            unusualSpendNotifTitle = "असामान्य खर्च",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — यो खर्च सामान्यभन्दा बढी छ।",
            lowWalletSettingTitle = "कम वालेट ब्यालेन्स",
            lowWalletSettingSubtitle = "वालेटको ब्यालेन्स तोकिएको सीमा वा तल झरेमा एकपटक जानकारी दिनेछ",
            lowWalletThresholdLabelTemplate = "चेतावनी सीमा (%s)",
            lowWalletThresholdSaveButton = "सेभ",
            lowWalletNotifTitle = "कम वालेट ब्यालेन्स",
            lowWalletNotifBodyTemplate = "%1\$s को हालको ब्यालेन्स %2\$s छ।",
            savingsGoalSettingTitle = "बचत लक्ष्य प्रगति",
            savingsGoalSettingSubtitle = "बचत लक्ष्य ९०% वा १००% पूरा हुँदा जानकारी दिनेछ",
            savingsGoalNearTitleTemplate = "%1\$s लगभग पूरा (%2\$s)",
            savingsGoalNearBodyTemplate = "%2\$s मध्ये %1\$s बचत भयो। लगभग पुग्यो!",
            savingsGoalCompleteTitleTemplate = "%1\$s पूरा भयो! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "तपाईंले %2\$s लक्ष्यमध्ये %1\$s बचत गर्नुभयो।",
            periodicSummarySettingTitle = "साप्ताहिक र मासिक सारांश",
            periodicSummarySettingSubtitle = "हरेक हप्ता र महिनामा आम्दानी, खर्च र खुद बचतको सारांश",
            periodicSummaryChannelName = "साप्ताहिक र मासिक सारांश",
            weeklySummaryNotifTitle = "साप्ताहिक सारांश",
            monthlySummaryNotifTitle = "मासिक सारांश",
            summaryBodyTemplate = "आम्दानी %1\$s • खर्च %2\$s • खुद %3\$s"
        )

        AppLanguage.SI -> NotificationBatch2LocalizedStrings(
            unusualSpendSettingTitle = "අසාමාන්‍ය වියදම",
            unusualSpendSettingSubtitle = "තනි වියදමක් සාමාන්‍යයට වඩා බෙහෙවින් වැඩි වූ විට දැනුම් දෙයි",
            unusualSpendNotifTitle = "අසාමාන්‍ය වියදම",
            unusualSpendNotifBodyTemplate = "%1\$s (%2\$s) — මෙම වියදම සාමාන්‍යයට වඩා වැඩිය.",
            lowWalletSettingTitle = "අඩු පසුම්බි ශේෂය",
            lowWalletSettingSubtitle = "පසුම්බි ශේෂය ඔබේ සීමාවට හෝ ඊට පහළට ගිය විට එක් වරක් දැනුම් දෙයි",
            lowWalletThresholdLabelTemplate = "දැනුම්දීමේ සීමාව (%s)",
            lowWalletThresholdSaveButton = "සුරකින්න",
            lowWalletNotifTitle = "අඩු පසුම්බි ශේෂය",
            lowWalletNotifBodyTemplate = "%1\$s ශේෂය දැන් %2\$s කි.",
            savingsGoalSettingTitle = "ඉතුරුම් ඉලක්ක ප්‍රගතිය",
            savingsGoalSettingSubtitle = "ඉතුරුම් ඉලක්කයක් 90% හෝ 100% සම්පූර්ණ වූ විට දැනුම් දෙයි",
            savingsGoalNearTitleTemplate = "%1\$s ආසන්නයි (%2\$s)",
            savingsGoalNearBodyTemplate = "%2\$s න් %1\$s ඉතිරි කර ඇත. තව ටිකයි!",
            savingsGoalCompleteTitleTemplate = "%1\$s සම්පූර්ණයි! (%2\$s)",
            savingsGoalCompleteBodyTemplate = "ඔබ %2\$s ඉලක්කයෙන් %1\$s ඉතිරි කළා.",
            periodicSummarySettingTitle = "සතිපතා සහ මාසික සාරාංශය",
            periodicSummarySettingSubtitle = "සෑම සතියකම සහ මාසයකම ආදායම, වියදම සහ ශුද්ධ ශේෂය",
            periodicSummaryChannelName = "සතිපතා සහ මාසික සාරාංශ",
            weeklySummaryNotifTitle = "සතිපතා සාරාංශය",
            monthlySummaryNotifTitle = "මාසික සාරාංශය",
            summaryBodyTemplate = "ආදායම %1\$s • වියදම %2\$s • ශුද්ධ %3\$s"
        )

        else -> NotificationBatch2StringsPart2.forLanguage(language)
    }
}
