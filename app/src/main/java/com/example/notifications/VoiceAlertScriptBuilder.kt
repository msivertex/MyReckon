package com.example.notifications

import com.example.localization.AppLanguage

enum class VoiceAlertHonorific(val code: String) {
    SIR("SIR"),
    MADAM("MADAM");

    companion object {
        fun fromCode(raw: String?): VoiceAlertHonorific =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: SIR
    }
}

enum class VoiceAlertDayPart {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT
}

data class VoiceAlertMessage(
    val title: String,
    val body: String,
    val spokenText: String,
    val dayPart: VoiceAlertDayPart,
    val language: AppLanguage,
    val honorific: VoiceAlertHonorific
)

/**
 * Generates localized, privacy-safe time-of-day voice alerts and matching notification copy
 * in whichever [AppLanguage] is currently active in the app.
 *
 * Guarantees:
 * - Always greets by time of day (Morning, Afternoon, Evening, or Night) + selected Sir/Madam address.
 * - Followed by a brief reminder to add today's entries/expenses.
 * - Never includes "Assalamu Alaikum" (or salam variants) in any language.
 * - Never speaks or displays account balances, amounts, wallet names, or sensitive financial details.
 */
object VoiceAlertScriptBuilder {

    fun resolveDayPart(hourOfDay: Int): VoiceAlertDayPart {
        val safeHour = hourOfDay.coerceIn(0, 23)
        return when (safeHour) {
            in 5..11 -> VoiceAlertDayPart.MORNING
            in 12..16 -> VoiceAlertDayPart.AFTERNOON
            in 17..20 -> VoiceAlertDayPart.EVENING
            else -> VoiceAlertDayPart.NIGHT
        }
    }

    fun featureTitle(language: AppLanguage): String = when (language) {
        AppLanguage.BN -> "ভয়েস অ্যালার্ট"
        AppLanguage.AR -> "التنبيه الصوتي"
        AppLanguage.HI -> "वॉइस अलर्ट"
        AppLanguage.UR -> "وائس الرٹ"
        AppLanguage.MS -> "Amaran Suara"
        AppLanguage.IT -> "Avviso Vocale"
        AppLanguage.ES -> "Alerta de Voz"
        AppLanguage.FR -> "Alerte Vocale"
        AppLanguage.DE -> "Sprachhinweis"
        AppLanguage.PT -> "Alerta de Voz"
        AppLanguage.JA -> "音声アラート"
        AppLanguage.KO -> "음성 알림"
        AppLanguage.TR -> "Sesli Uyarı"
        AppLanguage.ID -> "Peringatan Suara"
        AppLanguage.FIL -> "Voice Alert"
        AppLanguage.ZH -> "语音提醒"
        AppLanguage.RU -> "Голосовое оповещение"
        AppLanguage.NE -> "भ्वाइस अलर्ट"
        AppLanguage.SI -> "හඬ ඇඟවීම"
        AppLanguage.TA -> "குரல் எச்சரிக்கை"
        AppLanguage.MR -> "व्हॉइस अलर्ट"
        AppLanguage.TE -> "వాయిస్ అలర్ట్"
        AppLanguage.GU -> "વોઇસ એલર્ટ"
        AppLanguage.KN -> "ಧ್ವನಿ ಎಚ್ಚರಿಕೆ"
        AppLanguage.ML -> "വോയ്‌സ് അലേർട്ട്"
        AppLanguage.PA -> "ਵੌਇਸ ਅਲਰਟ"
        AppLanguage.OR -> "ଭଏସ୍ ଆଲର୍ଟ"
        AppLanguage.AS -> "ভইচ এলাৰ্ট"
        AppLanguage.MY -> "အသံသတိပေးချက်"
        AppLanguage.DV -> "ވޮއިސް އެލާޓް"
        AppLanguage.EL -> "Φωνητική ειδοποίηση"
        AppLanguage.FA -> "هشدار صوتی"
        AppLanguage.NL -> "Spraakmelding"
        AppLanguage.PL -> "Alert głosowy"
        AppLanguage.TH -> "การแจ้งเตือนด้วยเสียง"
        AppLanguage.VI -> "Cảnh báo giọng nói"
        AppLanguage.SW -> "Tahadhari ya Sauti"
        AppLanguage.SV -> "Röstavisering"
        AppLanguage.UK -> "Голосове сповіщення"
        AppLanguage.EN -> "Voice Alert"
    }

    fun honorificLabel(honorific: VoiceAlertHonorific, language: AppLanguage): String = when (language) {
        AppLanguage.BN -> if (honorific == VoiceAlertHonorific.SIR) "স্যার" else "ম্যাডাম"
        AppLanguage.EN -> if (honorific == VoiceAlertHonorific.SIR) "Sir" else "Madam"
        AppLanguage.AR -> if (honorific == VoiceAlertHonorific.SIR) "سيدي" else "سيدتي"
        AppLanguage.HI -> if (honorific == VoiceAlertHonorific.SIR) "सर" else "मैडम"
        AppLanguage.UR -> if (honorific == VoiceAlertHonorific.SIR) "سر" else "میڈم"
        AppLanguage.MS -> if (honorific == VoiceAlertHonorific.SIR) "Tuan" else "Puan"
        AppLanguage.IT -> if (honorific == VoiceAlertHonorific.SIR) "Signore" else "Signora"
        AppLanguage.ES -> if (honorific == VoiceAlertHonorific.SIR) "Señor" else "Señora"
        AppLanguage.FR -> if (honorific == VoiceAlertHonorific.SIR) "Monsieur" else "Madame"
        AppLanguage.DE -> if (honorific == VoiceAlertHonorific.SIR) "Herr" else "Dame"
        AppLanguage.PT -> if (honorific == VoiceAlertHonorific.SIR) "Senhor" else "Senhora"
        AppLanguage.JA -> if (honorific == VoiceAlertHonorific.SIR) "ご主人様" else "奥様"
        AppLanguage.KO -> if (honorific == VoiceAlertHonorific.SIR) "선생님" else "사모님"
        AppLanguage.TR -> if (honorific == VoiceAlertHonorific.SIR) "Beyefendi" else "Hanımefendi"
        AppLanguage.ID -> if (honorific == VoiceAlertHonorific.SIR) "Bapak" else "Ibu"
        AppLanguage.FIL -> if (honorific == VoiceAlertHonorific.SIR) "Sir" else "Ma'am"
        AppLanguage.ZH -> if (honorific == VoiceAlertHonorific.SIR) "先生" else "女士"
        AppLanguage.RU -> if (honorific == VoiceAlertHonorific.SIR) "Сэр" else "Мадам"
        AppLanguage.NE -> if (honorific == VoiceAlertHonorific.SIR) "सर" else "म्याडम"
        AppLanguage.SI -> if (honorific == VoiceAlertHonorific.SIR) "සර්" else "මැඩම්"
        AppLanguage.TA -> if (honorific == VoiceAlertHonorific.SIR) "சார்" else "மேடம்"
        AppLanguage.MR -> if (honorific == VoiceAlertHonorific.SIR) "सर" else "मॅडम"
        AppLanguage.TE -> if (honorific == VoiceAlertHonorific.SIR) "సార్" else "మేడం"
        AppLanguage.GU -> if (honorific == VoiceAlertHonorific.SIR) "સર" else "મેડમ"
        AppLanguage.KN -> if (honorific == VoiceAlertHonorific.SIR) "ಸರ್" else "ಮೇಡಮ್"
        AppLanguage.ML -> if (honorific == VoiceAlertHonorific.SIR) "സാർ" else "മാഡം"
        AppLanguage.PA -> if (honorific == VoiceAlertHonorific.SIR) "ਸਰ" else "ਮੈਡਮ"
        AppLanguage.OR -> if (honorific == VoiceAlertHonorific.SIR) "ସାର୍" else "ମ୍ୟାଡାମ୍"
        AppLanguage.AS -> if (honorific == VoiceAlertHonorific.SIR) "চাৰ" else "মেডাম"
        AppLanguage.MY -> if (honorific == VoiceAlertHonorific.SIR) "ဆရာ" else "မဒမ်"
        AppLanguage.DV -> if (honorific == VoiceAlertHonorific.SIR) "ސަރ" else "މެޑަމް"
        AppLanguage.EL -> if (honorific == VoiceAlertHonorific.SIR) "Κύριε" else "Κυρία"
        AppLanguage.FA -> if (honorific == VoiceAlertHonorific.SIR) "آقا" else "خانم"
        AppLanguage.NL -> if (honorific == VoiceAlertHonorific.SIR) "Meneer" else "Mevrouw"
        AppLanguage.PL -> if (honorific == VoiceAlertHonorific.SIR) "Panie" else "Pani"
        AppLanguage.TH -> if (honorific == VoiceAlertHonorific.SIR) "คุณผู้ชาย" else "คุณผู้หญิง"
        AppLanguage.VI -> if (honorific == VoiceAlertHonorific.SIR) "Thưa ông" else "Thưa bà"
        AppLanguage.SW -> if (honorific == VoiceAlertHonorific.SIR) "Bwana" else "Bibi"
        AppLanguage.SV -> if (honorific == VoiceAlertHonorific.SIR) "Herr" else "Fru"
        AppLanguage.UK -> if (honorific == VoiceAlertHonorific.SIR) "Пане" else "Пані"
    }

    fun buildReminder(
        language: AppLanguage,
        honorific: VoiceAlertHonorific,
        hourOfDay: Int
    ): VoiceAlertMessage {
        val dayPart = resolveDayPart(hourOfDay)
        val address = honorificLabel(honorific, language)

        val (greeting, reminder) = when (language) {
            AppLanguage.BN -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "শুভ সকাল, $address।"
                    VoiceAlertDayPart.AFTERNOON -> "শুভ দুপুর, $address।"
                    VoiceAlertDayPart.EVENING -> "শুভ সন্ধ্যা, $address।"
                    VoiceAlertDayPart.NIGHT -> "শুভ রাত্রি, $address।"
                }
                g to "অনুগ্রহ করে আজকের আয়-ব্যয় ও হিসাব যোগ করতে ভুলবেন না।"
            }
            AppLanguage.EN -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Good morning, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Good afternoon, $address."
                    VoiceAlertDayPart.EVENING -> "Good evening, $address."
                    VoiceAlertDayPart.NIGHT -> "Good night, $address."
                }
                g to "Please remember to add today's entries and expenses."
            }
            AppLanguage.AR -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "صباح الخير يا $address."
                    VoiceAlertDayPart.AFTERNOON -> "طاب يومك يا $address."
                    VoiceAlertDayPart.EVENING -> "مساء الخير يا $address."
                    VoiceAlertDayPart.NIGHT -> "طابت ليلتك يا $address."
                }
                g to "يرجى تذكر إضافة مصاريف ومعاملات اليوم."
            }
            AppLanguage.HI -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "सुप्रभात, $address।"
                    VoiceAlertDayPart.AFTERNOON -> "शुभ दोपहर, $address।"
                    VoiceAlertDayPart.EVENING -> "शुभ संध्या, $address।"
                    VoiceAlertDayPart.NIGHT -> "शुभ रात्रि, $address।"
                }
                g to "कृपया आज के खर्च और लेनदेन जोड़ना न भूलें।"
            }
            AppLanguage.UR -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "صبح بخیر، $address۔"
                    VoiceAlertDayPart.AFTERNOON -> "سہ پہر بخیر، $address۔"
                    VoiceAlertDayPart.EVENING -> "شام بخیر، $address۔"
                    VoiceAlertDayPart.NIGHT -> "شب بخیر، $address۔"
                }
                g to "براہ کرم آج کے اخراجات اور اندراجات شامل کرنا یاد رکھیں۔"
            }
            AppLanguage.MS -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Selamat pagi, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Selamat tengah hari, $address."
                    VoiceAlertDayPart.EVENING -> "Selamat petang, $address."
                    VoiceAlertDayPart.NIGHT -> "Selamat malam, $address."
                }
                g to "Sila ingat untuk menambah perbelanjaan dan rekod hari ini."
            }
            AppLanguage.IT -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Buongiorno, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Buon pomeriggio, $address."
                    VoiceAlertDayPart.EVENING -> "Buonasera, $address."
                    VoiceAlertDayPart.NIGHT -> "Buonanotte, $address."
                }
                g to "Ricordi di aggiungere le spese e le voci di oggi."
            }
            AppLanguage.ES -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Buenos días, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Buenas tardes, $address."
                    VoiceAlertDayPart.EVENING -> "Buenas tardes, $address."
                    VoiceAlertDayPart.NIGHT -> "Buenas noches, $address."
                }
                g to "Por favor recuerde agregar los gastos y registros de hoy."
            }
            AppLanguage.FR -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Bonjour, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Bon après-midi, $address."
                    VoiceAlertDayPart.EVENING -> "Bonsoir, $address."
                    VoiceAlertDayPart.NIGHT -> "Bonne nuit, $address."
                }
                g to "N'oubliez pas d'ajouter vos dépenses et entrées d'aujourd'hui."
            }
            AppLanguage.DE -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Guten Morgen, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Guten Tag, $address."
                    VoiceAlertDayPart.EVENING -> "Guten Abend, $address."
                    VoiceAlertDayPart.NIGHT -> "Gute Nacht, $address."
                }
                g to "Bitte denken Sie daran, die heutigen Ausgaben und Einträge hinzuzufügen."
            }
            AppLanguage.PT -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Bom dia, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Boa tarde, $address."
                    VoiceAlertDayPart.EVENING -> "Boa noite, $address."
                    VoiceAlertDayPart.NIGHT -> "Boa noite, $address."
                }
                g to "Por favor, lembre-se de adicionar os gastos e registros de hoje."
            }
            AppLanguage.JA -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "おはようございます、$address。"
                    VoiceAlertDayPart.AFTERNOON -> "こんにちは、$address。"
                    VoiceAlertDayPart.EVENING -> "こんばんは、$address。"
                    VoiceAlertDayPart.NIGHT -> "おやすみなさい、$address。"
                }
                g to "本日の支出や記録を追加することをお忘れなく。"
            }
            AppLanguage.KO -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "좋은 아침입니다, $address."
                    VoiceAlertDayPart.AFTERNOON -> "좋은 오후입니다, $address."
                    VoiceAlertDayPart.EVENING -> "좋은 저녁입니다, $address."
                    VoiceAlertDayPart.NIGHT -> "안녕히 주무세요, $address."
                }
                g to "오늘의 지출과 내역을 기록하는 것을 잊지 마세요."
            }
            AppLanguage.TR -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Günaydın, $address."
                    VoiceAlertDayPart.AFTERNOON -> "İyi günler, $address."
                    VoiceAlertDayPart.EVENING -> "İyi akşamlar, $address."
                    VoiceAlertDayPart.NIGHT -> "İyi geceler, $address."
                }
                g to "Lütfen bugünün harcamalarını ve kayıtlarını eklemeyi unutmayın."
            }
            AppLanguage.ID -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Selamat pagi, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Selamat siang, $address."
                    VoiceAlertDayPart.EVENING -> "Selamat sore, $address."
                    VoiceAlertDayPart.NIGHT -> "Selamat malam, $address."
                }
                g to "Mohon ingat untuk mencatat pengeluaran dan transaksi hari ini."
            }
            AppLanguage.FIL -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Magandang umaga, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Magandang hapon, $address."
                    VoiceAlertDayPart.EVENING -> "Magandang gabi, $address."
                    VoiceAlertDayPart.NIGHT -> "Magandang gabi, $address."
                }
                g to "Huwag pong kalimutang idagdag ang mga gastusin at tala ngayong araw."
            }
            AppLanguage.ZH -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "早上好，$address。"
                    VoiceAlertDayPart.AFTERNOON -> "下午好，$address。"
                    VoiceAlertDayPart.EVENING -> "晚上好，$address。"
                    VoiceAlertDayPart.NIGHT -> "晚安，$address。"
                }
                g to "请记得添加今天的收支记录。"
            }
            AppLanguage.RU -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Доброе утро, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Добрый день, $address."
                    VoiceAlertDayPart.EVENING -> "Добрый вечер, $address."
                    VoiceAlertDayPart.NIGHT -> "Спокойной ночи, $address."
                }
                g to "Пожалуйста, не забудьте добавить сегодняшние расходы и записи."
            }
            AppLanguage.NE -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "शुभ प्रभात, $address।"
                    VoiceAlertDayPart.AFTERNOON -> "शुभ दिउँसो, $address।"
                    VoiceAlertDayPart.EVENING -> "शुभ सन्ध्या, $address।"
                    VoiceAlertDayPart.NIGHT -> "शुभ रात्रि, $address।"
                }
                g to "कृपया आजको खर्च र हिसाब थप्न नबिर्सनुहोला।"
            }
            AppLanguage.SI -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "සුභ උදෑසනක්, $address."
                    VoiceAlertDayPart.AFTERNOON -> "සුභ දහවලක්, $address."
                    VoiceAlertDayPart.EVENING -> "සුභ සැන්දෑවක්, $address."
                    VoiceAlertDayPart.NIGHT -> "සුභ රාත්‍රියක්, $address."
                }
                g to "කරුණාකර අද වියදම් සහ සටහන් එකතු කිරීමට මතක තබා ගන්න."
            }
            AppLanguage.TA -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "காலை வணக்கம், $address."
                    VoiceAlertDayPart.AFTERNOON -> "மதிய வணக்கம், $address."
                    VoiceAlertDayPart.EVENING -> "மாலை வணக்கம், $address."
                    VoiceAlertDayPart.NIGHT -> "இரவு வணக்கம், $address."
                }
                g to "இன்றைய செலவுகள் மற்றும் பதிவுகளைச் சேர்க்க மறக்காதீர்கள்."
            }
            AppLanguage.MR -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "शुभ सकाळ, $address."
                    VoiceAlertDayPart.AFTERNOON -> "शुभ दुपार, $address."
                    VoiceAlertDayPart.EVENING -> "शुभ संध्याकाळ, $address."
                    VoiceAlertDayPart.NIGHT -> "शुभ रात्री, $address."
                }
                g to "कृपया आजचे खर्च आणि नोंदी जोडायला विसरू नका."
            }
            AppLanguage.TE -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "శుభోదయం, $address."
                    VoiceAlertDayPart.AFTERNOON -> "శుభ మధ్యాహ్నం, $address."
                    VoiceAlertDayPart.EVENING -> "శుభ సాయంత్రం, $address."
                    VoiceAlertDayPart.NIGHT -> "శుభ రాత్రి, $address."
                }
                g to "దయచేసి ఈరోజు ఖర్చులు మరియు నమోదులను చేర్చడం మర్చిపోకండి."
            }
            AppLanguage.GU -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "શુભ સવાર, $address."
                    VoiceAlertDayPart.AFTERNOON -> "શુભ બપોર, $address."
                    VoiceAlertDayPart.EVENING -> "શુભ સાંજ, $address."
                    VoiceAlertDayPart.NIGHT -> "શુભ રાત્રિ, $address."
                }
                g to "કૃપા કરીને આજના ખર્ચ અને નોંધો ઉમેરવાનું ભૂલશો નહીં."
            }
            AppLanguage.KN -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "ಶುಭೋದಯ, $address."
                    VoiceAlertDayPart.AFTERNOON -> "ಶುಭ ಮಧ್ಯಾಹ್ನ, $address."
                    VoiceAlertDayPart.EVENING -> "ಶುಭ ಸಂಜೆ, $address."
                    VoiceAlertDayPart.NIGHT -> "ಶುಭ ರಾತ್ರಿ, $address."
                }
                g to "ದಯವಿಟ್ಟು ಇಂದಿನ ವೆಚ್ಚಗಳು ಮತ್ತು ದಾಖಲೆಗಳನ್ನು ಸೇರಿಸಲು ಮರೆಯಬೇಡಿ."
            }
            AppLanguage.ML -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "സുപ്രഭാതം, $address."
                    VoiceAlertDayPart.AFTERNOON -> "ശുഭ ഉച്ചയ്ക്ക്, $address."
                    VoiceAlertDayPart.EVENING -> "ശുഭ സായാഹ്നം, $address."
                    VoiceAlertDayPart.NIGHT -> "ശുഭ രാത്രി, $address."
                }
                g to "ദയവായി ഇന്നത്തെ ചെലവുകളും കണക്കുകളും ചേർക്കാൻ ഓർക്കുക."
            }
            AppLanguage.PA -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "ਸ਼ੁਭ ਸਵੇਰ, $address।"
                    VoiceAlertDayPart.AFTERNOON -> "ਸ਼ੁਭ ਦੁਪਹਿਰ, $address।"
                    VoiceAlertDayPart.EVENING -> "ਸ਼ੁਭ ਸ਼ਾਮ, $address।"
                    VoiceAlertDayPart.NIGHT -> "ਸ਼ੁਭ ਰਾਤ, $address।"
                }
                g to "ਕਿਰਪਾ ਕਰਕੇ ਅੱਜ ਦੇ ਖਰਚੇ ਅਤੇ ਐਂਟਰੀਆਂ ਸ਼ਾਮਲ ਕਰਨਾ ਯਾਦ ਰੱਖੋ।"
            }
            AppLanguage.OR -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "ଶୁଭ ସକାଳ, $address।"
                    VoiceAlertDayPart.AFTERNOON -> "ଶୁଭ ଅପରାହ୍ନ, $address।"
                    VoiceAlertDayPart.EVENING -> "ଶୁଭ ସନ୍ଧ୍ୟା, $address।"
                    VoiceAlertDayPart.NIGHT -> "ଶୁଭ ରାତ୍ରି, $address।"
                }
                g to "ଦୟାକରି ଆଜିର ଖର୍ଚ୍ଚ ଓ ହିସାବ ଯୋଗ କରିବାକୁ ଭୁଲନ୍ତୁ ନାହିଁ।"
            }
            AppLanguage.AS -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "শুভ প্ৰভাত, $address।"
                    VoiceAlertDayPart.AFTERNOON -> "শুভ দুপৰীয়া, $address।"
                    VoiceAlertDayPart.EVENING -> "শুভ সন্ধিয়া, $address।"
                    VoiceAlertDayPart.NIGHT -> "শুভ ৰাত্ৰি, $address।"
                }
                g to "অনুগ্ৰহ কৰি আজিৰ খৰচ আৰু হিচাপ যোগ কৰিবলৈ নাপাহৰিব।"
            }
            AppLanguage.MY -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "မင်္ဂလာနံနက်ခင်းပါ $address။"
                    VoiceAlertDayPart.AFTERNOON -> "မင်္ဂလာနေ့လယ်ခင်းပါ $address။"
                    VoiceAlertDayPart.EVENING -> "မင်္ဂလာညနေခင်းပါ $address။"
                    VoiceAlertDayPart.NIGHT -> "မင်္ဂလာညခင်းပါ $address။"
                }
                g to "ယနေ့အသုံးစရိတ်နှင့် စာရင်းများကို ထည့်သွင်းရန် မမေ့ပါနှင့်။"
            }
            AppLanguage.DV -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "ބާއްޖަވެރި ހެނދުނެއް، $address."
                    VoiceAlertDayPart.AFTERNOON -> "ބާއްޖަވެރި މެންދުރެއް، $address."
                    VoiceAlertDayPart.EVENING -> "ބާއްޖަވެރި ހަވީރެއް، $address."
                    VoiceAlertDayPart.NIGHT -> "ބާއްޖަވެރި ރޭގަނޑެއް، $address."
                }
                g to "މިއަދުގެ ޚަރަދުތަކާއި ހިސާބުތައް ލިޔެލައްވަން ހަނދުމަފުޅު ބަހައްޓަވާށެވެ."
            }
            AppLanguage.EL -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Καλημέρα, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Καλό απόγευμα, $address."
                    VoiceAlertDayPart.EVENING -> "Καλησπέρα, $address."
                    VoiceAlertDayPart.NIGHT -> "Καληνύχτα, $address."
                }
                g to "Παρακαλούμε θυμηθείτε να προσθέσετε τα σημερινά έξοδα και τις καταχωρήσεις."
            }
            AppLanguage.FA -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "صبح بخیر، $address."
                    VoiceAlertDayPart.AFTERNOON -> "ظهر بخیر، $address."
                    VoiceAlertDayPart.EVENING -> "عصر بخیر، $address."
                    VoiceAlertDayPart.NIGHT -> "شب بخیر، $address."
                }
                g to "لطفاً فراموش نکنید هزینه‌ها و ثبت‌های امروز را اضافه کنید."
            }
            AppLanguage.NL -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Goedemorgen, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Goedemiddag, $address."
                    VoiceAlertDayPart.EVENING -> "Goedenavond, $address."
                    VoiceAlertDayPart.NIGHT -> "Goedenacht, $address."
                }
                g to "Vergeet alstublieft niet de uitgaven en boekingen van vandaag toe te voegen."
            }
            AppLanguage.PL -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Dzień dobry, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Dzień dobry, $address."
                    VoiceAlertDayPart.EVENING -> "Dobry wieczór, $address."
                    VoiceAlertDayPart.NIGHT -> "Dobranoc, $address."
                }
                g to "Proszę pamiętać o dodaniu dzisiejszych wydatków i wpisów."
            }
            AppLanguage.TH -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "สวัสดีตอนเช้าครับ $address"
                    VoiceAlertDayPart.AFTERNOON -> "สวัสดีตอนบ่ายครับ $address"
                    VoiceAlertDayPart.EVENING -> "สวัสดีตอนเย็นครับ $address"
                    VoiceAlertDayPart.NIGHT -> "ราตรีสวัสดิ์ครับ $address"
                }
                g to "อย่าลืมบันทึกรายจ่ายและรายการของวันนี้นะครับ"
            }
            AppLanguage.VI -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Chào buổi sáng, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Chào buổi chiều, $address."
                    VoiceAlertDayPart.EVENING -> "Chào buổi tối, $address."
                    VoiceAlertDayPart.NIGHT -> "Chúc ngủ ngon, $address."
                }
                g to "Xin vui lòng nhớ thêm các khoản chi tiêu và ghi chép hôm nay."
            }
            AppLanguage.SW -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Habari za asubuhi, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Habari za mchana, $address."
                    VoiceAlertDayPart.EVENING -> "Habari za jioni, $address."
                    VoiceAlertDayPart.NIGHT -> "Usiku mwema, $address."
                }
                g to "Tafadhali kumbuka kuongeza matumizi na kumbukumbu za leo."
            }
            AppLanguage.SV -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "God morgon, $address."
                    VoiceAlertDayPart.AFTERNOON -> "God eftermiddag, $address."
                    VoiceAlertDayPart.EVENING -> "God kväll, $address."
                    VoiceAlertDayPart.NIGHT -> "God natt, $address."
                }
                g to "Kom ihåg att lägga till dagens utgifter och poster."
            }
            AppLanguage.UK -> {
                val g = when (dayPart) {
                    VoiceAlertDayPart.MORNING -> "Доброго ранку, $address."
                    VoiceAlertDayPart.AFTERNOON -> "Доброго дня, $address."
                    VoiceAlertDayPart.EVENING -> "Доброго вечора, $address."
                    VoiceAlertDayPart.NIGHT -> "На добраніч, $address."
                }
                g to "Будь ласка, не забудьте додати сьогоднішні витрати та записи."
            }
        }

        val fullSpoken = "$greeting $reminder"
        return VoiceAlertMessage(
            title = greeting,
            body = reminder,
            spokenText = fullSpoken,
            dayPart = dayPart,
            language = language,
            honorific = honorific
        )
    }
}
