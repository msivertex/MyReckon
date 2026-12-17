package com.example.localization

import java.util.Locale

data class AppUpdateLocalizedStrings(
    val dialogTitle: String,
    val newVersionPrefix: String,
    val updateNowButton: String,
    val laterButton: String,
    val checkUpdatesTitle: String,
    val checkingSubtitle: String,
    val latestVersionTemplate: String,
    val currentVersionTemplate: String
) {
    fun formatNewVersion(versionLabel: String): String = "$newVersionPrefix: $versionLabel"
    fun formatLatestVersion(versionLabel: String): String = latestVersionTemplate.replace("%s", versionLabel)
    fun formatCurrentVersion(versionLabel: String): String = currentVersionTemplate.replace("%s", versionLabel)
}

object AppUpdateStrings {

    /**
     * Resolves display language for the update popup and check-updates row:
     * 1. App-selected language if the user has explicitly selected one inside the app.
     * 2. Mobile device default locale otherwise, matched against all supported [AppLanguage] entries.
     * 3. Falls back to [AppLanguage.EN] if the device locale is not one of the app's supported languages.
     */
    fun resolveLanguage(
        appLanguage: AppLanguage,
        hasExplicitAppLanguage: Boolean,
        deviceLocale: Locale = Locale.getDefault()
    ): AppLanguage {
        if (hasExplicitAppLanguage) return appLanguage
        return fromDeviceLocale(deviceLocale)
    }

    fun fromDeviceLocale(locale: Locale = Locale.getDefault()): AppLanguage {
        val rawCode = locale.language.trim().lowercase(Locale.US)
        if (rawCode.isEmpty()) return AppLanguage.EN
        val normalized = when (rawCode) {
            "in" -> "id" // Legacy Java/Android ISO code for Indonesian
            "tl" -> "fil" // Tagalog -> Filipino
            else -> rawCode
        }
        return AppLanguage.entries.firstOrNull { it.code.equals(normalized, ignoreCase = true) }
            ?: AppLanguage.EN
    }

    fun forLanguage(language: AppLanguage): AppUpdateLocalizedStrings = when (language) {
        AppLanguage.BN -> AppUpdateLocalizedStrings(
            dialogTitle = "নতুন update আছে",
            newVersionPrefix = "নতুন ভার্সন",
            updateNowButton = "Update করুন",
            laterButton = "পরে",
            checkUpdatesTitle = "আপডেট চেক করুন",
            checkingSubtitle = "আপডেট যাচাই করা হচ্ছে...",
            latestVersionTemplate = "আপনি সর্বশেষ version ব্যবহার করছেন (%s)",
            currentVersionTemplate = "বর্তমান version: %s"
        )
        AppLanguage.EN -> AppUpdateLocalizedStrings(
            dialogTitle = "Update available",
            newVersionPrefix = "New version",
            updateNowButton = "Update now",
            laterButton = "Later",
            checkUpdatesTitle = "Check for updates",
            checkingSubtitle = "Checking for updates...",
            latestVersionTemplate = "You are on the latest version (%s)",
            currentVersionTemplate = "Current version: %s"
        )
        AppLanguage.AR -> AppUpdateLocalizedStrings(
            dialogTitle = "يتوفر تحديث جديد",
            newVersionPrefix = "الإصدار الجديد",
            updateNowButton = "تحديث الآن",
            laterButton = "لاحقاً",
            checkUpdatesTitle = "التحقق من التحديثات",
            checkingSubtitle = "جارٍ التحقق من التحديثات...",
            latestVersionTemplate = "أنت تستخدم أحدث إصدار (%s)",
            currentVersionTemplate = "الإصدار الحالي: %s"
        )
        AppLanguage.HI -> AppUpdateLocalizedStrings(
            dialogTitle = "नया अपडेट उपलब्ध है",
            newVersionPrefix = "नया वर्ज़न",
            updateNowButton = "अभी अपडेट करें",
            laterButton = "बाद में",
            checkUpdatesTitle = "अपडेट की जाँच करें",
            checkingSubtitle = "अपडेट की जाँच हो रही है...",
            latestVersionTemplate = "आप नवीनतम वर्ज़न का उपयोग कर रहे हैं (%s)",
            currentVersionTemplate = "वर्तमान वर्ज़न: %s"
        )
        AppLanguage.UR -> AppUpdateLocalizedStrings(
            dialogTitle = "نئی اپ ڈیٹ دستیاب ہے",
            newVersionPrefix = "نیا ورژن",
            updateNowButton = "ابھی اپ ڈیٹ کریں",
            laterButton = "بعد میں",
            checkUpdatesTitle = "اپ ڈیٹس چیک کریں",
            checkingSubtitle = "اپ ڈیٹس چیک کی جا رہی ہیں...",
            latestVersionTemplate = "آپ تازہ ترین ورژن استعمال کر رہے ہیں (%s)",
            currentVersionTemplate = "موجودہ ورژن: %s"
        )
        AppLanguage.MS -> AppUpdateLocalizedStrings(
            dialogTitle = "Kemas kini tersedia",
            newVersionPrefix = "Versi baharu",
            updateNowButton = "Kemas kini sekarang",
            laterButton = "Nanti",
            checkUpdatesTitle = "Semak kemas kini",
            checkingSubtitle = "Menyemak kemas kini...",
            latestVersionTemplate = "Anda menggunakan versi terkini (%s)",
            currentVersionTemplate = "Versi semasa: %s"
        )
        AppLanguage.IT -> AppUpdateLocalizedStrings(
            dialogTitle = "Aggiornamento disponibile",
            newVersionPrefix = "Nuova versione",
            updateNowButton = "Aggiorna ora",
            laterButton = "Più tardi",
            checkUpdatesTitle = "Controlla aggiornamenti",
            checkingSubtitle = "Controllo aggiornamenti in corso...",
            latestVersionTemplate = "Stai usando l'ultima versione (%s)",
            currentVersionTemplate = "Versione attuale: %s"
        )
        AppLanguage.ES -> AppUpdateLocalizedStrings(
            dialogTitle = "Actualización disponible",
            newVersionPrefix = "Nueva versión",
            updateNowButton = "Actualizar ahora",
            laterButton = "Más tarde",
            checkUpdatesTitle = "Buscar actualizaciones",
            checkingSubtitle = "Buscando actualizaciones...",
            latestVersionTemplate = "Tienes la última versión (%s)",
            currentVersionTemplate = "Versión actual: %s"
        )
        AppLanguage.FR -> AppUpdateLocalizedStrings(
            dialogTitle = "Mise à jour disponible",
            newVersionPrefix = "Nouvelle version",
            updateNowButton = "Mettre à jour",
            laterButton = "Plus tard",
            checkUpdatesTitle = "Rechercher des mises à jour",
            checkingSubtitle = "Recherche de mises à jour...",
            latestVersionTemplate = "Vous utilisez la dernière version (%s)",
            currentVersionTemplate = "Version actuelle : %s"
        )
        AppLanguage.DE -> AppUpdateLocalizedStrings(
            dialogTitle = "Update verfügbar",
            newVersionPrefix = "Neue Version",
            updateNowButton = "Jetzt aktualisieren",
            laterButton = "Später",
            checkUpdatesTitle = "Nach Updates suchen",
            checkingSubtitle = "Suche nach Updates...",
            latestVersionTemplate = "Sie nutzen die neueste Version (%s)",
            currentVersionTemplate = "Aktuelle Version: %s"
        )
        AppLanguage.PT -> AppUpdateLocalizedStrings(
            dialogTitle = "Atualização disponível",
            newVersionPrefix = "Nova versão",
            updateNowButton = "Atualizar agora",
            laterButton = "Mais tarde",
            checkUpdatesTitle = "Verificar atualizações",
            checkingSubtitle = "Verificando atualizações...",
            latestVersionTemplate = "Você está na versão mais recente (%s)",
            currentVersionTemplate = "Versão atual: %s"
        )
        AppLanguage.JA -> AppUpdateLocalizedStrings(
            dialogTitle = "アップデートがあります",
            newVersionPrefix = "新しいバージョン",
            updateNowButton = "今すぐアップデート",
            laterButton = "後で",
            checkUpdatesTitle = "アップデートを確認",
            checkingSubtitle = "アップデートを確認中...",
            latestVersionTemplate = "最新バージョンを使用中です (%s)",
            currentVersionTemplate = "現在のバージョン: %s"
        )
        AppLanguage.KO -> AppUpdateLocalizedStrings(
            dialogTitle = "업데이트 가능",
            newVersionPrefix = "새 버전",
            updateNowButton = "지금 업데이트",
            laterButton = "나중에",
            checkUpdatesTitle = "업데이트 확인",
            checkingSubtitle = "업데이트 확인 중...",
            latestVersionTemplate = "최신 버전을 사용 중입니다 (%s)",
            currentVersionTemplate = "현재 버전: %s"
        )
        AppLanguage.TR -> AppUpdateLocalizedStrings(
            dialogTitle = "Güncelleme mevcut",
            newVersionPrefix = "Yeni sürüm",
            updateNowButton = "Şimdi güncelle",
            laterButton = "Daha sonra",
            checkUpdatesTitle = "Güncellemeleri denetle",
            checkingSubtitle = "Güncellemeler denetleniyor...",
            latestVersionTemplate = "En son sürümü kullanıyorsunuz (%s)",
            currentVersionTemplate = "Mevcut sürüm: %s"
        )
        AppLanguage.ID -> AppUpdateLocalizedStrings(
            dialogTitle = "Pembaruan tersedia",
            newVersionPrefix = "Versi baru",
            updateNowButton = "Perbarui sekarang",
            laterButton = "Nanti",
            checkUpdatesTitle = "Periksa pembaruan",
            checkingSubtitle = "Memeriksa pembaruan...",
            latestVersionTemplate = "Anda menggunakan versi terbaru (%s)",
            currentVersionTemplate = "Versi saat ini: %s"
        )
        AppLanguage.FIL -> AppUpdateLocalizedStrings(
            dialogTitle = "May bagong update",
            newVersionPrefix = "Bagong bersyon",
            updateNowButton = "I-update ngayon",
            laterButton = "Mamaya",
            checkUpdatesTitle = "Maghanap ng update",
            checkingSubtitle = "Naghahanap ng update...",
            latestVersionTemplate = "Ginagamit mo ang pinakabagong bersyon (%s)",
            currentVersionTemplate = "Kasalukuyang bersyon: %s"
        )
        AppLanguage.ZH -> AppUpdateLocalizedStrings(
            dialogTitle = "有可用更新",
            newVersionPrefix = "新版本",
            updateNowButton = "立即更新",
            laterButton = "稍后",
            checkUpdatesTitle = "检查更新",
            checkingSubtitle = "正在检查更新...",
            latestVersionTemplate = "您已使用最新版本 (%s)",
            currentVersionTemplate = "当前版本：%s"
        )
        AppLanguage.RU -> AppUpdateLocalizedStrings(
            dialogTitle = "Доступно обновление",
            newVersionPrefix = "Новая версия",
            updateNowButton = "Обновить сейчас",
            laterButton = "Позже",
            checkUpdatesTitle = "Проверить обновления",
            checkingSubtitle = "Проверка обновлений...",
            latestVersionTemplate = "У вас последняя версия (%s)",
            currentVersionTemplate = "Текущая версия: %s"
        )
        AppLanguage.NE -> AppUpdateLocalizedStrings(
            dialogTitle = "नयाँ अपडेट उपलब्ध छ",
            newVersionPrefix = "नयाँ संस्करण",
            updateNowButton = "अहिले अपडेट गर्नुहोस्",
            laterButton = "पछि",
            checkUpdatesTitle = "अपडेट जाँच गर्नुहोस्",
            checkingSubtitle = "अपडेट जाँच हुँदैछ...",
            latestVersionTemplate = "तपाईं नवीनतम संस्करण प्रयोग गर्दै हुनुहुन्छ (%s)",
            currentVersionTemplate = "हालको संस्करण: %s"
        )
        AppLanguage.SI -> AppUpdateLocalizedStrings(
            dialogTitle = "නව යාවත්කාලීනයක් තිබේ",
            newVersionPrefix = "නව අනුවාදය",
            updateNowButton = "දැන් යාවත්කාලීන කරන්න",
            laterButton = "පසුව",
            checkUpdatesTitle = "යාවත්කාලීන පරීක්ෂා කරන්න",
            checkingSubtitle = "යාවත්කාලීන පරීක්ෂා කරමින්...",
            latestVersionTemplate = "ඔබ නවතම අනුවාදය භාවිතා කරයි (%s)",
            currentVersionTemplate = "වත්මන් අනුවාදය: %s"
        )
        AppLanguage.TA -> AppUpdateLocalizedStrings(
            dialogTitle = "புதிய புதுப்பிப்பு உள்ளது",
            newVersionPrefix = "புதிய பதிப்பு",
            updateNowButton = "இப்போது புதுப்பிக்கவும்",
            laterButton = "பின்னர்",
            checkUpdatesTitle = "புதுப்பிப்புகளைச் சரிபார்க்கவும்",
            checkingSubtitle = "புதுப்பிப்புகள் சரிபார்க்கப்படுகின்றன...",
            latestVersionTemplate = "நீங்கள் சமீபத்திய பதிப்பைப் பயன்படுத்துகிறீர்கள் (%s)",
            currentVersionTemplate = "தற்போதைய பதிப்பு: %s"
        )
        AppLanguage.MR -> AppUpdateLocalizedStrings(
            dialogTitle = "नवीन अपडेट उपलब्ध आहे",
            newVersionPrefix = "नवीन आवृत्ती",
            updateNowButton = "आता अपडेट करा",
            laterButton = "नंतर",
            checkUpdatesTitle = "अपडेट तपासा",
            checkingSubtitle = "अपडेट तपासत आहे...",
            latestVersionTemplate = "तुम्ही नवीनतम आवृत्ती वापरत आहात (%s)",
            currentVersionTemplate = "सध्याची आवृत्ती: %s"
        )
        AppLanguage.TE -> AppUpdateLocalizedStrings(
            dialogTitle = "కొత్త అప్‌డేట్ అందుబాటులో ఉంది",
            newVersionPrefix = "కొత్త వెర్షన్",
            updateNowButton = "ఇప్పుడే అప్‌డేట్ చేయండి",
            laterButton = "తర్వాత",
            checkUpdatesTitle = "అప్‌డేట్‌ల కోసం తనిఖీ చేయండి",
            checkingSubtitle = "అప్‌డేట్‌లను తనిఖీ చేస్తోంది...",
            latestVersionTemplate = "మీరు తాజా వెర్షన్‌ను ఉపయోగిస్తున్నారు (%s)",
            currentVersionTemplate = "ప్రస్తుత వెర్షన్: %s"
        )
        AppLanguage.GU -> AppUpdateLocalizedStrings(
            dialogTitle = "નવું અપડેટ ઉપલબ્ધ છે",
            newVersionPrefix = "નવું વર્ઝન",
            updateNowButton = "હવે અપડેટ કરો",
            laterButton = "પછીથી",
            checkUpdatesTitle = "અપડેટ્સ તપાસો",
            checkingSubtitle = "અપડેટ્સ તપાસી રહ્યું છે...",
            latestVersionTemplate = "તમે નવીનતમ વર્ઝન વાપરી રહ્યા છો (%s)",
            currentVersionTemplate = "વર્તમાન વર્ઝન: %s"
        )
        AppLanguage.KN -> AppUpdateLocalizedStrings(
            dialogTitle = "ಹೊಸ ಅಪ್‌ಡೇಟ್ ಲಭ್ಯವಿದೆ",
            newVersionPrefix = "ಹೊಸ ಆವೃತ್ತಿ",
            updateNowButton = "ಈಗಲೇ ಅಪ್‌ಡೇಟ್ ಮಾಡಿ",
            laterButton = "ನಂತರ",
            checkUpdatesTitle = "ಅಪ್‌ಡೇಟ್‌ಗಳನ್ನು ಪರಿಶೀಲಿಸಿ",
            checkingSubtitle = "ಅಪ್‌ಡೇಟ್‌ಗಳನ್ನು ಪರಿಶೀಲಿಸಲಾಗುತ್ತಿದೆ...",
            latestVersionTemplate = "ನೀವು ಇತ್ತೀಚಿನ ಆವೃತ್ತಿಯನ್ನು ಬಳಸುತ್ತಿದ್ದೀರಿ (%s)",
            currentVersionTemplate = "ಪ್ರಸ್ತುತ ಆವೃತ್ತಿ: %s"
        )
        AppLanguage.ML -> AppUpdateLocalizedStrings(
            dialogTitle = "പുതിയ അപ്‌ഡേറ്റ് ലഭ്യമാണ്",
            newVersionPrefix = "പുതിയ പതിപ്പ്",
            updateNowButton = "ഇപ്പോൾ അപ്‌ഡേറ്റ് ചെയ്യുക",
            laterButton = "പിന്നീട്",
            checkUpdatesTitle = "അപ്‌ഡേറ്റുകൾ പരിശോധിക്കുക",
            checkingSubtitle = "അപ്‌ഡേറ്റുകൾ പരിശോധിക്കുന്നു...",
            latestVersionTemplate = "നിങ്ങൾ ഏറ്റവും പുതിയ പതിപ്പാണ് ഉപയോഗിക്കുന്നത് (%s)",
            currentVersionTemplate = "നിലവിലെ പതിപ്പ്: %s"
        )
        AppLanguage.PA -> AppUpdateLocalizedStrings(
            dialogTitle = "ਨਵਾਂ ਅੱਪਡੇਟ ਉਪਲਬਧ ਹੈ",
            newVersionPrefix = "ਨਵਾਂ ਵਰਜ਼ਨ",
            updateNowButton = "ਹੁਣੇ ਅੱਪਡੇਟ ਕਰੋ",
            laterButton = "ਬਾਅਦ ਵਿੱਚ",
            checkUpdatesTitle = "ਅੱਪਡੇਟਾਂ ਦੀ ਜਾਂਚ ਕਰੋ",
            checkingSubtitle = "ਅੱਪਡੇਟਾਂ ਦੀ ਜਾਂਚ ਹੋ ਰਹੀ ਹੈ...",
            latestVersionTemplate = "ਤੁਸੀਂ ਨਵੀਨਤਮ ਵਰਜ਼ਨ ਵਰਤ ਰਹੇ ਹੋ (%s)",
            currentVersionTemplate = "ਮੌਜੂਦਾ ਵਰਜ਼ਨ: %s"
        )
        AppLanguage.OR -> AppUpdateLocalizedStrings(
            dialogTitle = "ନୂଆ ଅପଡେଟ୍ ଉପଲବ୍ଧ ଅଛି",
            newVersionPrefix = "ନୂଆ ସଂସ୍କରଣ",
            updateNowButton = "ଏବେ ଅପଡେଟ୍ କରନ୍ତୁ",
            laterButton = "ପରେ",
            checkUpdatesTitle = "ଅପଡେଟ୍ ଯାଞ୍ଚ କରନ୍ତୁ",
            checkingSubtitle = "ଅପଡେଟ୍ ଯାଞ୍ଚ ହେଉଛି...",
            latestVersionTemplate = "ଆପଣ ସର୍ବଶେଷ ସଂସ୍କରଣ ବ୍ୟବହାର କରୁଛନ୍ତି (%s)",
            currentVersionTemplate = "ବର୍ତ୍ତମାନ ସଂସ୍କରଣ: %s"
        )
        AppLanguage.AS -> AppUpdateLocalizedStrings(
            dialogTitle = "নতুন আপডেট উপলব্ধ আছে",
            newVersionPrefix = "নতুন সংস্কৰণ",
            updateNowButton = "এতিয়াই আপডেট কৰক",
            laterButton = "পিছত",
            checkUpdatesTitle = "আপডেট পৰীক্ষা কৰক",
            checkingSubtitle = "আপডেট পৰীক্ষা কৰা হৈছে...",
            latestVersionTemplate = "আপুনি শেহতীয়া সংস্কৰণ ব্যৱহাৰ কৰি আছে (%s)",
            currentVersionTemplate = "বৰ্তমান সংস্কৰণ: %s"
        )
        AppLanguage.MY -> AppUpdateLocalizedStrings(
            dialogTitle = "အပ်ဒိတ်အသစ် ရရှိနိုင်ပါပြီ",
            newVersionPrefix = "ဗားရှင်းအသစ်",
            updateNowButton = "ယခု အပ်ဒိတ်လုပ်မည်",
            laterButton = "နောက်မှ",
            checkUpdatesTitle = "အပ်ဒိတ်စစ်ဆေးရန်",
            checkingSubtitle = "အပ်ဒိတ်စစ်ဆေးနေသည်...",
            latestVersionTemplate = "နောက်ဆုံးဗားရှင်းကို အသုံးပြုနေပါသည် (%s)",
            currentVersionTemplate = "လက်ရှိဗားရှင်း: %s"
        )
        AppLanguage.DV -> AppUpdateLocalizedStrings(
            dialogTitle = "އައު އަޕްޑޭޓެއް ލިބެން އެބަހުރި",
            newVersionPrefix = "އައު ވާޝަން",
            updateNowButton = "މިހާރު އަޕްޑޭޓްކުރޭ",
            laterButton = "ފަހުން",
            checkUpdatesTitle = "އަޕްޑޭޓް ޗެކްކުރޭ",
            checkingSubtitle = "އަޕްޑޭޓް ޗެކްކުރަނީ...",
            latestVersionTemplate = "ތިޔަ ބޭނުންކުރަނީ އެންމެ ފަހުގެ ވާޝަން (%s)",
            currentVersionTemplate = "މިހާރުގެ ވާޝަން: %s"
        )
        AppLanguage.EL -> AppUpdateLocalizedStrings(
            dialogTitle = "Διαθέσιμη ενημέρωση",
            newVersionPrefix = "Νέα έκδοση",
            updateNowButton = "Ενημέρωση τώρα",
            laterButton = "Αργότερα",
            checkUpdatesTitle = "Έλεγχος για ενημερώσεις",
            checkingSubtitle = "Έλεγχος για ενημερώσεις...",
            latestVersionTemplate = "Χρησιμοποιείτε την πιο πρόσφατη έκδοση (%s)",
            currentVersionTemplate = "Τρέχουσα έκδοση: %s"
        )
        AppLanguage.FA -> AppUpdateLocalizedStrings(
            dialogTitle = "به‌روزرسانی جدید موجود است",
            newVersionPrefix = "نسخه جدید",
            updateNowButton = "به‌روزرسانی اکنون",
            laterButton = "بعداً",
            checkUpdatesTitle = "بررسی به‌روزرسانی‌ها",
            checkingSubtitle = "در حال بررسی به‌روزرسانی...",
            latestVersionTemplate = "شما از آخرین نسخه استفاده می‌کنید (%s)",
            currentVersionTemplate = "نسخه فعلی: %s"
        )
        AppLanguage.NL -> AppUpdateLocalizedStrings(
            dialogTitle = "Update beschikbaar",
            newVersionPrefix = "Nieuwe versie",
            updateNowButton = "Nu bijwerken",
            laterButton = "Later",
            checkUpdatesTitle = "Controleren op updates",
            checkingSubtitle = "Controleren op updates...",
            latestVersionTemplate = "Je gebruikt de nieuwste versie (%s)",
            currentVersionTemplate = "Huidige versie: %s"
        )
        AppLanguage.PL -> AppUpdateLocalizedStrings(
            dialogTitle = "Dostępna aktualizacja",
            newVersionPrefix = "Nowa wersja",
            updateNowButton = "Zaktualizuj teraz",
            laterButton = "Później",
            checkUpdatesTitle = "Sprawdź aktualizacje",
            checkingSubtitle = "Sprawdzanie aktualizacji...",
            latestVersionTemplate = "Używasz najnowszej wersji (%s)",
            currentVersionTemplate = "Obecna wersja: %s"
        )
        AppLanguage.TH -> AppUpdateLocalizedStrings(
            dialogTitle = "มีอัปเดตใหม่",
            newVersionPrefix = "เวอร์ชันใหม่",
            updateNowButton = "อัปเดตตอนนี้",
            laterButton = "ภายหลัง",
            checkUpdatesTitle = "ตรวจสอบอัปเดต",
            checkingSubtitle = "กำลังตรวจสอบอัปเดต...",
            latestVersionTemplate = "คุณกำลังใช้เวอร์ชันล่าสุด (%s)",
            currentVersionTemplate = "เวอร์ชันปัจจุบัน: %s"
        )
        AppLanguage.VI -> AppUpdateLocalizedStrings(
            dialogTitle = "Có bản cập nhật mới",
            newVersionPrefix = "Phiên bản mới",
            updateNowButton = "Cập nhật ngay",
            laterButton = "Để sau",
            checkUpdatesTitle = "Kiểm tra cập nhật",
            checkingSubtitle = "Đang kiểm tra cập nhật...",
            latestVersionTemplate = "Bạn đang dùng phiên bản mới nhất (%s)",
            currentVersionTemplate = "Phiên bản hiện tại: %s"
        )
        AppLanguage.SW -> AppUpdateLocalizedStrings(
            dialogTitle = "Sasisho linapatikana",
            newVersionPrefix = "Toleo jipya",
            updateNowButton = "Sasisha sasa",
            laterButton = "Baadaye",
            checkUpdatesTitle = "Angalia masasisho",
            checkingSubtitle = "Inaangalia masasisho...",
            latestVersionTemplate = "Unatumia toleo la hivi karibuni (%s)",
            currentVersionTemplate = "Toleo la sasa: %s"
        )
        AppLanguage.SV -> AppUpdateLocalizedStrings(
            dialogTitle = "Uppdatering tillgänglig",
            newVersionPrefix = "Ny version",
            updateNowButton = "Uppdatera nu",
            laterButton = "Senare",
            checkUpdatesTitle = "Sök efter uppdateringar",
            checkingSubtitle = "Söker efter uppdateringar...",
            latestVersionTemplate = "Du använder den senaste versionen (%s)",
            currentVersionTemplate = "Nuvarande version: %s"
        )
        AppLanguage.UK -> AppUpdateLocalizedStrings(
            dialogTitle = "Доступне оновлення",
            newVersionPrefix = "Нова версія",
            updateNowButton = "Оновити зараз",
            laterButton = "Пізніше",
            checkUpdatesTitle = "Перевірити оновлення",
            checkingSubtitle = "Перевірка оновлень...",
            latestVersionTemplate = "Ви використовуєте останню версію (%s)",
            currentVersionTemplate = "Поточна версія: %s"
        )
    }
}
