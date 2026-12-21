package com.example.localization

import androidx.compose.runtime.mutableIntStateOf
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Locale-aware display resolver and built-in bilingual/multi-language finance dictionary for
 * manually added categories, sub-categories, and custom entries.
 *
 * Design guarantees:
 * 1. Offline-first instant switching for common finance, accounting, payroll, allowance,
 *    deduction, tax, utility, remittance, loan, and everyday terms (e.g. "সরকারি কর্তন" <->
 *    "Government deductions", "১০% সরকারি কর্তন" <-> "10% Government deductions").
 * 2. English-pivot architecture: canonical English ("en") acts as the hub for multi-language
 *    resolution when additional translations are supplied locally or via background online sync.
 * 3. Safe non-translation fallback: personal names, custom shop names, or untranslatable text
 *    never get corrupted or replaced with awkward guesses — they fall back cleanly to the saved
 *    user-entered label.
 */
object CustomLabelLocalizationEngine {

    data class DictionaryEntry(
        val en: String,
        val bn: String,
        val hi: String? = null,
        val ar: String? = null,
        val ur: String? = null,
        val enAliases: List<String> = emptyList(),
        val bnAliases: List<String> = emptyList(),
        val otherAliases: List<String> = emptyList()
    ) {
        fun translationMap(): Map<String, String> = buildMap {
            put("en", en)
            put("bn", bn)
            if (!hi.isNullOrBlank()) put("hi", hi)
            if (!ar.isNullOrBlank()) put("ar", ar)
            if (!ur.isNullOrBlank()) put("ur", ur)
        }
    }

    private val entries: List<DictionaryEntry> = listOf(
        // --- Deductions, Taxes & Government / Payroll Charges ---
        DictionaryEntry(
            en = "Government deductions",
            bn = "সরকারি কর্তন",
            hi = "सरकारी कटौती",
            ar = "استقطاعات حكومية",
            ur = "سرکاری کٹوتی",
            enAliases = listOf(
                "government deduction", "govt deduction", "govt deductions",
                "gov deduction", "gov deductions", "government cut", "govt cut"
            ),
            bnAliases = listOf(
                "সরকারী কর্তন", "সরকারি কাটতি", "সরকারী কাটতি",
                "সরকারি কর্তনসমূহ", "সরকারী কর্তনসমূহ", "সরকারি কাটা"
            )
        ),
        DictionaryEntry(
            en = "Deduction",
            bn = "কর্তন",
            hi = "कटौती",
            ar = "استقطاع",
            ur = "کٹوتی",
            enAliases = listOf("deductions", "salary cut"),
            bnAliases = listOf("কর্তনসমূহ", "কাটতি")
        ),
        DictionaryEntry(
            en = "Salary Deduction",
            bn = "বেতন কর্তন",
            hi = "वेतन कटौती",
            ar = "خصم الراتب",
            enAliases = listOf("salary deductions", "pay deduction", "payroll deduction"),
            bnAliases = listOf("বেতন কাটা", "বেতন থেকে কর্তন")
        ),
        DictionaryEntry(
            en = "Income Tax",
            bn = "আয়কর",
            hi = "आयकर",
            ar = "ضريبة الدخل",
            ur = "انکم ٹیکس",
            enAliases = listOf("tax", "taxes", "personal tax"),
            bnAliases = listOf("আয়কর", "ট্যাক্স", "কর")
        ),
        DictionaryEntry(
            en = "Tax Deduction",
            bn = "কর কর্তন",
            hi = "कर कटौती",
            ar = "استقطاع الضريبة",
            enAliases = listOf("tax deductions", "withholding tax", "tds", "ait"),
            bnAliases = listOf("ট্যাক্স কর্তন", "আয়কর কর্তন", "আয়কর কর্তন", "উৎসে কর")
        ),
        DictionaryEntry(
            en = "VAT",
            bn = "ভ্যাট",
            hi = "वैट",
            ar = "ضريبة القيمة المضافة",
            enAliases = listOf("value added tax", "vat & tax", "gst"),
            bnAliases = listOf("ভ্যাট ও ট্যাক্স", "মূল্য সংযোজন কর")
        ),
        DictionaryEntry(
            en = "Customs Duty",
            bn = "কাস্টমস শুল্ক",
            hi = "सीमा शुल्क",
            ar = "رسوم جمركية",
            enAliases = listOf("customs", "duty", "import duty"),
            bnAliases = listOf("শুল্ক", "কাস্টমস", "কাস্টমস ফি")
        ),
        DictionaryEntry(
            en = "Provident Fund",
            bn = "প্রভিডেন্ট ফান্ড",
            hi = "भविष्य निधि",
            ar = "صندوق الادخار",
            enAliases = listOf("pf", "gpf", "cpf", "pf deduction", "provident fund deduction"),
            bnAliases = listOf("ভবিষ্য তহবিল", "জিপিএফ", "পিএফ", "প্রভিডেন্ট ফান্ড কর্তন")
        ),
        DictionaryEntry(
            en = "Pension Fund",
            bn = "পেনশন ফান্ড",
            hi = "पेंशन फंड",
            ar = "صندوق التقاعد",
            enAliases = listOf("pension", "pension deduction", "retirement fund"),
            bnAliases = listOf("পেনশন", "পেনশন কর্তন", "অবসর তহবিল")
        ),
        DictionaryEntry(
            en = "Welfare Fund",
            bn = "কল্যাণ তহবিল",
            hi = "कल्याण कोष",
            ar = "صندوق الرعاية",
            enAliases = listOf("employee welfare", "benevolent fund", "welfare deduction"),
            bnAliases = listOf("কল্যাণ ফান্ড", "কল্যাণ তহবিল কর্তন")
        ),
        DictionaryEntry(
            en = "Social Security",
            bn = "সামাজিক নিরাপত্তা",
            hi = "सामाजिक सुरक्षा",
            ar = "التأمينات الاجتماعية",
            enAliases = listOf("social insurance", "gosi", "pifss"),
            bnAliases = listOf("সামাজিক সুরক্ষা", "সামাজিক বিমা")
        ),
        DictionaryEntry(
            en = "Service Charge",
            bn = "সার্ভিস চার্জ",
            hi = "सेवा शुल्क",
            ar = "رسوم الخدمة",
            enAliases = listOf("service fee", "maintenance charge"),
            bnAliases = listOf("সেবা মাশুল", "সার্ভিস ফি")
        ),
        DictionaryEntry(
            en = "Bank Charge",
            bn = "ব্যাংক চার্জ",
            hi = "बैंक शुल्क",
            ar = "رسوم بنكية",
            enAliases = listOf("bank fee", "bank charges", "banking fee", "sms charge"),
            bnAliases = listOf("ব্যাংক ফি", "ব্যাংকের চার্জ", "ব্যাংকিং চার্জ")
        ),
        DictionaryEntry(
            en = "Transaction Fee",
            bn = "লেনদেন ফি",
            hi = "लेनदेन शुल्क",
            ar = "رسوم المعاملة",
            enAliases = listOf("transaction charge", "tx fee", "processing fee"),
            bnAliases = listOf("লেনদেন চার্জ", "প্রসেসিং ফি")
        ),
        DictionaryEntry(
            en = "Cash Out Charge",
            bn = "ক্যাশ আউট চার্জ",
            hi = "कैश आउट शुल्क",
            ar = "رسوم السحب النقدي",
            enAliases = listOf("cashout charge", "cash out fee", "withdrawal fee", "atm fee"),
            bnAliases = listOf("ক্যাশআউট চার্জ", "ক্যাশ আউট ফি", "উত্তোলন চার্জ")
        ),
        DictionaryEntry(
            en = "Transfer Fee",
            bn = "ট্রান্সফার ফি",
            hi = "ट्रांसफर शुल्क",
            ar = "رسوم التحويل",
            enAliases = listOf("transfer charge", "remittance fee", "wire fee"),
            bnAliases = listOf("ট্রান্সফার চার্জ", "রেমিট্যান্স ফি")
        ),
        DictionaryEntry(
            en = "Late Fee",
            bn = "বিলম্ব ফি",
            hi = "विलंब शुल्क",
            ar = "رسوم التأخير",
            enAliases = listOf("late charge", "overdue fee"),
            bnAliases = listOf("বিলম্ব চার্জ", "লেট ফি")
        ),
        DictionaryEntry(
            en = "Annual Fee",
            bn = "বার্ষিক ফি",
            hi = "वार्षिक शुल्क",
            ar = "الرسوم السنوية",
            enAliases = listOf("yearly fee", "card annual fee"),
            bnAliases = listOf("বার্ষিক চার্জ", "বাৎসরিক ফি")
        ),
        DictionaryEntry(
            en = "Fine / Penalty",
            bn = "জরিমানা",
            hi = "जुर्माना",
            ar = "غرامة",
            enAliases = listOf("fine", "penalty", "traffic fine"),
            bnAliases = listOf("পেনাল্টি", "ট্রাফিক জরিমানা")
        ),
        DictionaryEntry(
            en = "Commission",
            bn = "কমিশন",
            hi = "कमीशन",
            ar = "عمولة",
            enAliases = listOf("agent commission", "sales commission"),
            bnAliases = listOf("দালালি", "এজেন্ট কমিশন")
        ),
        DictionaryEntry(
            en = "Interest",
            bn = "সুদ",
            hi = "ब्याज",
            ar = "فائدة",
            enAliases = listOf("loan interest", "bank interest"),
            bnAliases = listOf("ব্যাংক সুদ", "ঋণের সুদ")
        ),

        // --- Allowances, Payroll & Income ---
        DictionaryEntry(
            en = "Allowance",
            bn = "ভাতা",
            hi = "भत्ता",
            ar = "بدل",
            ur = "الاؤنس",
            enAliases = listOf("allowances"),
            bnAliases = listOf("ভাতাসমূহ", "অ্যালাউন্স")
        ),
        DictionaryEntry(
            en = "House Rent Allowance",
            bn = "বাড়ি ভাড়া ভাতা",
            hi = "मकान किराया भत्ता",
            ar = "بدل سكن",
            enAliases = listOf("hra", "housing allowance", "accommodation allowance"),
            bnAliases = listOf("বাড়ি ভাড়া ভাতা", "বাসা ভাড়া ভাতা", "বাসা ভাড়া ভাতা", "আবাসন ভাতা")
        ),
        DictionaryEntry(
            en = "Medical Allowance",
            bn = "চিকিৎসা ভাতা",
            hi = "चिकित्सा भत्ता",
            ar = "بدل علاج",
            enAliases = listOf("health allowance"),
            bnAliases = listOf("স্বাস্থ্য ভাতা", "মেডিকেল ভাতা")
        ),
        DictionaryEntry(
            en = "Transport Allowance",
            bn = "যাতায়াত ভাতা",
            hi = "परिवहन भत्ता",
            ar = "بدل مواصلات",
            enAliases = listOf("conveyance allowance", "travel allowance", "commute allowance"),
            bnAliases = listOf("যাতায়াত ভাতা", "পরিবহন ভাতা", "কনভেয়েন্স ভাতা")
        ),
        DictionaryEntry(
            en = "Food Allowance",
            bn = "খাবার ভাতা",
            hi = "भोजन भत्ता",
            ar = "بدل طعام",
            enAliases = listOf("meal allowance", "tiffin allowance"),
            bnAliases = listOf("টিফিন ভাতা", "খাদ্য ভাতা")
        ),
        DictionaryEntry(
            en = "Dearness Allowance",
            bn = "মহার্ঘ ভাতা",
            hi = "महंगाई भत्ता",
            ar = "بدل غلاء معيشة",
            enAliases = listOf("da", "cost of living allowance"),
            bnAliases = listOf("মহার্ঘ্য ভাতা")
        ),
        DictionaryEntry(
            en = "Education Allowance",
            bn = "শিক্ষা ভাতা",
            hi = "शिक्षा भत्ता",
            ar = "بدل تعليم",
            bnAliases = listOf("পড়াশোনা ভাতা")
        ),
        DictionaryEntry(
            en = "Festival Allowance",
            bn = "উৎসব ভাতা",
            hi = "त्योहार भत्ता",
            ar = "مكافأة العيد",
            enAliases = listOf("festival bonus", "eid bonus", "eid allowance"),
            bnAliases = listOf("উৎসব বোনাস", "ঈদ বোনাস", "ঈদ ভাতা")
        ),
        DictionaryEntry(
            en = "Mobile Allowance",
            bn = "মোবাইল ভাতা",
            hi = "मोबाइल भत्ता",
            ar = "بدل هاتف",
            enAliases = listOf("phone allowance", "internet allowance"),
            bnAliases = listOf("ফোন ভাতা", "ইন্টারনেট ভাতা")
        ),
        DictionaryEntry(
            en = "Basic Salary",
            bn = "মূল বেতন",
            hi = "मूल वेतन",
            ar = "الراتب الأساسي",
            enAliases = listOf("base salary", "basic pay"),
            bnAliases = listOf("বেসিক বেতন", "বেসিক স্যালারি")
        ),
        DictionaryEntry(
            en = "Monthly Salary",
            bn = "মাসিক বেতন",
            hi = "मासिक वेतन",
            ar = "الراتب الشهري",
            enAliases = listOf("salary", "paycheck", "wages"),
            bnAliases = listOf("বেতন", "স্যালারি", "মজুরি")
        ),
        DictionaryEntry(
            en = "Overtime",
            bn = "ওভারটাইম",
            hi = "ओवरटाइम",
            ar = "عمل إضافي",
            enAliases = listOf("overtime pay", "ot", "extra hours"),
            bnAliases = listOf("অতিরিক্ত সময়", "অতিরিক্ত সময়", "ওভারটাইম আয়")
        ),
        DictionaryEntry(
            en = "Bonus",
            bn = "বোনাস",
            hi = "बोनस",
            ar = "مكافأة",
            enAliases = listOf("annual bonus", "performance bonus"),
            bnAliases = listOf("বার্ষিক বোনাস", "পারফরম্যান্স বোনাস")
        ),
        DictionaryEntry(
            en = "Incentive",
            bn = "ইনসেন্টিভ",
            hi = "प्रोत्साहन",
            ar = "حافز",
            enAliases = listOf("incentives", "target bonus"),
            bnAliases = listOf("প্রণোদনা")
        ),
        DictionaryEntry(
            en = "Remittance",
            bn = "রেমিট্যান্স",
            hi = "विदेशी प्रेषण",
            ar = "تحويلات مالية",
            enAliases = listOf("foreign remittance", "overseas income"),
            bnAliases = listOf("প্রবাসী আয়", "প্রবাসী আয়", "বিদেশ থেকে আয়")
        ),
        DictionaryEntry(
            en = "Dividend",
            bn = "লভ্যাংশ",
            hi = "लाभांश",
            ar = "أرباح الأسهم",
            enAliases = listOf("dividends", "share dividend"),
            bnAliases = listOf("ডিভিডেন্ড", "শেয়ার লভ্যাংশ")
        ),
        DictionaryEntry(
            en = "Profit",
            bn = "মুনাফা",
            hi = "लाभ",
            ar = "ربح",
            enAliases = listOf("net profit", "gain", "return"),
            bnAliases = listOf("লাভ", "আয়-মুনাফা")
        ),
        DictionaryEntry(
            en = "Business Profit",
            bn = "ব্যবসার মুনাফা",
            hi = "व्यापार लाभ",
            ar = "أرباح الأعمال",
            enAliases = listOf("business income", "shop income"),
            bnAliases = listOf("ব্যবসার লাভ", "ব্যবসা আয়", "ব্যবসার আয়")
        ),
        DictionaryEntry(
            en = "Rental Income",
            bn = "ভাড়া আয়",
            hi = "किराया आय",
            ar = "دخل الإيجار",
            enAliases = listOf("rent income", "house rent income"),
            bnAliases = listOf("ভাড়া আয়", "বাড়ি ভাড়া আয়", "বাড়ি ভাড়া আয়", "বাসা ভাড়া আয়")
        ),
        DictionaryEntry(
            en = "Freelance Income",
            bn = "ফ্রিল্যান্সিং আয়",
            hi = "फ्रीलांस आय",
            ar = "دخل العمل الحر",
            enAliases = listOf("freelance", "freelancing", "client payment"),
            bnAliases = listOf("ফ্রিল্যান্সিং আয়", "ফ্রিল্যান্সিং", "ফ্রিল্যান্স আয়")
        ),
        DictionaryEntry(
            en = "Tuition Income",
            bn = "টিউশনি আয়",
            hi = "ट्यूशन आय",
            ar = "دخل الدروس الخصوصية",
            enAliases = listOf("tuition", "tutoring"),
            bnAliases = listOf("টিউশনি", "টিউশনি আয়")
        ),
        DictionaryEntry(
            en = "Cashback",
            bn = "ক্যাশব্যাক",
            hi = "कैशबैक",
            ar = "استرداد نقدي",
            enAliases = listOf("cash back", "reward"),
            bnAliases = listOf("ক্যাশ ব্যাক")
        ),
        DictionaryEntry(
            en = "Refund",
            bn = "রিফান্ড",
            hi = "रिफंड",
            ar = "استرداد",
            enAliases = listOf("reimbursement", "money back"),
            bnAliases = listOf("টাকা ফেরত", "রিফান্ড প্রাপ্তি")
        ),
        DictionaryEntry(
            en = "Scholarship",
            bn = "শিক্ষাবৃত্তি",
            hi = "छात्रवृत्ति",
            ar = "منحة دراسية",
            enAliases = listOf("stipend", "grant"),
            bnAliases = listOf("বৃত্তি", "স্টাইপেন্ড")
        ),

        // --- Household, Rent & Utility Bills ---
        DictionaryEntry(
            en = "House Rent",
            bn = "বাসা ভাড়া",
            hi = "घर का किराया",
            ar = "إيجار المنزل",
            ur = "گھر کا کرایہ",
            enAliases = listOf("home rent", "apartment rent", "flat rent", "room rent", "rent"),
            bnAliases = listOf("বাসা ভাড়া", "বাড়ি ভাড়া", "বাড়ি ভাড়া", "রুম ভাড়া", "রুম ভাড়া", "ভাড়া")
        ),
        DictionaryEntry(
            en = "Office Rent",
            bn = "অফিস ভাড়া",
            hi = "ऑफिस किराया",
            ar = "إيجار المكتب",
            bnAliases = listOf("অফিস ভাড়া")
        ),
        DictionaryEntry(
            en = "Shop Rent",
            bn = "দোকান ভাড়া",
            hi = "दुकान का किराया",
            ar = "إيجار المحل",
            bnAliases = listOf("দোকান ভাড়া")
        ),
        DictionaryEntry(
            en = "Electricity Bill",
            bn = "বিদ্যুৎ বিল",
            hi = "बिजली का बिल",
            ar = "فاتورة الكهرباء",
            enAliases = listOf("electric bill", "power bill", "electricity"),
            bnAliases = listOf("কারেন্ট বিল", "বিদ্যুৎ", "ইলেকট্রিক বিল")
        ),
        DictionaryEntry(
            en = "Gas Bill",
            bn = "গ্যাস বিল",
            hi = "गैस बिल",
            ar = "فاتورة الغاز",
            enAliases = listOf("cooking gas", "cylinder gas", "gas"),
            bnAliases = listOf("গ্যাস", "সিলিন্ডার গ্যাস", "গ্যাস সিলিন্ডার")
        ),
        DictionaryEntry(
            en = "Water Bill",
            bn = "পানি বিল",
            hi = "पानी का बिल",
            ar = "فاتورة المياه",
            enAliases = listOf("water", "wasa bill"),
            bnAliases = listOf("পানির বিল", "ওয়াসা বিল", "ওয়াসা বিল")
        ),
        DictionaryEntry(
            en = "Internet Bill",
            bn = "ইন্টারনেট বিল",
            hi = "इंटरनेट बिल",
            ar = "فاتورة الإنترنت",
            enAliases = listOf("wifi bill", "wi-fi bill", "broadband bill", "internet", "wifi"),
            bnAliases = listOf("ওয়াইফাই বিল", "ওয়াইফাই বিল", "ব্রডব্যান্ড বিল", "নেট বিল", "ইন্টারনেট")
        ),
        DictionaryEntry(
            en = "Mobile Recharge",
            bn = "মোবাইল রিচার্জ",
            hi = "मोबाइल रिचार्ज",
            ar = "شحن الجوال",
            enAliases = listOf("phone recharge", "top up", "top-up", "mobile topup", "flexiload", "data pack"),
            bnAliases = listOf("ফোন রিচার্জ", "রিচার্জ", "ফ্লেক্সিলোড", "এমবি কেনা", "ডাটা প্যাক")
        ),
        DictionaryEntry(
            en = "Phone Bill",
            bn = "ফোন বিল",
            hi = "फोन बिल",
            ar = "فاتورة الهاتف",
            enAliases = listOf("mobile bill", "postpaid bill"),
            bnAliases = listOf("মোবাইল বিল")
        ),
        DictionaryEntry(
            en = "Utility Bill",
            bn = "ইউটিলিটি বিল",
            hi = "यूटिलिटी बिल",
            ar = "فواتير الخدمات",
            enAliases = listOf("utilities", "utility bills", "bills"),
            bnAliases = listOf("বিল পরিশোধ", "ইউটিলিটি")
        ),
        DictionaryEntry(
            en = "Groceries",
            bn = "বাজার খরচ",
            hi = "किराना",
            ar = "البقالة",
            enAliases = listOf("grocery", "bazar", "bazaar", "market", "supermarket", "daily market"),
            bnAliases = listOf("বাজার", "কাঁচাবাজার", "গ্রোসারি", "মাসিক বাজার", "দৈনিক বাজার")
        ),
        DictionaryEntry(
            en = "Food & Meals",
            bn = "খাবার খরচ",
            hi = "भोजन खर्च",
            ar = "الطعام والوجبات",
            enAliases = listOf("food", "meals", "dining", "lunch", "dinner", "breakfast"),
            bnAliases = listOf("খাবার", "খাওয়া-দাওয়া", "খাওয়া-দাওয়া", "দুপুরের খাবার", "রাতের খাবার")
        ),
        DictionaryEntry(
            en = "Tea & Snacks",
            bn = "চা ও নাস্তা",
            hi = "चाय और नाश्ता",
            ar = "شاي ووجبات خفيفة",
            enAliases = listOf("snacks", "tea", "coffee", "tea and snacks"),
            bnAliases = listOf("নাস্তা", "চা-নাস্তা", "চা ও কফি", "কফি")
        ),
        DictionaryEntry(
            en = "Drinking Water",
            bn = "খাবার পানি",
            hi = "पीने का पानी",
            ar = "مياه الشرب",
            enAliases = listOf("mineral water", "water jar"),
            bnAliases = listOf("পানির জার", "মিনারেল ওয়াটার")
        ),
        DictionaryEntry(
            en = "Fuel",
            bn = "জ্বালানি",
            hi = "ईंधन",
            ar = "وقود",
            enAliases = listOf("petrol", "diesel", "octane", "gasoline", "cng", "fuel cost"),
            bnAliases = listOf("তেল খরচ", "পেট্রোল", "অকটেন", "ডিজেল", "জ্বালানি খরচ")
        ),
        DictionaryEntry(
            en = "Transport",
            bn = "যাতায়াত",
            hi = "परिवहन",
            ar = "مواصلات",
            enAliases = listOf("transportation", "commute", "bus fare", "rickshaw", "uber", "taxi"),
            bnAliases = listOf("যাতায়াত", "যাতায়াত খরচ", "গাড়ি ভাড়া", "গাড়ি ভাড়া", "রিকশা ভাড়া", "বাস ভাড়া")
        ),
        DictionaryEntry(
            en = "Parking",
            bn = "পার্কিং",
            hi = "पार्किंग",
            ar = "موقف سيارات",
            enAliases = listOf("parking fee"),
            bnAliases = listOf("পার্কিং ফি", "পার্কিং খরচ")
        ),
        DictionaryEntry(
            en = "Toll",
            bn = "টোল",
            hi = "टोल",
            ar = "رسوم الطريق",
            enAliases = listOf("toll fee", "bridge toll"),
            bnAliases = listOf("টোল ফি", "ব্রিজ টোল")
        ),
        DictionaryEntry(
            en = "Vehicle Maintenance",
            bn = "গাড়ি মেরামত",
            hi = "वाहन रखरखाव",
            ar = "صيانة المركبة",
            enAliases = listOf("car maintenance", "bike maintenance", "car repair", "servicing"),
            bnAliases = listOf("গাড়ি মেরামত", "বাইক মেরামত", "সার্ভিসিং")
        ),
        DictionaryEntry(
            en = "Home Maintenance",
            bn = "বাসা মেরামত",
            hi = "घर की मरम्मत",
            ar = "صيانة المنزل",
            enAliases = listOf("house repair", "home repair"),
            bnAliases = listOf("বাড়ি মেরামত", "বাড়ি মেরামত")
        ),
        DictionaryEntry(
            en = "Maid / Helper",
            bn = "গৃহকর্মী",
            hi = "घरेलू सहायक",
            ar = "عاملة منزلية",
            enAliases = listOf("maid", "domestic helper", "housekeeper"),
            bnAliases = listOf("বুয়া বিল", "বুয়া বিল", "কাজের বুয়া")
        ),
        DictionaryEntry(
            en = "Garbage Bill",
            bn = "ময়লার বিল",
            hi = "कचरा बिल",
            ar = "رسوم النفايات",
            enAliases = listOf("waste bill", "trash fee"),
            bnAliases = listOf("ময়লার বিল")
        ),

        // --- Family, Education, Health, Charity, Savings, Loans & Travel ---
        DictionaryEntry(
            en = "Family Support",
            bn = "পরিবার খরচ",
            hi = "परिवार सहायता",
            ar = "دعم الأسرة",
            enAliases = listOf("family expense", "family", "home support", "money sent home"),
            bnAliases = listOf("পরিবারের খরচ", "বাড়িতে টাকা পাঠানো", "বাড়িতে টাকা পাঠানো", "সংসার খরচ")
        ),
        DictionaryEntry(
            en = "Parents Support",
            bn = "বাবা-মায়ের খরচ",
            hi = "माता-पिता सहायता",
            ar = "دعم الوالدين",
            enAliases = listOf("parents", "parents expense"),
            bnAliases = listOf("বাবা-মায়ের খরচ", "মা-বাবার খরচ")
        ),
        DictionaryEntry(
            en = "Pocket Money",
            bn = "হাতখরচ",
            hi = "जेब खर्च",
            ar = "مصروف الجيب",
            enAliases = listOf("spending money"),
            bnAliases = listOf("হাত খরচ", "পকেট মানি")
        ),
        DictionaryEntry(
            en = "School Fee",
            bn = "স্কুল ফি",
            hi = "स्कूल फीस",
            ar = "رسوم المدرسة",
            enAliases = listOf("school tuition", "school fees"),
            bnAliases = listOf("স্কুল বেতন", "স্কুলের বেতন")
        ),
        DictionaryEntry(
            en = "College Fee",
            bn = "কলেজ ফি",
            hi = "कॉलेज फीस",
            ar = "رسوم الكلية",
            bnAliases = listOf("কলেজ বেতন")
        ),
        DictionaryEntry(
            en = "University Fee",
            bn = "বিশ্ববিদ্যালয় ফি",
            hi = "विश्वविद्यालय शुल्क",
            ar = "رسوم الجامعة",
            enAliases = listOf("semester fee", "varsity fee"),
            bnAliases = listOf("বিশ্ববিদ্যালয় ফি", "সেমিস্টার ফি", "ভার্সিটি ফি")
        ),
        DictionaryEntry(
            en = "Tuition Fee",
            bn = "টিউশন ফি",
            hi = "ट्यूशन फीस",
            ar = "رسوم الدروس",
            enAliases = listOf("coaching fee", "private tutor"),
            bnAliases = listOf("কোচিং ফি", "প্রাইভেট ফি")
        ),
        DictionaryEntry(
            en = "Books & Stationery",
            bn = "বই ও খাতা",
            hi = "किताबें और स्टेशनरी",
            ar = "كتب وقرطاسية",
            enAliases = listOf("books", "stationery"),
            bnAliases = listOf("বই কেনা", "স্টেশনারি")
        ),
        DictionaryEntry(
            en = "Medicine",
            bn = "ঔষধ",
            hi = "दवाई",
            ar = "أدوية",
            enAliases = listOf("pharmacy", "medicines", "meds"),
            bnAliases = listOf("ওষুধ", "মেডিসিন", "ফার্মেসি")
        ),
        DictionaryEntry(
            en = "Doctor Fee",
            bn = "ডাক্তার ফি",
            hi = "डॉक्टर की फीस",
            ar = "رسوم الطبيب",
            enAliases = listOf("doctor visit", "consultation", "doctor"),
            bnAliases = listOf("ডাক্তার দেখানো", "ডাক্তার")
        ),
        DictionaryEntry(
            en = "Hospital Bill",
            bn = "হাসপাতাল বিল",
            hi = "अस्पताल का बिल",
            ar = "فاتورة المستشفى",
            enAliases = listOf("hospital", "clinic bill"),
            bnAliases = listOf("ক্লিনিক বিল", "চিকিৎসা খরচ")
        ),
        DictionaryEntry(
            en = "Medical Test",
            bn = "মেডিকেল টেস্ট",
            hi = "मेडिकल टेस्ट",
            ar = "فحص طبي",
            enAliases = listOf("lab test", "diagnostic", "pathology"),
            bnAliases = listOf("ডায়াগনস্টিক", "ডায়াগনস্টিক", "পরীক্ষা-নিরীক্ষা")
        ),
        DictionaryEntry(
            en = "Insurance",
            bn = "বিমা",
            hi = "बीमा",
            ar = "تأمين",
            enAliases = listOf("insurance premium"),
            bnAliases = listOf("বীমা", "ইন্স্যুরেন্স", "বিমা কিস্তি")
        ),
        DictionaryEntry(
            en = "Health Insurance",
            bn = "স্বাস্থ্য বিমা",
            hi = "स्वास्थ्य बीमा",
            ar = "تأمين صحي",
            enAliases = listOf("medical insurance"),
            bnAliases = listOf("স্বাস্থ্য বীমা", "মেডিকেল ইন্স্যুরেন্স")
        ),
        DictionaryEntry(
            en = "Life Insurance",
            bn = "জীবন বিমা",
            hi = "जीवन बीमा",
            ar = "تأمين على الحياة",
            bnAliases = listOf("জীবন বীমা")
        ),
        DictionaryEntry(
            en = "Zakat",
            bn = "জাকাত",
            hi = "ज़कात",
            ar = "زكاة",
            bnAliases = listOf("যাকাত")
        ),
        DictionaryEntry(
            en = "Sadaqah",
            bn = "সদকা",
            hi = "सदका",
            ar = "صدقة",
            enAliases = listOf("sadaka", "sadaqa"),
            bnAliases = listOf("সাদাকা")
        ),
        DictionaryEntry(
            en = "Charity / Donation",
            bn = "দান ও সদকা",
            hi = "दान",
            ar = "تبرع وصدقة",
            enAliases = listOf("charity", "donation", "donations", "helping poor"),
            bnAliases = listOf("দান", "অনুদান", "সহায়তা", "সহায়তা")
        ),
        DictionaryEntry(
            en = "Mosque Donation",
            bn = "মসজিদে দান",
            hi = "मस्जिद दान",
            ar = "تبرع للمسجد",
            enAliases = listOf("masjid donation", "mosque"),
            bnAliases = listOf("মসজিদ ফান্ড", "মসজিদ")
        ),
        DictionaryEntry(
            en = "Savings",
            bn = "সঞ্চয়",
            hi = "बचत",
            ar = "مدخرات",
            enAliases = listOf("saving", "monthly savings"),
            bnAliases = listOf("সঞ্চয়", "মাসিক সঞ্চয়", "মাসিক সঞ্চয়")
        ),
        DictionaryEntry(
            en = "DPS",
            bn = "ডিপিএস",
            hi = "डीपीएस",
            ar = "ادخار شهري",
            enAliases = listOf("dps installment", "deposit pension scheme"),
            bnAliases = listOf("ডিপিএস কিস্তি")
        ),
        DictionaryEntry(
            en = "Fixed Deposit",
            bn = "স্থায়ী আমানত",
            hi = "सावधि जमा",
            ar = "وديعة ثابتة",
            enAliases = listOf("fdr", "fd", "term deposit"),
            bnAliases = listOf("স্থায়ী আমানত", "এফডিআর")
        ),
        DictionaryEntry(
            en = "Emergency Fund",
            bn = "জরুরি তহবিল",
            hi = "आपातकालीन निधि",
            ar = "صندوق الطوارئ",
            bnAliases = listOf("ইমার্জেন্সি ফান্ড", "জরুরী তহবিল")
        ),
        DictionaryEntry(
            en = "Installment / EMI",
            bn = "কিস্তি",
            hi = "किस्त / ईएमआई",
            ar = "قسط شهري",
            enAliases = listOf("installment", "installments", "emi", "monthly installment"),
            bnAliases = listOf("ইএমআই", "মাসিক কিস্তি", "কিস্তি পরিশোধ")
        ),
        DictionaryEntry(
            en = "Loan Payment",
            bn = "ঋণ পরিশোধ",
            hi = "ऋण भुगतान",
            ar = "سداد القرض",
            enAliases = listOf("loan repayment", "debt payment"),
            bnAliases = listOf("লোন পরিশোধ", "ধার শোধ")
        ),
        DictionaryEntry(
            en = "Credit Card Bill",
            bn = "ক্রেডিট কার্ড বিল",
            hi = "क्रेडिट कार्ड बिल",
            ar = "فاتورة بطاقة الائتمان",
            enAliases = listOf("card bill", "credit bill"),
            bnAliases = listOf("কার্ড বিল")
        ),
        DictionaryEntry(
            en = "Investment",
            bn = "বিনিয়োগ",
            hi = "निवेश",
            ar = "استثمار",
            enAliases = listOf("investments", "invest"),
            bnAliases = listOf("বিনিয়োগ")
        ),
        DictionaryEntry(
            en = "Gold Purchase",
            bn = "সোনা কেনা",
            hi = "सोना खरीद",
            ar = "شراء ذهب",
            enAliases = listOf("gold", "gold investment"),
            bnAliases = listOf("স্বর্ণ ক্রয়", "স্বর্ণ ক্রয়", "সোনা")
        ),
        DictionaryEntry(
            en = "Share / Stock",
            bn = "শেয়ার বাজার",
            hi = "शेयर बाजार",
            ar = "الأسهم",
            enAliases = listOf("stock", "stocks", "shares", "stock market"),
            bnAliases = listOf("শেয়ার বাজার", "শেয়ার", "স্টক")
        ),
        DictionaryEntry(
            en = "Visa & Immigration",
            bn = "ভিসা ও ইমিগ্রেশন",
            hi = "वीज़ा और आव्रजन",
            ar = "التأشيرة والهجرة",
            enAliases = listOf("visa fee", "visa", "passport fee", "passport"),
            bnAliases = listOf("ভিসা ফি", "ভিসা খরচ", "পাসপোর্ট ফি", "ভিসা")
        ),
        DictionaryEntry(
            en = "Residency / Iqama Fee",
            bn = "আকামা ফি",
            hi = "इकामा शुल्क",
            ar = "رسوم الإقامة",
            enAliases = listOf("iqama", "iqama fee", "residency fee", "civil id fee", "work permit"),
            bnAliases = listOf("ইকামা ফি", "আকামা নবায়ন", "রেসিডেন্সি ফি", "সিভিল আইডি ফি")
        ),
        DictionaryEntry(
            en = "Air Ticket",
            bn = "বিমান টিকিট",
            hi = "हवाई टिकट",
            ar = "تذكرة طيران",
            enAliases = listOf("flight ticket", "flight", "airfare"),
            bnAliases = listOf("ফ্লাইট টিকিট", "প্লেন টিকিট")
        ),
        DictionaryEntry(
            en = "Laundry",
            bn = "লন্ড্রি",
            hi = "लॉन्ड्री",
            ar = "غسيل ملابس",
            enAliases = listOf("dry cleaning"),
            bnAliases = listOf("কাপড় ধোয়া", "কাপড় ধোয়া", "ইস্ত্রি")
        ),
        DictionaryEntry(
            en = "Salon & Grooming",
            bn = "সেলুন",
            hi = "सैलून",
            ar = "صالون حلاقة",
            enAliases = listOf("salon", "haircut", "barber", "grooming"),
            bnAliases = listOf("চুল কাটা", "পার্লার", "সেলুন খরচ")
        ),
        DictionaryEntry(
            en = "Gym & Fitness",
            bn = "জিম ও ফিটনেস",
            hi = "जिम और फिटनेस",
            ar = "نادي رياضي",
            enAliases = listOf("gym", "fitness"),
            bnAliases = listOf("জিম", "ব্যায়ামাগার")
        ),
        DictionaryEntry(
            en = "Subscription",
            bn = "সাবস্ক্রিপশন",
            hi = "सदस्यता",
            ar = "اشتراك",
            enAliases = listOf("subscriptions", "membership"),
            bnAliases = listOf("মেম্বারশিপ")
        ),
        DictionaryEntry(
            en = "Gift",
            bn = "উপহার",
            hi = "उपहार",
            ar = "هدية",
            enAliases = listOf("gifts", "present"),
            bnAliases = listOf("গিফট", "উপহার কেনা")
        ),
        DictionaryEntry(
            en = "Personal Expense",
            bn = "ব্যক্তিগত খরচ",
            hi = "व्यक्तिगत खर्च",
            ar = "مصاريف شخصية",
            enAliases = listOf("personal"),
            bnAliases = listOf("নিজস্ব খরচ", "ব্যক্তিগত")
        ),
        DictionaryEntry(
            en = "Office Expense",
            bn = "অফিস খরচ",
            hi = "ऑफिस खर्च",
            ar = "مصاريف المكتب",
            enAliases = listOf("office"),
            bnAliases = listOf("অফিসের খরচ")
        ),
        DictionaryEntry(
            en = "Business Expense",
            bn = "ব্যবসা খরচ",
            hi = "व्यापार खर्च",
            ar = "مصاريف العمل",
            enAliases = listOf("business cost", "business"),
            bnAliases = listOf("ব্যবসার খরচ", "ব্যবসায়িক খরচ")
        ),
        DictionaryEntry(
            en = "Miscellaneous",
            bn = "বিবিধ",
            hi = "विविध",
            ar = "متنوع",
            enAliases = listOf("misc", "other expense", "others"),
            bnAliases = listOf("অন্যান্য খরচ", "বিবিধ খরচ")
        ),

        // --- Investment & Business Sectors ---
        DictionaryEntry(
            en = "E-Commerce / Online Shop",
            bn = "ই-কমার্স / অনলাইন শপ",
            hi = "ई-कॉमर्स / ऑनलाइन शॉप",
            ar = "التجارة الإلكترونية / متجر إلكتروني",
            ur = "ای کامرس / آن لائن شاپ",
            enAliases = listOf("e-commerce", "ecommerce", "online shop", "online store", "online business", "f-commerce"),
            bnAliases = listOf("ই-কমার্স", "ইকমার্স", "অনলাইন শপ", "অনলাইন ব্যবসা", "অনলাইন স্টোর", "এফ-কমার্স")
        ),
        DictionaryEntry(
            en = "Retail Shop / Showroom",
            bn = "খুচরা দোকান / শোরুম",
            hi = "रिटेल शॉप / शोरूम",
            ar = "متجر تجزئة / معرض",
            ur = "ریٹیل شاپ / شوروم",
            enAliases = listOf("retail shop", "retail store", "showroom", "retail business", "retail"),
            bnAliases = listOf("খুচরা দোকান", "শোরুম", "খুচরা ব্যবসা", "দোকান")
        ),
        DictionaryEntry(
            en = "Wholesale / Trading",
            bn = "পাইকারি / ট্রেডিং",
            hi = "थोक / ट्रेडिंग",
            ar = "الجملة / التجارة",
            ur = "تھوک / ٹریڈنگ",
            enAliases = listOf("wholesale", "trading", "wholesale business", "trading business", "supply business"),
            bnAliases = listOf("পাইকারি", "পাইকারি ব্যবসা", "ট্রেডিং", "ট্রেডিং ব্যবসা", "সাপ্লাই ব্যবসা")
        ),
        DictionaryEntry(
            en = "Agriculture / Farm",
            bn = "কৃষি / খামার",
            hi = "कृषि / फार्म",
            ar = "الزراعة / مزرعة",
            ur = "زراعت / فارم",
            enAliases = listOf("agriculture", "farm", "farming", "agro farm", "agro business"),
            bnAliases = listOf("কৃষি", "কৃষি খামার", "খামার", "এগ্রো ফার্ম", "কৃষি ব্যবসা")
        ),
        DictionaryEntry(
            en = "Poultry Farm",
            bn = "পোল্ট্রি খামার",
            hi = "पोल्ट्री फार्म",
            ar = "مزرعة دواجن",
            ur = "پولٹری فارم",
            enAliases = listOf("poultry", "poultry business", "chicken farm"),
            bnAliases = listOf("পোল্ট্রি", "পোল্ট্রি ফার্ম", "মুরগির খামার")
        ),
        DictionaryEntry(
            en = "Dairy Farm",
            bn = "ডেইরি খামার",
            hi = "डेयरी फार्म",
            ar = "مزرعة ألبان",
            ur = "ڈیری فارم",
            enAliases = listOf("dairy", "cattle farm", "cow farm"),
            bnAliases = listOf("ডেইরি", "ডেইরি ফার্ম", "গরুর খামার", "দুগ্ধ খামার")
        ),
        DictionaryEntry(
            en = "Fish Farm",
            bn = "মৎস্য খামার",
            hi = "मत्स्य पालन",
            ar = "مزرعة أسماك",
            ur = "مچھلی فارم",
            enAliases = listOf("fisheries", "fishery", "fish farming", "aquaculture"),
            bnAliases = listOf("মৎস্য চাষ", "মাছের খামার", "মাছের ঘের", "ফিশারিজ")
        ),
        DictionaryEntry(
            en = "Real Estate / Property",
            bn = "রিয়েল এস্টেট / প্রপার্টি",
            hi = "रियल एस्टेट / प्रॉपर्टी",
            ar = "العقارات / الممتلكات",
            ur = "رئیل اسٹیٹ / پراپرٹی",
            enAliases = listOf("real estate", "property", "property investment", "land business", "housing"),
            bnAliases = listOf("রিয়েল এস্টেট", "রিয়েল এস্টেট", "প্রপার্টি", "জমি ব্যবসা", "আবাসন ব্যবসা")
        ),
        DictionaryEntry(
            en = "Restaurant / Cafe",
            bn = "রেস্টুরেন্ট / ক্যাফে",
            hi = "रेस्तरां / कैफे",
            ar = "مطعم / مقهى",
            ur = "ریستوراں / کیفے",
            enAliases = listOf("restaurant", "cafe", "coffee shop", "food business", "catering", "fast food"),
            bnAliases = listOf("রেস্টুরেন্ট", "ক্যাফে", "হোটেল ব্যবসা", "খাবারের ব্যবসা", "ক্যাটারিং")
        ),
        DictionaryEntry(
            en = "Bakery",
            bn = "বেকারি",
            hi = "बेकरी",
            ar = "مخبز",
            enAliases = listOf("bakery shop", "cake business"),
            bnAliases = listOf("বেকারি ব্যবসা", "কেক ব্যবসা")
        ),
        DictionaryEntry(
            en = "Garments / Clothing",
            bn = "গার্মেন্টস / পোশাক ব্যবসা",
            hi = "गारमेंट्स / कपड़े का व्यापार",
            ar = "الملابس / مصنع ملابس",
            ur = "گارمنٹس / کپڑے کا کاروبار",
            enAliases = listOf("garments", "garment", "clothing business", "clothing store", "fashion house", "boutique", "textile"),
            bnAliases = listOf("গার্মেন্টস", "গার্মেন্টস ব্যবসা", "পোশাক ব্যবসা", "কাপড়ের দোকান", "বুটিক", "ফ্যাশন হাউস")
        ),
        DictionaryEntry(
            en = "Pharmacy",
            bn = "ফার্মেসি",
            hi = "फार्मेसी",
            ar = "صيدلية",
            ur = "فارمیسی",
            enAliases = listOf("medicine shop", "medical store", "pharmacy business"),
            bnAliases = listOf("ওষুধের দোকান", "ফার্মেসি ব্যবসা", "মেডিকেল স্টোর")
        ),
        DictionaryEntry(
            en = "Grocery Store",
            bn = "মুদি দোকান",
            hi = "किराना दुकान",
            ar = "بقالة",
            ur = "کریانہ اسٹور",
            enAliases = listOf("grocery shop", "super shop", "mini mart", "departmental store"),
            bnAliases = listOf("মুদি ব্যবসা", "সুপার শপ", "মিনি মার্ট")
        ),
        DictionaryEntry(
            en = "Software / IT Agency",
            bn = "সফটওয়্যার / আইটি এজেন্সি",
            hi = "सॉफ्टवेयर / आईटी एजेंसी",
            ar = "شركة برمجيات وتقنية",
            ur = "سافٹ ویئر / آئی ٹی ایجنسی",
            enAliases = listOf("software agency", "it agency", "it business", "software company", "tech startup", "digital agency", "web agency"),
            bnAliases = listOf("সফটওয়্যার এজেন্সি", "সফটওয়্যার এজেন্সি", "আইটি এজেন্সি", "আইটি ব্যবসা", "সফটওয়্যার কোম্পানি")
        ),
        DictionaryEntry(
            en = "Import / Export",
            bn = "আমদানি / রপ্তানি",
            hi = "आयात / निर्यात",
            ar = "الاستيراد والتصدير",
            enAliases = listOf("import export", "export import", "import business", "export business"),
            bnAliases = listOf("আমদানি রপ্তানি", "আমদানি ব্যবসা", "রপ্তানি ব্যবসা")
        ),
        DictionaryEntry(
            en = "Construction Business",
            bn = "নির্মাণ ব্যবসা",
            hi = "निर्माण व्यवसाय",
            ar = "المقاولات والبناء",
            enAliases = listOf("construction", "contracting", "contractor"),
            bnAliases = listOf("কনস্ট্রাকশন", "ঠিকাদারি", "ঠিকাদারি ব্যবসা")
        ),
        DictionaryEntry(
            en = "Transport Business",
            bn = "পরিবহন ব্যবসা",
            hi = "परिवहन व्यवसाय",
            ar = "أعمال النقل",
            enAliases = listOf("transport", "logistics", "delivery business", "rent a car"),
            bnAliases = listOf("ট্রান্সপোর্ট ব্যবসা", "লজিস্টিকস", "রেন্ট এ কার")
        ),
        DictionaryEntry(
            en = "Electronics Shop",
            bn = "ইলেকট্রনিক্স দোকান",
            hi = "इलेक्ट्रॉनिक्स दुकान",
            ar = "متجر إلكترونيات",
            enAliases = listOf("electronics business", "mobile shop", "computer shop"),
            bnAliases = listOf("ইলেকট্রনিক্স ব্যবসা", "মোবাইলের দোকান", "কম্পিউটার দোকান")
        ),
        DictionaryEntry(
            en = "Hardware Store",
            bn = "হার্ডওয়্যার দোকান",
            hi = "हार्डवेयर दुकान",
            ar = "متجر أدوات",
            enAliases = listOf("hardware shop", "hardware business"),
            bnAliases = listOf("হার্ডওয়্যার দোকান", "হার্ডওয়্যার ব্যবসা")
        ),
        DictionaryEntry(
            en = "Gold / Jewelry Business",
            bn = "স্বর্ণ / জুয়েলারি ব্যবসা",
            hi = "सोना / आभूषण व्यापार",
            ar = "تجارة الذهب والمجوهرات",
            enAliases = listOf("jewelry business", "gold business", "jewellery"),
            bnAliases = listOf("জুয়েলারি ব্যবসা", "স্বর্ণের ব্যবসা")
        ),
        DictionaryEntry(
            en = "Share Market / Stocks",
            bn = "শেয়ার বাজার",
            hi = "शेयर बाजार",
            ar = "سوق الأسهم",
            enAliases = listOf("share market", "stock market", "stocks", "shares", "equity"),
            bnAliases = listOf("শেয়ার বাজার", "স্টক মার্কেট", "শেয়ার ব্যবসা")
        ),
        DictionaryEntry(
            en = "Partnership",
            bn = "পার্টনারশিপ",
            hi = "साझेदारी",
            ar = "شراكة",
            ur = "شراکت داری",
            enAliases = listOf("partnership business", "joint venture", "partner"),
            bnAliases = listOf("অংশীদারিত্ব", "পার্টনারশিপ ব্যবসা", "যৌথ ব্যবসা")
        ),
        DictionaryEntry(
            en = "Business Investment",
            bn = "বিনিয়োগ / ব্যবসা",
            hi = "व्यापार निवेश",
            ar = "استثمار تجاري",
            ur = "کاروباری سرمایہ کاری",
            enAliases = listOf("investment", "business", "venture", "custom business", "my business"),
            bnAliases = listOf("বিনিয়োগ / ব্যবসা", "বিনিয়োগ", "বিনিয়োগ", "ব্যবসা", "কাস্টম ব্যবসা")
        ),
        DictionaryEntry(
            en = "Monthly Profit",
            bn = "মাসিক মুনাফা",
            hi = "मासिक लाभ",
            ar = "ربح شهري",
            enAliases = listOf("profit share", "monthly return", "dividend", "roi"),
            bnAliases = listOf("মুনাফার অংশ", "মাসিক লাভ", "লভ্যাংশ")
        ),
        DictionaryEntry(
            en = "Business Capital",
            bn = "ব্যবসার মূলধন",
            hi = "व्यापार पूंजी",
            ar = "رأس مال العمل",
            enAliases = listOf("capital", "seed capital", "working capital"),
            bnAliases = listOf("মূলধন", "পুঁজি")
        ),

        // --- Wallets, Accounts, Card Types & Account Subtypes ---
        DictionaryEntry(
            en = "Cash",
            bn = "নগদ টাকা",
            hi = "नकद",
            ar = "نقدي",
            ur = "نقد",
            enAliases = listOf("cash wallet", "cash in hand", "cash money", "hand cash"),
            bnAliases = listOf("নগদ", "নগদ ক্যাশ", "ক্যাশ", "হাতে নগদ", "নগদ ওয়ালেট", "নগদ ওয়ালেট")
        ),
        DictionaryEntry(
            en = "Cash Notes & Coins",
            bn = "নগদ নোট ও কয়েন",
            hi = "नकद नोट और सिक्के",
            ar = "أوراق نقدية وعملات",
            enAliases = listOf("notes and coins", "cash notes"),
            bnAliases = listOf("নগদ নোট ও কয়েন")
        ),
        DictionaryEntry(
            en = "Mobile Wallet",
            bn = "মোবাইল ওয়ালেট",
            hi = "मोबाइल वॉलेट",
            ar = "محفظة إلكترونية",
            ur = "موبائل والیٹ",
            enAliases = listOf("mfs", "mfs wallet", "mobile banking"),
            bnAliases = listOf("মোবাইল ওয়ালেট", "মোবাইল ব্যাংকিং")
        ),
        DictionaryEntry(
            en = "Digital Wallet",
            bn = "ডিজিটাল ওয়ালেট",
            hi = "डिजिटल वॉलेट",
            ar = "محفظة رقمية",
            enAliases = listOf("e-wallet", "ewallet"),
            bnAliases = listOf("ডিজিটাল ওয়ালেট")
        ),
        DictionaryEntry(
            en = "Wallet",
            bn = "ওয়ালেট",
            hi = "वॉलेट",
            ar = "محفظة",
            ur = "والیٹ",
            enAliases = listOf("my wallet", "purse"),
            bnAliases = listOf("ওয়ালেট", "মানিব্যাগ")
        ),
        DictionaryEntry(
            en = "Main Wallet",
            bn = "মূল ওয়ালেট",
            hi = "मुख्य वॉलेट",
            ar = "المحفظة الرئيسية",
            enAliases = listOf("primary wallet", "default wallet"),
            bnAliases = listOf("মূল ওয়ালেট", "প্রধান ওয়ালেট")
        ),
        DictionaryEntry(
            en = "Personal Wallet",
            bn = "পার্সোনাল ওয়ালেট",
            hi = "व्यक्तिगत वॉलेट",
            ar = "محفظة شخصية",
            enAliases = listOf("private wallet"),
            bnAliases = listOf("পার্সোনাল ওয়ালেট", "ব্যক্তিগত ওয়ালেট")
        ),
        DictionaryEntry(
            en = "Family Wallet",
            bn = "ফ্যামিলি ওয়ালেট",
            hi = "पारिवारिक वॉलेट",
            ar = "محفظة العائلة",
            enAliases = listOf("household wallet", "home wallet"),
            bnAliases = listOf("ফ্যামিলি ওয়ালেট", "পারিবারিক ওয়ালেট", "সংসারের ওয়ালেট")
        ),
        DictionaryEntry(
            en = "Bank Account",
            bn = "ব্যাংক অ্যাকাউন্ট",
            hi = "बैंक खाता",
            ar = "حساب بنكي",
            ur = "بینک اکاؤنٹ",
            enAliases = listOf("bank", "checking account", "debit bank"),
            bnAliases = listOf("ব্যাংক", "ব্যাংক হিসাব")
        ),
        DictionaryEntry(
            en = "Salary Account",
            bn = "স্যালারি অ্যাকাউন্ট",
            hi = "सैलरी अकाउंट",
            ar = "حساب الراتب",
            ur = "سیلری اکاؤنٹ",
            enAliases = listOf("payroll account", "salary bank"),
            bnAliases = listOf("বেতন অ্যাকাউন্ট", "স্যালারি একাউন্ট")
        ),
        DictionaryEntry(
            en = "Savings Account",
            bn = "সেভিংস অ্যাকাউন্ট",
            hi = "बचत खाता",
            ar = "حساب التوفير",
            ur = "بچت اکاؤنٹ",
            enAliases = listOf("saving account", "savings bank"),
            bnAliases = listOf("সঞ্চয় অ্যাকাউন্ট", "সঞ্চয় অ্যাকাউন্ট", "সেভিংস একাউন্ট")
        ),
        DictionaryEntry(
            en = "Current Account",
            bn = "কারেন্ট অ্যাকাউন্ট",
            hi = "चालू खाता",
            ar = "حساب جاري",
            enAliases = listOf("checking"),
            bnAliases = listOf("চলতি হিসাব", "কারেন্ট একাউন্ট")
        ),
        DictionaryEntry(
            en = "Personal Account",
            bn = "পার্সোনাল অ্যাকাউন্ট",
            hi = "व्यक्तिगत खाता",
            ar = "حساب شخصي",
            bnAliases = listOf("ব্যক্তিগত অ্যাকাউন্ট", "পার্সোনাল একাউন্ট")
        ),
        DictionaryEntry(
            en = "Business Account",
            bn = "বিজনেস অ্যাকাউন্ট",
            hi = "बिजनेस अकाउंट",
            ar = "حساب تجاري",
            enAliases = listOf("company account"),
            bnAliases = listOf("ব্যবসায়িক অ্যাকাউন্ট", "বিজনেস একাউন্ট")
        ),
        DictionaryEntry(
            en = "Joint Account",
            bn = "জয়েন্ট অ্যাকাউন্ট",
            hi = "संयुक्त खाता",
            ar = "حساب مشترك",
            bnAliases = listOf("যৌথ অ্যাকাউন্ট", "জয়েন্ট অ্যাকাউন্ট")
        ),
        DictionaryEntry(
            en = "Family Account",
            bn = "ফ্যামিলি অ্যাকাউন্ট",
            hi = "पारिवारिक खाता",
            ar = "حساب عائلي",
            bnAliases = listOf("পারিবারিক অ্যাকাউন্ট")
        ),
        DictionaryEntry(
            en = "Credit Card",
            bn = "ক্রেডিট কার্ড",
            hi = "क्रेडिट कार्ड",
            ar = "بطاقة ائتمان",
            ur = "کریڈٹ کارڈ",
            enAliases = listOf("credit"),
            bnAliases = listOf("ক্রেডিট")
        ),
        DictionaryEntry(
            en = "Debit Card",
            bn = "ডেবিট কার্ড",
            hi = "डेबिट कार्ड",
            ar = "بطاقة خصم",
            ur = "ڈیبٹ کارڈ",
            enAliases = listOf("debit"),
            bnAliases = listOf("ডেবিট")
        ),
        DictionaryEntry(
            en = "Prepaid Card",
            bn = "প্রিপেইড কার্ড",
            hi = "प्रीपेड कार्ड",
            ar = "بطاقة مسبقة الدفع",
            enAliases = listOf("prepaid", "virtual card", "dual currency card"),
            bnAliases = listOf("ভার্চুয়াল কার্ড", "ডুয়েল কারেন্সি কার্ড")
        ),
        DictionaryEntry(
            en = "Pocket Money",
            bn = "হাতখরচ",
            hi = "जेब खर्च",
            ar = "مصروف الجيب",
            enAliases = listOf("pocket cash", "daily cash"),
            bnAliases = listOf("হাত খরচ", "পকেট মানি")
        ),
        DictionaryEntry(
            en = "Household Cash",
            bn = "সংসারের ক্যাশ",
            hi = "घरेलू नकद",
            ar = "نقدية المنزل",
            enAliases = listOf("home cash", "family cash"),
            bnAliases = listOf("বাসার ক্যাশ", "বাড়ির ক্যাশ", "সংসারের টাকা")
        ),
        DictionaryEntry(
            en = "Shop Cash",
            bn = "দোকানের ক্যাশ",
            hi = "दुकान का कैश",
            ar = "صندوق المتجر",
            enAliases = listOf("store cash", "cash counter", "cash box"),
            bnAliases = listOf("দোকানের টাকা", "ক্যাশ বক্স")
        ),
        DictionaryEntry(
            en = "Office Cash",
            bn = "অফিস ক্যাশ",
            hi = "ऑफिस कैश",
            ar = "صندوق المكتب",
            enAliases = listOf("petty cash"),
            bnAliases = listOf("অফিসের ক্যাশ", "খুচরা ক্যাশ")
        ),

        // --- Savings Goals & Special Funds ---
        DictionaryEntry(
            en = "Emergency Savings",
            bn = "জরুরি সঞ্চয়",
            hi = "आपातकालीन बचत",
            ar = "مدخرات الطوارئ",
            ur = "ہنگامی بچت",
            enAliases = listOf("emergency reserve", "rainy day fund", "safety fund"),
            bnAliases = listOf("জরুরি সঞ্চয়", "জরুরী সঞ্চয়", "জরুরী সঞ্চয়")
        ),
        DictionaryEntry(
            en = "Hajj & Umrah Fund",
            bn = "হজ ও ওমরাহ ফান্ড",
            hi = "हज और उमराह फंड",
            ar = "صندوق الحج والعمرة",
            ur = "حج اور عمرہ فنڈ",
            enAliases = listOf("hajj fund", "umrah fund", "hajj savings", "umrah savings"),
            bnAliases = listOf("হজ ফান্ড", "ওমরাহ ফান্ড", "হজের সঞ্চয়", "হজ ও ওমরাহ সঞ্চয়")
        ),
        DictionaryEntry(
            en = "Home Fund",
            bn = "বাড়ি কেনার ফান্ড",
            hi = "घर फंड",
            ar = "صندوق المنزل",
            enAliases = listOf("house fund", "home savings", "flat fund", "apartment fund", "dream home"),
            bnAliases = listOf("বাড়ি কেনার ফান্ড", "ফ্ল্যাট কেনার ফান্ড", "বাড়ি নির্মাণ ফান্ড", "স্বপ্নের বাড়ি")
        ),
        DictionaryEntry(
            en = "Car Fund",
            bn = "গাড়ি কেনার ফান্ড",
            hi = "कार फंड",
            ar = "صندوق السيارة",
            enAliases = listOf("car savings", "vehicle fund", "bike fund", "motorcycle fund"),
            bnAliases = listOf("গাড়ি কেনার ফান্ড", "বাইক কেনার ফান্ড", "গাড়ি সঞ্চয়")
        ),
        DictionaryEntry(
            en = "Travel Fund",
            bn = "ভ্রমণ ফান্ড",
            hi = "यात्रा फंड",
            ar = "صندوق السفر",
            enAliases = listOf("vacation fund", "tour fund", "trip fund", "holiday fund"),
            bnAliases = listOf("ভ্রমণ সঞ্চয়", "ট্যুর ফান্ড", "ঘোরাঘুরি ফান্ড")
        ),
        DictionaryEntry(
            en = "Wedding Fund",
            bn = "বিয়ের ফান্ড",
            hi = "शादी फंड",
            ar = "صندوق الزواج",
            enAliases = listOf("marriage fund", "wedding savings"),
            bnAliases = listOf("বিয়ের ফান্ড", "বিবাহ সঞ্চয়", "বিয়ের সঞ্চয়")
        ),
        DictionaryEntry(
            en = "Education Fund",
            bn = "শিক্ষা ফান্ড",
            hi = "शिक्षा फंड",
            ar = "صندوق التعليم",
            enAliases = listOf("study fund", "higher study fund", "college fund", "university fund"),
            bnAliases = listOf("পড়াশোনার ফান্ড", "শিক্ষা সঞ্চয়", "উচ্চশিক্ষা ফান্ড")
        ),
        DictionaryEntry(
            en = "Laptop & Gadget Fund",
            bn = "ল্যাপটপ ও গ্যাজেট ফান্ড",
            hi = "लैपटॉप और गैजेट फंड",
            ar = "صندوق اللابتوب والأجهزة",
            enAliases = listOf("laptop fund", "gadget fund", "phone fund", "iphone fund"),
            bnAliases = listOf("ল্যাপটপ ফান্ড", "মোবাইল কেনার ফান্ড", "ফোন কেনার ফান্ড")
        ),
        DictionaryEntry(
            en = "Land Purchase",
            bn = "জমি কেনা",
            hi = "जमीन खरीद",
            ar = "شراء أرض",
            enAliases = listOf("land fund", "plot fund", "land purchase fund"),
            bnAliases = listOf("জমি কেনার ফান্ড", "প্লট কেনা")
        ),
        DictionaryEntry(
            en = "Child Future Fund",
            bn = "সন্তানের ভবিষ্যৎ ফান্ড",
            hi = "बच्चे का भविष्य फंड",
            ar = "صندوق مستقبل الأطفال",
            enAliases = listOf("kids fund", "baby fund", "children fund", "child education fund"),
            bnAliases = listOf("সন্তানের সঞ্চয়", "বাচ্চার ভবিষ্যৎ ফান্ড")
        ),
        DictionaryEntry(
            en = "Retirement Fund",
            bn = "অবসর ফান্ড",
            hi = "सेवानिवृत्ति फंड",
            ar = "صندوق التقاعد",
            ur = "ریٹائرمنٹ فنڈ",
            enAliases = listOf("retirement savings", "old age fund"),
            bnAliases = listOf("অবসর সঞ্চয়", "ভবিষ্যৎ সঞ্চয়")
        ),

        // --- Built-in Categories & Subcategories (Complete EN / BN / HI / AR / UR coverage) ---
        DictionaryEntry(
            en = "Food & Dining",
            bn = "খাবার ও ডাইনিং",
            hi = "भोजन और डाइनिंग",
            ar = "الطعام والمطاعم",
            ur = "کھانا اور ڈائننگ"
        ),
        DictionaryEntry(
            en = "Restaurant",
            bn = "রেস্টুরেন্ট",
            hi = "रेस्टोरेंट",
            ar = "مطعم",
            ur = "ریستوران",
            enAliases = listOf("restaurants", "dining out", "hotel food"),
            bnAliases = listOf("হোটেল খাবার", "রেস্তোরাঁ")
        ),
        DictionaryEntry(
            en = "Coffee & Tea",
            bn = "চা ও কফি",
            hi = "कॉफ़ी और चाय",
            ar = "القهوة والشاي",
            ur = "کافی اور چائے",
            enAliases = listOf("tea & coffee", "cafe"),
            bnAliases = listOf("কফি ও চা", "ক্যাফে")
        ),
        DictionaryEntry(
            en = "Meals & Snacks",
            bn = "নাস্তা ও খাবার",
            hi = "भोजन और नाश्ता",
            ar = "وجبات وخفائف",
            ur = "کھانا اور ناشتہ",
            enAliases = listOf("snacks & meals", "street snacks"),
            bnAliases = listOf("খাবার ও নাস্তা", "রাস্তার খাবার")
        ),
        DictionaryEntry(
            en = "Super Shop",
            bn = "সুপার শপ",
            hi = "सुपर शॉप",
            ar = "سوبر ماركت",
            ur = "سپر شاپ",
            enAliases = listOf("supershop", "supermarket", "departmental store"),
            bnAliases = listOf("সুপারশপ", "সুপারমার্কেট")
        ),
        DictionaryEntry(
            en = "Kacha Bazar",
            bn = "কাঁচাবাজার",
            hi = "सब्जी बाजार",
            ar = "سوق الخضار",
            ur = "سبزی منڈی",
            enAliases = listOf("fresh market", "vegetable market", "vegetables"),
            bnAliases = listOf("কাঁচা বাজার", "সবজি বাজার", "শাকসবজি")
        ),
        DictionaryEntry(
            en = "Fish & Meat",
            bn = "মাছ ও মাংস",
            hi = "मछली और मांस",
            ar = "السمك واللحم",
            ur = "مچھلی اور گوشت",
            enAliases = listOf("meat & fish", "fish", "meat", "chicken", "beef"),
            bnAliases = listOf("মাছ-মাংস", "মাংস ও মাছ")
        ),
        DictionaryEntry(
            en = "Housing & Rent",
            bn = "বাসা ভাড়া ও আবাসন",
            hi = "आवास और किराया",
            ar = "السكن والإيجار",
            ur = "رہائش اور کرایہ",
            bnAliases = listOf("বাসা ভাড়া ও আবাসন")
        ),
        DictionaryEntry(
            en = "Utilities & Bills",
            bn = "ইউটিলিটি ও বিল",
            hi = "यूटिलिटी और बिल",
            ar = "المرافق والفواتير",
            ur = "یوٹیلیٹی اور بل"
        ),
        DictionaryEntry(
            en = "Gas & Water",
            bn = "গ্যাস ও পানি",
            hi = "गैस और पानी",
            ar = "الغاز والمياه",
            ur = "گیس اور پانی",
            enAliases = listOf("water & gas"),
            bnAliases = listOf("পানি ও গ্যাস")
        ),
        DictionaryEntry(
            en = "Internet & Recharge",
            bn = "ইন্টারনেট ও রিচার্জ",
            hi = "इंटरनेट और रिचार्ज",
            ar = "الإنترنت والشحن",
            ur = "انٹرنیٹ اور ریچارج",
            enAliases = listOf("internet & mobile", "mobile & internet"),
            bnAliases = listOf("ইন্টারনেট ও মোবাইল")
        ),
        DictionaryEntry(
            en = "Transport & Commute",
            bn = "যাতায়াত ও পরিবহন",
            hi = "परिवहन और यात्रा",
            ar = "المواصلات والتنقل",
            ur = "آمدورفت اور ٹرانسپورٹ",
            bnAliases = listOf("যাতায়াত ও পরিবহন")
        ),
        DictionaryEntry(
            en = "Ride Share",
            bn = "রাইড শেয়ার",
            hi = "राइड शेयर",
            ar = "مشاركة الركوب",
            ur = "رائیڈ شیئر",
            enAliases = listOf("rideshare", "cab", "uber / pathao"),
            bnAliases = listOf("রাইড শেয়ার")
        ),
        DictionaryEntry(
            en = "Metro & Bus",
            bn = "মেট্রো ও বাস",
            hi = "मेट्रो और बस",
            ar = "المترو والحافلة",
            ur = "میٹرو اور بس",
            enAliases = listOf("bus & metro", "public transport", "train"),
            bnAliases = listOf("বাস ও মেট্রো")
        ),
        DictionaryEntry(
            en = "Fuel / CNG",
            bn = "জ্বালানি",
            hi = "ईंधन / सीएनजी",
            ar = "الوقود / الغاز",
            ur = "ایندھن / سی این جی",
            enAliases = listOf("fuel & cng", "cng & fuel")
        ),
        DictionaryEntry(
            en = "Family & Remittance",
            bn = "পরিবার ও রেমিট্যান্স",
            hi = "परिवार और प्रेषण",
            ar = "الأسرة والتحويلات",
            ur = "خاندان اور ترسیلات"
        ),
        DictionaryEntry(
            en = "Home Remittance",
            bn = "দেশে টাকা পাঠানো",
            hi = "घर पैसे भेजना",
            ar = "تحويل مالي للأهل",
            ur = "گھر پیسے بھیجنا",
            enAliases = listOf("send money home", "family remittance")
        ),
        DictionaryEntry(
            en = "Parents & Family",
            bn = "পরিবার খরচ",
            hi = "माता-पिता और परिवार",
            ar = "الوالدان والأسرة",
            ur = "والدین اور خاندان"
        ),
        DictionaryEntry(
            en = "Family Education",
            bn = "পড়াশোনা",
            hi = "पारिवारिक शिक्षा",
            ar = "تعليم الأسرة",
            ur = "خاندانی تعلیم",
            enAliases = listOf("education", "study", "schooling"),
            bnAliases = listOf("পড়াশোনা", "শিক্ষা খরচ")
        ),
        DictionaryEntry(
            en = "Health & Medical",
            bn = "স্বাস্থ্য ও চিকিৎসা",
            hi = "स्वास्थ्य और चिकित्सा",
            ar = "الصحة والعلاج",
            ur = "صحت اور علاج",
            enAliases = listOf("health & meds", "medical", "healthcare")
        ),
        DictionaryEntry(
            en = "Hospital & Lab",
            bn = "হাসপাতাল ও টেস্ট",
            hi = "अस्पताल और जांच",
            ar = "المستشفى والمختبر",
            ur = "ہسپتال اور لیب",
            enAliases = listOf("lab & test", "hospital & test")
        ),
        DictionaryEntry(
            en = "Shopping & Apparel",
            bn = "কেনাকাটা ও পোশাক",
            hi = "खरीदारी और कपड़े",
            ar = "التسوق والملابس",
            ur = "خریداری اور ملبوسات",
            enAliases = listOf("shopping"),
            bnAliases = listOf("কেনাকাটা")
        ),
        DictionaryEntry(
            en = "Clothing",
            bn = "পোশাক",
            hi = "कपड़े",
            ar = "ملابس",
            ur = "ملبوسات",
            enAliases = listOf("clothes", "apparel", "fashion", "dress"),
            bnAliases = listOf("কাপড়চোপড়", "জামাকাপড়", "পোশাক কেনা")
        ),
        DictionaryEntry(
            en = "Electronics",
            bn = "ইলেকট্রনিক্স",
            hi = "इलेक्ट्रॉनिक्स",
            ar = "إلكترونيات",
            ur = "الیکٹرانکس",
            enAliases = listOf("gadgets", "devices", "accessories")
        ),
        DictionaryEntry(
            en = "Home Care",
            bn = "ঘরের সামগ্রী",
            hi = "घरेलू सामान",
            ar = "مستلزمات المنزل",
            ur = "گھریلو سامان",
            enAliases = listOf("household items", "home supplies"),
            bnAliases = listOf("বাসার সামগ্রী", "গৃহস্থালি সামগ্রী")
        ),
        DictionaryEntry(
            en = "Subscriptions & Digital",
            bn = "সাবস্ক্রিপশন ও ডিজিটাল সেবা",
            hi = "सदस्यता और डिजिटल",
            ar = "الاشتراكات والخدمات الرقمية",
            ur = "سبسکرپشن اور ڈیجیٹل"
        ),
        DictionaryEntry(
            en = "Streaming & Apps",
            bn = "স্ট্রিমিং ও অ্যাপ",
            hi = "स्ट्रीमिंग और ऐप्स",
            ar = "البث والتطبيقات",
            ur = "اسٹریمنگ اور ایپس",
            enAliases = listOf("streaming", "apps")
        ),
        DictionaryEntry(
            en = "Cloud & Software",
            bn = "ক্লাউড ও সফটওয়্যার",
            hi = "क्लाउड और सॉफ़्टवेयर",
            ar = "السحابة والبرامج",
            ur = "کلاؤڈ اور سافٹ ویئر",
            bnAliases = listOf("ক্লাউড ও সফটওয়্যার")
        ),
        DictionaryEntry(
            en = "Games & Media",
            bn = "গেমস ও মিডিয়া",
            hi = "गेम्स और मीडिया",
            ar = "الألعاب والوسائط",
            ur = "گیمز اور میڈیا",
            enAliases = listOf("gaming", "entertainment"),
            bnAliases = listOf("গেমস ও মিডিয়া", "বিনোদন")
        ),
        DictionaryEntry(
            en = "Travel & Vacation",
            bn = "ভ্রমণ ও ছুটি",
            hi = "यात्रा और छुट्टी",
            ar = "السفر والإجازة",
            ur = "سفر اور تعطیلات",
            enAliases = listOf("travel", "vacation")
        ),
        DictionaryEntry(
            en = "Flights & Tickets",
            bn = "ফ্লাইট ও টিকেট",
            hi = "उड़ानें और टिकट",
            ar = "الرحلات والتذاكر",
            ur = "پروازیں اور ٹکٹ",
            bnAliases = listOf("ফ্লাইট ও টিকিট")
        ),
        DictionaryEntry(
            en = "Hotel & Resort",
            bn = "হোটেল ও রিসোর্ট",
            hi = "होटल और रिसॉर्ट",
            ar = "الفندق والمنتجع",
            ur = "ہوٹل اور ریزورٹ",
            enAliases = listOf("hotel & stay", "hotel", "resort")
        ),
        DictionaryEntry(
            en = "Tour & Outing",
            bn = "ট্যুর ও ভ্রমণ",
            hi = "टूर और सैर",
            ar = "جولة ونزهة",
            ur = "سیر و تفریح",
            enAliases = listOf("tour", "outing", "outing & cinema")
        ),
        DictionaryEntry(
            en = "Charity & Gifts",
            bn = "দান ও উপহার",
            hi = "दान और उपहार",
            ar = "الصدقة والهدايا",
            ur = "خیرات اور تحائف",
            enAliases = listOf("gifts & charity")
        ),
        DictionaryEntry(
            en = "Charity & Zakat",
            bn = "দান ও যাকাত",
            hi = "दान और ज़कात",
            ar = "الصدقة والزكاة",
            ur = "خیرات اور زکوٰۃ",
            bnAliases = listOf("দান ও জাকাত")
        ),
        DictionaryEntry(
            en = "Gifts & Events",
            bn = "উপহার ও অনুষ্ঠান",
            hi = "उपहार और समारोह",
            ar = "الهدايا والمناسبات",
            ur = "تحائف اور تقریبات"
        ),
        DictionaryEntry(
            en = "Give Loan",
            bn = "ধার প্রদান",
            hi = "ऋण देना",
            ar = "تقديم قرض",
            ur = "قرض دینا",
            enAliases = listOf("lend money", "loan given"),
            bnAliases = listOf("ধার দেওয়া", "ধার দেওয়া")
        ),
        DictionaryEntry(
            en = "Bank / Card",
            bn = "ব্যাংক / কার্ড",
            hi = "बैंक / कार्ड",
            ar = "بنك / بطاقة",
            ur = "بینک / کارڈ"
        ),
        DictionaryEntry(
            en = "Mobile Banking (MFS)",
            bn = "মোবাইল ব্যাংকিং (MFS)",
            hi = "मोबाइल बैंकिंग (MFS)",
            ar = "الخدمات المصرفية عبر الجوال",
            ur = "موبائل بینکنگ (MFS)",
            enAliases = listOf("mobile banking")
        ),
        DictionaryEntry(
            en = "Cash Help",
            bn = "নগদ সহায়তা",
            hi = "नकद सहायता",
            ar = "مساعدة نقدية",
            ur = "نقد مدد",
            bnAliases = listOf("নগদ সহায়তা")
        ),
        DictionaryEntry(
            en = "Urgent Loan",
            bn = "জরুরি ধার",
            hi = "आपातकालीन ऋण",
            ar = "قرض عاجل",
            ur = "ہنگامی قرض",
            bnAliases = listOf("জরুরী ধার")
        ),
        DictionaryEntry(
            en = "Loan Repaid",
            bn = "ধার শোধ",
            hi = "ऋण चुकता",
            ar = "سداد القرض",
            ur = "قرض کی ادائیگی"
        ),
        DictionaryEntry(
            en = "From Bank / Card",
            bn = "ব্যাংক / কার্ড থেকে",
            hi = "बैंक / कार्ड से",
            ar = "من البنك / البطاقة",
            ur = "بینک / کارڈ سے"
        ),
        DictionaryEntry(
            en = "From MFS",
            bn = "MFS থেকে",
            hi = "मोबाइल वॉलेट से",
            ar = "من المحفظة الإلكترونية",
            ur = "موبائل والٹ سے"
        ),
        DictionaryEntry(
            en = "Cash Repaid",
            bn = "নগদ পরিশোধ",
            hi = "नकद भुगतान",
            ar = "سداد نقدي",
            ur = "نقد ادائیگی"
        ),
        DictionaryEntry(
            en = "Partial Repaid",
            bn = "আংশিক পরিশোধ",
            hi = "आंशिक भुगतान",
            ar = "سداد جزئي",
            ur = "جزوی ادائیگی"
        ),
        DictionaryEntry(
            en = "Other Expense",
            bn = "অন্যান্য খরচ",
            hi = "अन्य खर्च",
            ar = "مصاريف أخرى",
            ur = "دیگر اخراجات"
        ),
        DictionaryEntry(
            en = "Debt Repayment",
            bn = "দেনা পরিশোধ",
            hi = "कर्ज चुकाना",
            ar = "تسديد الديون",
            ur = "قرض کی واپسی"
        ),
        DictionaryEntry(
            en = "Salary & Allowance",
            bn = "বেতন ও ভাতা",
            hi = "वेतन और भत्ता",
            ar = "الراتب والبدلات",
            ur = "تنخواہ اور الاؤنس"
        ),
        DictionaryEntry(
            en = "Allowance & Overtime",
            bn = "ভাতা ও ওভারটাইম",
            hi = "भत्ता और ओवरटाइम",
            ar = "البدلات والعمل الإضافي",
            ur = "الاؤنس اور اوور ٹائم"
        ),
        DictionaryEntry(
            en = "Bonus & Incentives",
            bn = "বোনাস ও ইনসেনটিভ",
            hi = "बोनस और प्रोत्साहन",
            ar = "المكافآت والحوافز",
            ur = "بونس اور مراعات"
        ),
        DictionaryEntry(
            en = "Performance Incentive",
            bn = "ইনসেনটিভ ও কমিশন",
            hi = "प्रदर्शन प्रोत्साहन",
            ar = "حافز الأداء",
            ur = "کارکردگی بونس"
        ),
        DictionaryEntry(
            en = "Business Profit / Investment Return",
            bn = "ব্যবসায়িক লাভ / বিনিয়োগ রিটার্ন",
            hi = "व्यापार लाभ / निवेश रिटर्न",
            ar = "أرباح الأعمال / عائد الاستثمار",
            ur = "کاروباری منافع / سرمایہ کاری منافع",
            bnAliases = listOf("ব্যবসায়িক লাভ / বিনিয়োগ রিটার্ন")
        ),
        DictionaryEntry(
            en = "Monthly Profit Payout",
            bn = "মাসিক লভ্যাংশ",
            hi = "मासिक लाभ भुगतान",
            ar = "عائد شهري",
            ur = "ماہانہ منافع"
        ),
        DictionaryEntry(
            en = "Quarterly Dividend",
            bn = "ত্রৈমাসিক রিটার্ন",
            hi = "तिमाही लाभांश",
            ar = "أرباح ربع سنوية",
            ur = "سہ ماہی منافع"
        ),
        DictionaryEntry(
            en = "Business Profit Share",
            bn = "ব্যবসায়িক মুনাফা",
            hi = "व्यापार लाभ हिस्सा",
            ar = "حصة أرباح الأعمال",
            ur = "کاروباری منافع حصہ",
            bnAliases = listOf("ব্যবসায়িক মুনাফা")
        ),
        DictionaryEntry(
            en = "Business & Side Income",
            bn = "ব্যবসা ও সাইড ইনকাম",
            hi = "व्यापार और अतिरिक्त आय",
            ar = "الأعمال والدخل الإضافي",
            ur = "کاروبار اور اضافی آمدنی"
        ),
        DictionaryEntry(
            en = "Freelance & Side Gig",
            bn = "ফ্রিল্যান্সিং ও সাইড ইনকাম",
            hi = "फ्रीलांस और साइड काम",
            ar = "العمل الحر والجانبي",
            ur = "فری لانس اور اضافی کام"
        ),
        DictionaryEntry(
            en = "Refund & Cashback",
            bn = "রিফান্ড ও ক্যাশব্যাক",
            hi = "रिफंड और कैशबैक",
            ar = "الاسترداد والمكافآت",
            ur = "ریفنڈ اور کیش بیک"
        ),
        DictionaryEntry(
            en = "Order Refund",
            bn = "রিফান্ড",
            hi = "ऑर्डर रिफंड",
            ar = "استرداد الطلب",
            ur = "آرڈر ریفنڈ"
        ),
        DictionaryEntry(
            en = "Cashback & Reward",
            bn = "ক্যাশব্যাক ও রিওয়ার্ড",
            hi = "कैशबैक और इनाम",
            ar = "استرداد نقدي ومكافأة",
            ur = "کیش بیک اور انعام",
            bnAliases = listOf("ক্যাশব্যাক ও রিওয়ার্ড")
        ),
        DictionaryEntry(
            en = "Take Loan",
            bn = "ধার গ্রহণ",
            hi = "ऋण लेना",
            ar = "أخذ قرض",
            ur = "قرض لینا",
            enAliases = listOf("receive loan", "borrow money")
        ),
        DictionaryEntry(
            en = "Cash Received",
            bn = "নগদ গ্রহণ",
            hi = "नकद प्राप्ति",
            ar = "استلام نقدي",
            ur = "نقد وصولی"
        ),
        DictionaryEntry(
            en = "Urgent Need",
            bn = "জরুরি প্রয়োজন",
            hi = "आपातकालीन जरूरत",
            ar = "حاجة عاجلة",
            ur = "ہنگامی ضرورت",
            bnAliases = listOf("জরুরি প্রয়োজন", "জরুরী প্রয়োজন")
        ),
        DictionaryEntry(
            en = "Loan Received",
            bn = "পাওনা ফেরত",
            hi = "ऋण वापसी",
            ar = "استرداد القرض",
            ur = "قرض کی واپسی",
            enAliases = listOf("return loan")
        ),
        DictionaryEntry(
            en = "To Bank / Card",
            bn = "ব্যাংক / কার্ডে ফেরত",
            hi = "बैंक / कार्ड में",
            ar = "إلى البنك / البطاقة",
            ur = "بینک / کارڈ میں"
        ),
        DictionaryEntry(
            en = "To MFS",
            bn = "MFS-এ ফেরত",
            hi = "मोबाइल वॉलेट में",
            ar = "إلى المحفظة الإلكترونية",
            ur = "موبائل والٹ میں"
        ),
        DictionaryEntry(
            en = "Cash Return",
            bn = "নগদ ফেরত",
            hi = "नकद वापसी",
            ar = "استرجاع نقدي",
            ur = "نقد واپسی"
        ),
        DictionaryEntry(
            en = "Partial Return",
            bn = "আংশিক ফেরত",
            hi = "आंशिक वापसी",
            ar = "استرجاع جزئي",
            ur = "جزوی واپسی"
        ),
        DictionaryEntry(
            en = "Other Income",
            bn = "অন্যান্য আয়",
            hi = "अन्य आय",
            ar = "دخل آخر",
            ur = "دیگر آمدنی",
            bnAliases = listOf("অন্যান্য আয়", "বিবিধ আয়", "বিবিধ আয়")
        ),
        DictionaryEntry(
            en = "Cash Gift",
            bn = "নগদ উপহার",
            hi = "नकद उपहार",
            ar = "هدية نقدية",
            ur = "نقد تحفہ"
        ),
        DictionaryEntry(
            en = "Wallet Transfer",
            bn = "ওয়ালেট ট্রান্সফার",
            hi = "वॉलेट ट्रांसफर",
            ar = "تحويل المحفظة",
            ur = "والٹ ٹرانسفر",
            bnAliases = listOf("ওয়ালেট ট্রান্সফার")
        ),
        DictionaryEntry(
            en = "Own Account",
            bn = "নিজের অ্যাকাউন্ট",
            hi = "स्वयं का खाता",
            ar = "حسابي الخاص",
            ur = "اپنا اکاؤنٹ"
        ),
        DictionaryEntry(
            en = "Bank Transfer",
            bn = "ব্যাংক ট্রান্সফার",
            hi = "बैंक ट्रांसफर",
            ar = "تحويل بنكي",
            ur = "بینک ٹرانسفر"
        ),
        DictionaryEntry(
            en = "MFS Cash In / Out",
            bn = "এমএফএস ক্যাশ ইন/আউট",
            hi = "एमएफएस कैश इन / आउट",
            ar = "إيداع وسحب إلكتروني",
            ur = "ایم ایف ایس کیش ان/آؤٹ"
        ),
        DictionaryEntry(
            en = "Agent Cash Out",
            bn = "এজেন্ট ক্যাশ আউট",
            hi = "एजेंट कैश आउट",
            ar = "سحب عبر الوكيل",
            ur = "ایجنٹ کیش آؤٹ"
        )
    )

    private val lookupIndex: Map<String, DictionaryEntry> by lazy {
        val map = LinkedHashMap<String, DictionaryEntry>(entries.size * 4)
        for (entry in entries) {
            fun register(raw: String?) {
                if (raw.isNullOrBlank()) return
                val norm = normalizeKey(raw)
                if (norm.isNotBlank() && !map.containsKey(norm)) {
                    map[norm] = entry
                }
            }
            register(entry.en)
            register(entry.bn)
            register(entry.hi)
            register(entry.ar)
            register(entry.ur)
            entry.enAliases.forEach(::register)
            entry.bnAliases.forEach(::register)
            entry.otherAliases.forEach(::register)
        }
        map
    }

    private val multiSpaceRegex = Regex("""\s+""")
    private val leadingModifierRegex = Regex("""^([0-9০-৯٠-٩०-९]+(?:[.,][0-9০-৯٠-٩०-९]+)?\s*%?[\s\-:]+)(.+)$""")
    private val trailingParenModifierRegex = Regex("""^(.+?)\s*\(([0-9০-৯٠-٩०-९]+(?:[.,][0-9০-৯٠-٩०-९]+)?\s*%?)\)$""")
    private val trailingCurrencyParenRegex = Regex("""^(.+?)\s*\(([A-Z]{3})\)$""")
    private val compoundSeparatorRegex = Regex("""\s+(?:&|/|ও|এবং)\s+""")
    private val pureCodeOrNumberRegex = Regex("""^[0-9০-৯٠-٩०-९.,%+\-/:()\s#*]+$|^[A-Z]{2,5}$""")

    // Protected branded wallet labels that must never be auto-translated or mutated.
    private val protectedBrandPrefixes = listOf("money bag")

    // Unified in-memory registry of online-resolved translations across all manual entity types
    // (categories, sub-categories, investment/custom business sectors, wallets/accounts, goals, entries).
    // Backed by UserPreferencesRepository.Keys.CUSTOM_LABEL_TRANSLATIONS_JSON for zero-migration durability.
    private const val MAX_PERSISTENT_ENTRIES = 400
    private val persistentLock = Any()
    private val persistentCanonicalEntries = LinkedHashMap<String, LinkedHashMap<String, String>>()
    private val persistentLookupIndex = ConcurrentHashMap<String, Map<String, String>>()
    private val persistentNonTranslatable = ConcurrentHashMap.newKeySet<String>()
    private val cacheRevisionState = mutableIntStateOf(0)

    /** Compose-observable revision counter so screens recompose immediately when background translations arrive. */
    val cacheRevision: Int
        get() = cacheRevisionState.intValue

    private fun bumpCacheRevision() {
        runCatching { cacheRevisionState.intValue = cacheRevisionState.intValue + 1 }
    }

    /**
     * Hydrates the unified persistent translation cache from JSON stored in DataStore.
     * Safe to call repeatedly whenever [UserPrefs] emits.
     */
    fun hydratePersistentTranslations(rawJson: String) {
        synchronized(persistentLock) {
            persistentCanonicalEntries.clear()
            persistentLookupIndex.clear()
            persistentNonTranslatable.clear()
            if (rawJson.isNotBlank()) {
                runCatching {
                    val root = JSONObject(rawJson)
                    val transObj = root.optJSONObject("t")
                    if (transObj != null) {
                        val keys = transObj.keys()
                        while (keys.hasNext()) {
                            val seedKey = normalizeKey(keys.next())
                            if (seedKey.isBlank()) continue
                            val langObj = transObj.optJSONObject(seedKey) ?: continue
                            val langMap = LinkedHashMap<String, String>()
                            val langKeys = langObj.keys()
                            while (langKeys.hasNext()) {
                                val lc = langKeys.next().trim().lowercase(Locale.ROOT)
                                val value = sanitizeTranslatedLabel(langObj.optString(lc, ""))
                                if (lc.isNotBlank() && value.isNotBlank()) {
                                    langMap[lc] = value
                                }
                            }
                            if (langMap.isNotEmpty()) {
                                persistentCanonicalEntries[seedKey] = langMap
                                indexPersistentEntryLocked(seedKey, langMap)
                            }
                        }
                    }
                    val ntArr = root.optJSONArray("nt")
                    if (ntArr != null) {
                        for (i in 0 until ntArr.length()) {
                            val key = normalizeKey(ntArr.optString(i, ""))
                            if (key.isNotBlank()) persistentNonTranslatable.add(key)
                        }
                    }
                }
            }
        }
        bumpCacheRevision()
    }

    private fun indexPersistentEntryLocked(seedKey: String, langMap: Map<String, String>) {
        val snapshot = LinkedHashMap(langMap)
        if (seedKey.isNotBlank()) {
            persistentLookupIndex[seedKey] = snapshot
        }
        snapshot.values.forEach { localized ->
            val normVal = normalizeKey(localized)
            if (normVal.isNotBlank()) {
                persistentLookupIndex[normVal] = snapshot
            }
        }
    }

    /** Serializes the unified persistent translation cache to compact JSON for DataStore persistence. */
    fun encodePersistentTranslations(): String {
        synchronized(persistentLock) {
            if (persistentCanonicalEntries.isEmpty() && persistentNonTranslatable.isEmpty()) return ""
            val root = JSONObject()
            val transObj = JSONObject()
            persistentCanonicalEntries.entries.toList().takeLast(MAX_PERSISTENT_ENTRIES).forEach { (seedKey, langMap) ->
                if (seedKey.isNotBlank() && langMap.isNotEmpty()) {
                    val langObj = JSONObject()
                    langMap.forEach { (lc, value) ->
                        if (lc.isNotBlank() && value.isNotBlank()) {
                            langObj.put(lc, value)
                        }
                    }
                    if (langObj.length() > 0) {
                        transObj.put(seedKey, langObj)
                    }
                }
            }
            root.put("t", transObj)
            val ntArr = JSONArray()
            persistentNonTranslatable.take(MAX_PERSISTENT_ENTRIES).forEach { ntArr.put(it) }
            root.put("nt", ntArr)
            return root.toString()
        }
    }

    /**
     * Merges two serialized persistent translation JSON payloads non-destructively.
     * Local translations take precedence on identical `(seed, language)` collisions while
     * cloud-only seeds, languages, and non-translatable markers are preserved.
     */
    fun mergeSerializedTranslations(localJson: String, cloudJson: String): String {
        val cleanLocal = localJson.trim()
        val cleanCloud = cloudJson.trim()
        if (cleanLocal.isBlank()) return boundSerializedTranslations(cleanCloud)
        if (cleanCloud.isBlank()) return boundSerializedTranslations(cleanLocal)
        if (cleanLocal == cleanCloud) return boundSerializedTranslations(cleanLocal)

        return runCatching {
            val mergedEntries = LinkedHashMap<String, LinkedHashMap<String, String>>()
            val mergedNonTranslatable = LinkedHashSet<String>()

            fun ingest(raw: String, overwriteExisting: Boolean) {
                val root = JSONObject(raw)
                val transObj = root.optJSONObject("t")
                if (transObj != null) {
                    val keys = transObj.keys()
                    while (keys.hasNext()) {
                        val rawKey = keys.next()
                        val seedKey = normalizeKey(rawKey)
                        if (seedKey.isBlank()) continue
                        val langObj = transObj.optJSONObject(rawKey) ?: continue
                        val targetMap = mergedEntries.getOrPut(seedKey) { LinkedHashMap() }
                        val langKeys = langObj.keys()
                        while (langKeys.hasNext()) {
                            val rawLc = langKeys.next()
                            val lc = rawLc.trim().lowercase(Locale.ROOT)
                            val value = sanitizeTranslatedLabel(langObj.optString(rawLc, ""))
                            if (lc.isNotBlank() && value.isNotBlank()) {
                                if (overwriteExisting || targetMap[lc].isNullOrBlank()) {
                                    targetMap[lc] = value
                                }
                            }
                        }
                        if (targetMap.isEmpty()) mergedEntries.remove(seedKey)
                    }
                }
                val ntArr = root.optJSONArray("nt")
                if (ntArr != null) {
                    for (i in 0 until ntArr.length()) {
                        val key = normalizeKey(ntArr.optString(i, ""))
                        if (key.isNotBlank() && key !in mergedEntries) {
                            mergedNonTranslatable.add(key)
                        }
                    }
                }
            }

            // Ingest cloud first, then local with overwrite so local edits always win
            ingest(cleanCloud, overwriteExisting = false)
            ingest(cleanLocal, overwriteExisting = true)
            // Any seed that now has translations is no longer non-translatable
            mergedNonTranslatable.removeAll(mergedEntries.keys)

            encodeBoundedMap(mergedEntries, mergedNonTranslatable, maxChars = 100_000)
        }.getOrElse { cleanLocal }
    }

    /**
     * Ensures a serialized custom label translation cache is valid compact JSON within [maxChars]
     * so Firestore profile writes never exceed rule string bounds.
     */
    fun boundSerializedTranslations(rawJson: String, maxChars: Int = 100_000): String {
        val trimmed = rawJson.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.length <= maxChars) return trimmed
        return runCatching {
            val entries = LinkedHashMap<String, LinkedHashMap<String, String>>()
            val nonTranslatable = LinkedHashSet<String>()
            val root = JSONObject(trimmed)
            val transObj = root.optJSONObject("t")
            if (transObj != null) {
                val keys = transObj.keys()
                while (keys.hasNext()) {
                    val rawKey = keys.next()
                    val seedKey = normalizeKey(rawKey)
                    if (seedKey.isBlank()) continue
                    val langObj = transObj.optJSONObject(rawKey) ?: continue
                    val map = LinkedHashMap<String, String>()
                    val langKeys = langObj.keys()
                    while (langKeys.hasNext()) {
                        val rawLc = langKeys.next()
                        val lc = rawLc.trim().lowercase(Locale.ROOT)
                        val value = sanitizeTranslatedLabel(langObj.optString(rawLc, ""))
                        if (lc.isNotBlank() && value.isNotBlank()) map[lc] = value
                    }
                    if (map.isNotEmpty()) entries[seedKey] = map
                }
            }
            val ntArr = root.optJSONArray("nt")
            if (ntArr != null) {
                for (i in 0 until ntArr.length()) {
                    val key = normalizeKey(ntArr.optString(i, ""))
                    if (key.isNotBlank()) nonTranslatable.add(key)
                }
            }
            encodeBoundedMap(entries, nonTranslatable, maxChars)
        }.getOrDefault("")
    }

    private fun encodeBoundedMap(
        entries: LinkedHashMap<String, LinkedHashMap<String, String>>,
        nonTranslatable: LinkedHashSet<String>,
        maxChars: Int
    ): String {
        if (entries.isEmpty() && nonTranslatable.isEmpty()) return ""
        var entryLimit = minOf(entries.size, MAX_PERSISTENT_ENTRIES)
        var ntLimit = minOf(nonTranslatable.size, MAX_PERSISTENT_ENTRIES)
        val entryList = entries.entries.toList()
        val ntList = nonTranslatable.toList()

        while (true) {
            val root = JSONObject()
            val transObj = JSONObject()
            entryList.takeLast(entryLimit).forEach { (seedKey, langMap) ->
                val langObj = JSONObject()
                langMap.forEach { (lc, value) -> langObj.put(lc, value) }
                if (langObj.length() > 0) transObj.put(seedKey, langObj)
            }
            root.put("t", transObj)
            val ntArr = JSONArray()
            ntList.takeLast(ntLimit).forEach { ntArr.put(it) }
            root.put("nt", ntArr)
            val encoded = root.toString()
            if (encoded.length <= maxChars || (entryLimit == 0 && ntLimit == 0)) {
                return if (encoded.length <= maxChars) encoded else ""
            }
            if (entryLimit > 0) {
                entryLimit = (entryLimit * 3) / 4
            } else {
                ntLimit = (ntLimit * 3) / 4
            }
        }
    }

    /**
     * Merges a batch of online English-pivot translation results into the unified persistent cache.
     * - Items with `hasClearMeaning == true` store canonical English + all returned locale strings.
     * - Items with `hasClearMeaning == false` (proper nouns, personal names, shop names) are marked
     *   non-translatable so they always fall back cleanly to the original label and are not re-queried.
     *
     * Returns the updated serialized JSON if any entry changed, or null if nothing changed.
     */
    fun mergePersistentOnlineTranslations(
        results: Map<String, OnlineLabelTranslation>,
        seedById: Map<String, String>
    ): String? {
        if (results.isEmpty()) return null
        var changed = false
        val encoded = synchronized(persistentLock) {
            results.forEach { (id, result) ->
                val rawSeed = seedById[id]?.trim().orEmpty()
                if (rawSeed.isBlank() || isProtectedBrandLabel(rawSeed)) return@forEach
                val normSeed = normalizeKey(rawSeed)
                if (normSeed.isBlank()) return@forEach

                if (!result.hasClearMeaning) {
                    if (persistentNonTranslatable.add(normSeed)) {
                        changed = true
                    }
                    return@forEach
                }

                val existing = persistentCanonicalEntries[normSeed] ?: LinkedHashMap()
                val beforeSize = existing.size
                val beforeSnapshot = LinkedHashMap(existing)
                result.translations.forEach { (k, v) ->
                    val lc = k.trim().lowercase(Locale.ROOT)
                    val clean = sanitizeTranslatedLabel(v)
                    if (lc.isNotBlank() && clean.isNotBlank()) {
                        existing[lc] = clean
                    }
                }
                val canonicalEn = sanitizeTranslatedLabel(result.canonicalEnglish)
                if (canonicalEn.isNotBlank()) {
                    existing["en"] = canonicalEn
                }
                if (existing.isNotEmpty()) {
                    persistentNonTranslatable.remove(normSeed)
                    persistentCanonicalEntries[normSeed] = existing
                    indexPersistentEntryLocked(normSeed, existing)
                    if (existing.size != beforeSize || existing != beforeSnapshot) {
                        changed = true
                    }
                }
            }
            if (changed) encodePersistentTranslations() else null
        }
        if (changed) {
            bumpCacheRevision()
        }
        return encoded
    }

    /** Clears the in-memory persistent translation cache (primarily for isolated unit tests). */
    fun clearPersistentCacheForTest() {
        synchronized(persistentLock) {
            persistentCanonicalEntries.clear()
            persistentLookupIndex.clear()
            persistentNonTranslatable.clear()
        }
        bumpCacheRevision()
    }

    fun isProtectedBrandLabel(raw: String): Boolean {
        val norm = normalizeKey(raw)
        if (norm.isBlank()) return false
        return protectedBrandPrefixes.any { prefix ->
            norm == prefix || norm.startsWith("$prefix ") || norm.startsWith("$prefix(")
        }
    }

    fun isMarkedNonTranslatable(raw: String): Boolean {
        val norm = normalizeKey(raw)
        if (norm.isBlank()) return false
        return norm in persistentNonTranslatable
    }

    fun lookupPersistentTranslations(raw: String): Map<String, String>? {
        // Subscribe Compose readers to cache updates
        val _rev = cacheRevisionState.intValue
        if (_rev < 0) return null
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        persistentLookupIndex[normalizeKey(trimmed)]?.let { return it }

        // Support trailing currency tag like "জরুরি ফান্ড (KWD)" -> lookup "জরুরি ফান্ড"
        trailingCurrencyParenRegex.matchEntire(trimmed)?.let { match ->
            val core = match.groupValues[1].trim()
            val cur = match.groupValues[2].trim()
            val baseMap = persistentLookupIndex[normalizeKey(core)]
            if (baseMap != null) {
                return baseMap.mapValues { (_, v) -> "$v ($cur)" }
            }
        }
        return null
    }

    /**
     * Returns true when a raw user-entered label (wallet/account name, custom business sector,
     * savings goal, subcategory, or manual entry) should be queued for background online
     * meaning detection & English-pivot translation.
     */
    fun textNeedsOnlineTranslation(
        raw: String,
        activeLanguage: AppLanguage
    ): Boolean {
        val trimmed = raw.trim()
        if (trimmed.length < 2 || trimmed.length > 80) return false
        if (pureCodeOrNumberRegex.matches(trimmed)) return false
        if (isProtectedBrandLabel(trimmed)) return false

        // Strip trailing currency tag e.g. "(BDT)" before checking cache/dictionary
        val core = trailingCurrencyParenRegex.matchEntire(trimmed)?.groupValues?.get(1)?.trim()
            ?: trimmed
        if (core.length < 2 || pureCodeOrNumberRegex.matches(core)) return false
        if (isProtectedBrandLabel(core) || isMarkedNonTranslatable(core) || isMarkedNonTranslatable(trimmed)) {
            return false
        }

        val activeCode = activeLanguage.code.lowercase(Locale.ROOT)

        // Built-in dictionary covers EN/BN/HI/AR offline cleanly
        val builtIn = lookupBuiltInTranslations(trimmed) ?: lookupBuiltInTranslations(core)
        if (builtIn != null) {
            if (activeCode == "en" || activeCode == "bn" || !builtIn[activeCode].isNullOrBlank()) {
                return false
            }
        }

        // Persistent online cache already has English pivot + active language
        val cached = lookupPersistentTranslations(trimmed) ?: lookupPersistentTranslations(core)
        if (cached != null) {
            val hasEn = !cached["en"].isNullOrBlank()
            val hasBn = !cached["bn"].isNullOrBlank()
            val hasActive = !cached[activeCode].isNullOrBlank()
            if (hasEn && hasBn && hasActive) return false
        }

        return true
    }

    fun normalizeKey(raw: String): String =
        raw.trim()
            .replace("য়", "য়") // unify composed/decomposed Bengali ya-nukta for reliable matching
            .replace("ড়", "ড়")
            .replace("ঢ়", "ঢ়")
            .replace(multiSpaceRegex, " ")
            .lowercase(Locale.ROOT)

    fun containsBengaliScript(text: String): Boolean =
        text.any { it in '\u0980'..'\u09FF' }

    fun containsDevanagariScript(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }

    fun containsArabicScript(text: String): Boolean =
        text.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }

    fun containsLatinScript(text: String): Boolean =
        text.any { (it in 'A'..'Z') || (it in 'a'..'z') }

    fun containsNonLatinNonBengaliScript(text: String): Boolean =
        text.any { ch ->
            ch.isLetter() &&
                ch !in 'A'..'Z' &&
                ch !in 'a'..'z' &&
                ch !in '\u0980'..'\u09FF'
        }

    /**
     * Normalizes and deduplicates translated labels to eliminate repeated words or redundant
     * consecutive phrases (e.g. "सरकारी कटौती कटौती" -> "सरकारी कटौती",
     * "बचत बचत" -> "बचत", "कटौती (कटौती)" -> "कटौती") while preserving numeric/currency tags.
     */
    fun sanitizeTranslatedLabel(raw: String): String {
        var text = raw.trim().replace(multiSpaceRegex, " ")
        if (text.isBlank()) return ""

        // Strip redundant self-repeating parentheticals e.g. "कटौती (कटौती)" -> "कटौती"
        val parenIdx = text.lastIndexOf('(')
        if (parenIdx > 0 && text.endsWith(")")) {
            val basePart = text.substring(0, parenIdx).trim()
            val innerPart = text.substring(parenIdx + 1, text.length - 1).trim()
            if (basePart.isNotBlank() && normalizeKey(basePart) == normalizeKey(innerPart)) {
                text = basePart
            }
        }

        val rawTokens = text.split(' ').filter { it.isNotBlank() }
        if (rawTokens.size <= 1) return text

        // Pass 1: Remove consecutive duplicate single tokens (Unicode/case-insensitive)
        val dedupSingle = ArrayList<String>(rawTokens.size)
        for (token in rawTokens) {
            val normTok = normalizeKey(token.trim(',', ';', ':', '।', '|'))
            val prevNorm = dedupSingle.lastOrNull()?.let { normalizeKey(it.trim(',', ';', ':', '।', '|')) }
            if (normTok.isNotBlank() && normTok == prevNorm) {
                continue
            }
            dedupSingle.add(token)
        }

        // Pass 2: Remove consecutive repeated 2-word and 3-word phrases (e.g. "A B A B" -> "A B")
        var tokens: List<String> = dedupSingle
        for (span in 3 downTo 2) {
            if (tokens.size < span * 2) continue
            val collapsed = ArrayList<String>(tokens.size)
            var i = 0
            while (i < tokens.size) {
                if (i + span * 2 <= tokens.size) {
                    var match = true
                    for (k in 0 until span) {
                        val a = normalizeKey(tokens[i + k].trim(',', ';', ':', '।', '|'))
                        val b = normalizeKey(tokens[i + span + k].trim(',', ';', ':', '।', '|'))
                        if (a.isBlank() || a != b) {
                            match = false
                            break
                        }
                    }
                    if (match) {
                        for (k in 0 until span) collapsed.add(tokens[i + k])
                        i += span * 2
                        continue
                    }
                }
                collapsed.add(tokens[i])
                i++
            }
            tokens = collapsed
        }

        return tokens.joinToString(" ")
            .trim()
            .trimEnd('-', '/', '|', ',', ';', ':')
            .trim()
    }

    fun toAsciiDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                in '০'..'৯' -> append(('0'.code + (ch.code - '০'.code)).toChar())
                in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '०'..'९' -> append(('0'.code + (ch.code - '०'.code)).toChar())
                else -> append(ch)
            }
        }
    }

    fun toBanglaDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                in '0'..'9' -> append(('০'.code + (ch.code - '0'.code)).toChar())
                in '٠'..'٩' -> append(('০'.code + (ch.code - '٠'.code)).toChar())
                in '०'..'९' -> append(('০'.code + (ch.code - '०'.code)).toChar())
                else -> append(ch)
            }
        }
    }

    private fun localizeDigits(text: String, lang: AppLanguage): String =
        if (lang.isBangla) toBanglaDigits(text) else toAsciiDigits(text)

    /**
     * Looks up a raw custom label against the built-in finance dictionary, supporting:
     * - Direct & alias matches (case/Unicode-normalized)
     * - Leading numeric/percentage modifiers (e.g. "১০% সরকারি কর্তন" <-> "10% Government deductions")
     * - Trailing parenthetical percentage/numeric modifiers (e.g. "সরকারি কর্তন (১০%)" <-> "Government deductions (10%)")
     * - Simple two-part compounds joined by "&", "/", "ও", or "এবং" when BOTH parts match cleanly.
     *
     * Returns null when no reliable built-in meaning exists (guaranteeing safe non-translation fallback).
     */
    fun lookupBuiltInTranslations(raw: String): Map<String, String>? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        // 1. Direct match
        lookupIndex[normalizeKey(trimmed)]?.let { return it.translationMap() }

        // 2. Leading numeric/percentage prefix (e.g. "10% Government deductions" or "১০% সরকারি কর্তন")
        leadingModifierRegex.matchEntire(trimmed)?.let { match ->
            val rawPrefix = match.groupValues[1]
            val core = match.groupValues[2].trim()
            val entry = lookupIndex[normalizeKey(core)]
            if (entry != null) {
                val asciiPrefix = toAsciiDigits(rawPrefix)
                val bnPrefix = toBanglaDigits(rawPrefix)
                return buildMap {
                    put("en", "$asciiPrefix${entry.en}")
                    put("bn", "$bnPrefix${entry.bn}")
                    if (!entry.hi.isNullOrBlank()) put("hi", "$asciiPrefix${entry.hi}")
                    if (!entry.ar.isNullOrBlank()) put("ar", "$asciiPrefix${entry.ar}")
                    if (!entry.ur.isNullOrBlank()) put("ur", "$asciiPrefix${entry.ur}")
                }
            }
        }

        // 3. Trailing parenthetical modifier (e.g. "সরকারি কর্তন (১০%)")
        trailingParenModifierRegex.matchEntire(trimmed)?.let { match ->
            val core = match.groupValues[1].trim()
            val rawNum = match.groupValues[2].trim()
            val entry = lookupIndex[normalizeKey(core)]
            if (entry != null) {
                val asciiNum = toAsciiDigits(rawNum)
                val bnNum = toBanglaDigits(rawNum)
                return buildMap {
                    put("en", "${entry.en} ($asciiNum)")
                    put("bn", "${entry.bn} ($bnNum)")
                    if (!entry.hi.isNullOrBlank()) put("hi", "${entry.hi} ($asciiNum)")
                    if (!entry.ar.isNullOrBlank()) put("ar", "${entry.ar} ($asciiNum)")
                    if (!entry.ur.isNullOrBlank()) put("ur", "${entry.ur} ($asciiNum)")
                }
            }
        }

        // 3b. Trailing currency tag e.g. "নগদ টাকা (BDT)" <-> "Cash (BDT)"
        trailingCurrencyParenRegex.matchEntire(trimmed)?.let { match ->
            val core = match.groupValues[1].trim()
            val cur = match.groupValues[2].trim()
            val coreDict = lookupBuiltInTranslations(core)
            if (coreDict != null) {
                return coreDict.mapValues { (_, v) -> "$v ($cur)" }
            }
        }

        // 4. Two-part compound where both halves are known finance terms
        val compoundMatch = compoundSeparatorRegex.find(trimmed)
        if (compoundMatch != null) {
            val leftRaw = trimmed.substring(0, compoundMatch.range.first).trim()
            val rightRaw = trimmed.substring(compoundMatch.range.last + 1).trim()
            val leftEntry = lookupIndex[normalizeKey(leftRaw)]
            val rightEntry = lookupIndex[normalizeKey(rightRaw)]
            if (leftEntry != null && rightEntry != null) {
                return buildMap {
                    put("en", "${leftEntry.en} & ${rightEntry.en}")
                    put("bn", "${leftEntry.bn} ও ${rightEntry.bn}")
                    if (!leftEntry.hi.isNullOrBlank() && !rightEntry.hi.isNullOrBlank()) {
                        put("hi", "${leftEntry.hi} और ${rightEntry.hi}")
                    }
                    if (!leftEntry.ar.isNullOrBlank() && !rightEntry.ar.isNullOrBlank()) {
                        put("ar", "${leftEntry.ar} و${rightEntry.ar}")
                    }
                }
            }
        }

        return null
    }

    /**
     * Resolves a single raw text string (such as a saved transaction subcategory, custom business
     * sector, wallet/account name, savings goal, or manual label) into [targetLang] using:
     * 1. Protected proper-name guard (e.g. "Money Bag KW" stays untouched).
     * 2. Persisted online English-pivot translation cache.
     * 3. Built-in multilingual finance/business/wallet dictionary.
     * 4. Safe non-translation fallback to [raw] when unknown.
     */
    fun resolveRawText(raw: String, targetLang: AppLanguage): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (isProtectedBrandLabel(trimmed)) return trimmed

        val code = targetLang.code.lowercase(Locale.ROOT)

        // 1. Persisted online translation cache (exact active language first, then English-meaning-first pivot)
        val cached = lookupPersistentTranslations(trimmed)
        if (cached != null) {
            cached[code]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }?.let { return it }
            val cachedEn = cached["en"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }
            if (!cachedEn.isNullOrBlank()) {
                lookupBuiltInTranslations(cachedEn)?.get(code)
                    ?.let(::sanitizeTranslatedLabel)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }
            }
            if (targetLang.isBangla) {
                cached["bn"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }?.let { return it }
            } else {
                cachedEn?.let { return it }
            }
        }

        // 2. Built-in multilingual finance / investment / wallet / goal dictionary
        val dict = lookupBuiltInTranslations(trimmed) ?: return trimmed
        dict[code]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }?.let { return it }
        if (targetLang.isBangla) {
            return dict["bn"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() } ?: trimmed
        }
        // English pivot for EN or other languages without a dedicated local entry
        return dict["en"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() } ?: trimmed
    }

    /**
     * Resolves the best display label for a category or sub-category in [targetLang]:
     * 1. Explicit persisted translation for `targetLang.code` (e.g. from dictionary or background online sync).
     * 2. Direct bilingual match (`bn` for Bangla, `en` for English) when genuine bilingual values exist.
     * 3. Dynamic offline dictionary & persistent cache lookup on canonical English pivot, `en`, `bn`, or `originalLabel`.
     * 4. English-pivot fallback for non-BN/non-EN languages when a distinct English translation exists.
     * 5. Safe non-translation fallback to the user's saved original label (never mangled).
     */
    fun resolveLabel(
        en: String,
        bn: String,
        targetLang: AppLanguage,
        originalLabel: String = "",
        translations: Map<String, String> = emptyMap()
    ): String {
        val code = targetLang.code.lowercase(Locale.ROOT)
        val cleanEn = sanitizeTranslatedLabel(en)
        val cleanBn = sanitizeTranslatedLabel(bn)
        val cleanOrig = originalLabel.trim()
        val hasDistinctEnBn = cleanEn.isNotBlank() &&
            cleanBn.isNotBlank() &&
            !cleanEn.equals(cleanBn, ignoreCase = true)

        // 1. Persisted exact translation for active language
        val persistedForLang = translations[code]?.let(::sanitizeTranslatedLabel).orEmpty()
        if (persistedForLang.isNotBlank()) {
            val looksUntranslated = when (targetLang) {
                AppLanguage.EN -> containsBengaliScript(persistedForLang) ||
                    containsDevanagariScript(persistedForLang) ||
                    containsArabicScript(persistedForLang)
                AppLanguage.BN -> !containsBengaliScript(persistedForLang) &&
                    (containsLatinScript(persistedForLang) || containsDevanagariScript(persistedForLang) || containsArabicScript(persistedForLang))
                AppLanguage.HI -> !containsDevanagariScript(persistedForLang) &&
                    (containsBengaliScript(persistedForLang) || containsLatinScript(persistedForLang) || containsArabicScript(persistedForLang))
                AppLanguage.AR, AppLanguage.UR -> !containsArabicScript(persistedForLang) &&
                    (containsBengaliScript(persistedForLang) || containsLatinScript(persistedForLang) || containsDevanagariScript(persistedForLang))
                else -> containsBengaliScript(persistedForLang)
            }
            if (!looksUntranslated) {
                return persistedForLang
            }
        }

        // 2. Genuine bilingual values already stored on the item
        if (targetLang.isBangla) {
            if (hasDistinctEnBn && containsBengaliScript(cleanBn)) return cleanBn
            if (cleanBn.isNotBlank() && containsBengaliScript(cleanBn)) return cleanBn
        } else if (targetLang == AppLanguage.EN) {
            if (hasDistinctEnBn && containsLatinScript(cleanEn) && !containsBengaliScript(cleanEn)) return cleanEn
            if (cleanEn.isNotBlank() && containsLatinScript(cleanEn) && !containsBengaliScript(cleanEn) &&
                !containsDevanagariScript(cleanEn) && !containsArabicScript(cleanEn)
            ) {
                return cleanEn
            }
        }

        // 3. Persistent online translation cache & built-in multilingual finance dictionary lookup (English pivot first)
        val candidates = listOfNotNull(
            translations["en"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() },
            cleanEn.takeIf { it.isNotBlank() },
            cleanBn.takeIf { it.isNotBlank() },
            cleanOrig.takeIf { it.isNotBlank() }
        ).distinct()

        for (candidate in candidates) {
            val cached = lookupPersistentTranslations(candidate)
            if (cached != null) {
                cached[code]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }?.let { return it }
                val cachedEn = cached["en"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }
                if (!cachedEn.isNullOrBlank()) {
                    lookupBuiltInTranslations(cachedEn)?.get(code)
                        ?.let(::sanitizeTranslatedLabel)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { return it }
                }
                if (targetLang.isBangla) {
                    cached["bn"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }?.let { return it }
                } else if (targetLang == AppLanguage.EN) {
                    cachedEn?.let { return it }
                }
            }
            val dict = lookupBuiltInTranslations(candidate)
            if (dict != null) {
                dict[code]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }?.let { return it }
                if (targetLang.isBangla) {
                    dict["bn"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }?.let { return it }
                } else {
                    dict["en"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
        }

        // 4. For non-BN, non-EN languages (e.g. HI, AR, UR, ES, FR), use canonical English pivot if distinct
        if (!targetLang.isBangla && targetLang != AppLanguage.EN) {
            val englishPivot = translations["en"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }
                ?: candidates.firstNotNullOfOrNull {
                    lookupPersistentTranslations(it)?.get("en")?.let(::sanitizeTranslatedLabel)?.takeIf(String::isNotBlank)
                }
                ?: cleanEn.takeIf { hasDistinctEnBn }
            if (!englishPivot.isNullOrBlank()) {
                return englishPivot
            }
        }

        // 5. Safe non-translation fallback: preserve user's saved label untouched
        return when {
            targetLang.isBangla -> cleanBn.ifBlank { cleanOrig.ifBlank { cleanEn } }
            else -> cleanEn.ifBlank { cleanOrig.ifBlank { cleanBn } }
        }
    }

    /**
     * Immediately enriches a [SubcategoryOption] using the offline built-in finance dictionary
     * while preserving [originalLabel] and any existing valid translations.
     */
    fun enrichSubcategoryLocally(
        option: SubcategoryOption,
        inputLanguage: AppLanguage? = null
    ): SubcategoryOption {
        val rawOrig = option.originalLabel.trim()
            .ifBlank {
                if (inputLanguage?.isBangla == true) option.bn.trim().ifBlank { option.en.trim() }
                else option.en.trim().ifBlank { option.bn.trim() }
            }
        val cleanEn = option.en.trim()
        val cleanBn = option.bn.trim()
        val hasDistinct = cleanEn.isNotBlank() && cleanBn.isNotBlank() && !cleanEn.equals(cleanBn, ignoreCase = true)

        val dict = lookupBuiltInTranslations(rawOrig)
            ?: lookupBuiltInTranslations(cleanEn)
            ?: lookupBuiltInTranslations(cleanBn)

        val mergedTranslations = LinkedHashMap<String, String>(option.translations)
        if (dict != null) {
            dict.forEach { (k, v) ->
                if (mergedTranslations[k].isNullOrBlank()) {
                    mergedTranslations[k] = v
                }
            }
        }
        if (inputLanguage != null && rawOrig.isNotBlank() && mergedTranslations[inputLanguage.code].isNullOrBlank()) {
            mergedTranslations[inputLanguage.code] = rawOrig
        }

        val finalEn = when {
            hasDistinct -> cleanEn
            !mergedTranslations["en"].isNullOrBlank() -> mergedTranslations["en"]!!
            else -> cleanEn.ifBlank { rawOrig }
        }
        val finalBn = when {
            hasDistinct -> cleanBn
            !mergedTranslations["bn"].isNullOrBlank() -> mergedTranslations["bn"]!!
            else -> cleanBn.ifBlank { rawOrig }
        }

        if (finalEn.isNotBlank() && !finalEn.equals(finalBn, ignoreCase = true)) {
            mergedTranslations.putIfAbsent("en", finalEn)
            mergedTranslations.putIfAbsent("bn", finalBn)
        }

        return option.copy(
            en = finalEn,
            bn = finalBn,
            originalLabel = rawOrig,
            translations = mergedTranslations
        )
    }

    /**
     * Immediately enriches a [ManagedCategoryItem] and all of its sub-categories using the
     * offline built-in finance dictionary so common entries switch languages instantaneously.
     */
    fun enrichCategoryLocally(
        item: ManagedCategoryItem,
        inputLanguage: AppLanguage? = null
    ): ManagedCategoryItem {
        val enrichedSubs = item.subcategories.map { enrichSubcategoryLocally(it, inputLanguage) }
        if (item.isBuiltIn && item.en.isNotBlank() && item.bn.isNotBlank() && !item.en.equals(item.bn, ignoreCase = true)) {
            return item.copy(subcategories = enrichedSubs)
        }

        val rawOrig = item.originalLabel.trim()
            .ifBlank {
                if (inputLanguage?.isBangla == true) item.bn.trim().ifBlank { item.en.trim() }
                else item.en.trim().ifBlank { item.bn.trim() }
            }
        val cleanEn = item.en.trim()
        val cleanBn = item.bn.trim()
        val hasDistinct = cleanEn.isNotBlank() && cleanBn.isNotBlank() && !cleanEn.equals(cleanBn, ignoreCase = true)

        val dict = lookupBuiltInTranslations(rawOrig)
            ?: lookupBuiltInTranslations(cleanEn)
            ?: lookupBuiltInTranslations(cleanBn)

        val mergedTranslations = LinkedHashMap<String, String>(item.translations)
        if (dict != null) {
            dict.forEach { (k, v) ->
                if (mergedTranslations[k].isNullOrBlank()) {
                    mergedTranslations[k] = v
                }
            }
        }
        if (inputLanguage != null && rawOrig.isNotBlank() && mergedTranslations[inputLanguage.code].isNullOrBlank()) {
            mergedTranslations[inputLanguage.code] = rawOrig
        }

        val finalEn = when {
            hasDistinct -> cleanEn
            !mergedTranslations["en"].isNullOrBlank() -> mergedTranslations["en"]!!
            else -> cleanEn.ifBlank { rawOrig }
        }
        val finalBn = when {
            hasDistinct -> cleanBn
            !mergedTranslations["bn"].isNullOrBlank() -> mergedTranslations["bn"]!!
            else -> cleanBn.ifBlank { rawOrig }
        }

        if (finalEn.isNotBlank() && !finalEn.equals(finalBn, ignoreCase = true)) {
            mergedTranslations.putIfAbsent("en", finalEn)
            mergedTranslations.putIfAbsent("bn", finalBn)
        }

        return item.copy(
            en = finalEn,
            bn = finalBn,
            originalLabel = rawOrig,
            translations = mergedTranslations,
            subcategories = enrichedSubs
        )
    }

    /**
     * Checks whether a manual label (category or subcategory) still needs asynchronous online
     * meaning detection & English-pivot translation (e.g. not yet resolved in BN/EN or missing
     * the currently active language).
     */
    fun labelNeedsOnlineTranslation(
        en: String,
        bn: String,
        originalLabel: String,
        translations: Map<String, String>,
        activeLanguage: AppLanguage
    ): Boolean {
        val seed = originalLabel.trim().ifBlank { en.trim().ifBlank { bn.trim() } }
        if (seed.length < 2) return false
        if (isProtectedBrandLabel(seed) || isMarkedNonTranslatable(seed)) return false
        val activeCode = activeLanguage.code.lowercase(Locale.ROOT)

        // If built-in dictionary or persistent online cache already has EN + BN + activeCode, skip online call
        val pivotCandidates = listOfNotNull(
            translations["en"]?.trim()?.takeIf { it.isNotBlank() },
            en.trim().takeIf { it.isNotBlank() },
            bn.trim().takeIf { it.isNotBlank() },
            seed.takeIf { it.isNotBlank() }
        ).distinct()
        for (cand in pivotCandidates) {
            val builtIn = lookupBuiltInTranslations(cand)
            if (builtIn != null &&
                !builtIn["en"].isNullOrBlank() &&
                !builtIn["bn"].isNullOrBlank() &&
                (activeCode == "en" || activeCode == "bn" || !builtIn[activeCode].isNullOrBlank())
            ) {
                return false
            }
            val cached = lookupPersistentTranslations(cand)
            if (cached != null &&
                !cached["en"].isNullOrBlank() &&
                !cached["bn"].isNullOrBlank() &&
                !cached[activeCode].isNullOrBlank()
            ) {
                return false
            }
        }

        val hasDistinctEnBn = en.isNotBlank() && bn.isNotBlank() && !en.equals(bn, ignoreCase = true)
        if (!hasDistinctEnBn) return true
        if (activeCode != "en" && activeCode != "bn" && translations[activeCode].isNullOrBlank()) {
            return true
        }
        return false
    }

    /**
     * Merges validated online English-pivot translations back into [item] non-destructively.
     * Never replaces existing valid user text with blank or junk values.
     */
    fun mergeOnlineTranslations(
        item: ManagedCategoryItem,
        categoryTranslation: OnlineLabelTranslation?,
        subcategoryTranslations: Map<String, OnlineLabelTranslation>
    ): ManagedCategoryItem {
        val updatedCat = if (categoryTranslation != null && categoryTranslation.hasClearMeaning) {
            val mergedMap = LinkedHashMap<String, String>(item.translations)
            categoryTranslation.translations.forEach { (k, v) ->
                val cleanVal = sanitizeTranslatedLabel(v)
                if (cleanVal.isNotBlank()) mergedMap[k.lowercase(Locale.ROOT)] = cleanVal
            }
            val canonicalEn = sanitizeTranslatedLabel(categoryTranslation.canonicalEnglish)
                .takeIf { it.isNotBlank() }
                ?: mergedMap["en"]
            val resolvedBn = mergedMap["bn"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }
            if (!canonicalEn.isNullOrBlank()) {
                mergedMap["en"] = canonicalEn
            }
            val orig = item.originalLabel.trim().ifBlank { item.en.trim().ifBlank { item.bn.trim() } }
            val nextEn = canonicalEn ?: item.en
            val nextBn = resolvedBn ?: item.bn
            item.copy(
                en = nextEn,
                bn = nextBn,
                originalLabel = orig,
                translations = mergedMap
            )
        } else {
            item
        }

        val updatedSubs = updatedCat.subcategories.map { sub ->
            val tr = subcategoryTranslations[sub.key]
            if (tr != null && tr.hasClearMeaning) {
                val mergedMap = LinkedHashMap<String, String>(sub.translations)
                tr.translations.forEach { (k, v) ->
                    val cleanVal = sanitizeTranslatedLabel(v)
                    if (cleanVal.isNotBlank()) mergedMap[k.lowercase(Locale.ROOT)] = cleanVal
                }
                val canonicalEn = sanitizeTranslatedLabel(tr.canonicalEnglish)
                    .takeIf { it.isNotBlank() }
                    ?: mergedMap["en"]
                val resolvedBn = mergedMap["bn"]?.let(::sanitizeTranslatedLabel)?.takeIf { it.isNotBlank() }
                if (!canonicalEn.isNullOrBlank()) {
                    mergedMap["en"] = canonicalEn
                }
                val orig = sub.originalLabel.trim().ifBlank { sub.en.trim().ifBlank { sub.bn.trim() } }
                sub.copy(
                    en = canonicalEn ?: sub.en,
                    bn = resolvedBn ?: sub.bn,
                    originalLabel = orig,
                    translations = mergedMap
                )
            } else {
                sub
            }
        }

        return updatedCat.copy(subcategories = updatedSubs)
    }

    /**
     * Checks whether [query] matches any known localized form of a category or subcategory
     * (including en, bn, originalLabel, and cached translations).
     */
    fun matchesAnyLabel(
        query: String,
        en: String,
        bn: String,
        originalLabel: String = "",
        translations: Map<String, String> = emptyMap()
    ): Boolean {
        val clean = query.trim()
        if (clean.isBlank()) return false
        if (en.equals(clean, ignoreCase = true) || bn.equals(clean, ignoreCase = true)) return true
        if (originalLabel.isNotBlank() && originalLabel.equals(clean, ignoreCase = true)) return true
        return translations.values.any { it.equals(clean, ignoreCase = true) }
    }
}

/**
 * Structured result from background online meaning detection & English-pivot translation.
 */
data class OnlineLabelTranslation(
    val id: String,
    val hasClearMeaning: Boolean,
    val canonicalEnglish: String = "",
    val translations: Map<String, String> = emptyMap()
)
