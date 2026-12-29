package com.example.data.ai

import com.example.data.model.BuiltInCategoriesCatalog
import com.example.data.model.ExpenseCategory
import com.example.data.model.ManagedCategoryItem
import com.example.data.model.SubcategoryOption
import com.example.data.model.TransactionType
import com.example.localization.AppLanguage
import java.util.Locale

data class DetectedCategoryMatch(
    val managedCategory: ManagedCategoryItem,
    val legacyCategory: ExpenseCategory,
    val isExactCustomMatch: Boolean = false,
    val matchedSubcategory: SubcategoryOption? = null
)

/**
 * Unified, single-source-of-truth category & transaction-type detection engine shared across
 * Voice Entry, Receipt / Voucher Scan, and Plus (+) Quick / Daily Entry.
 *
 * - Supports all 5 expanded Income categories and all 12 expanded Expense categories
 * - Supports user-created custom categories instantaneously (matched before built-ins)
 * - Keeps Voice & Receipt fully decoupled from direct Firebase calls
 */
object UnifiedCategoryDetector {

    private val standaloneBanglaTeaRegex = Regex("(?:^|[\\s,।\\-+()\"'])চা(?:$|[\\s,।\\-+()\"'র])")

    private val diningAndMealKeywords = listOf(
        "food", "meal", "meals", "lunch", "dinner", "breakfast", "brunch", "supper",
        "dining", "dine", "ate", "eating", "eat", "restaurant", "cafe", "coffee", "tea",
        "snack", "snacks", "bakery", "biryani", "kacchi", "tehari", "khichuri", "burger", "pizza",
        "sandwich", "shawarma", "kebab", "kabab", "kitchen", "kfc", "mcdonald", "dominos",
        "foodpanda", "talabat", "deliveroo", "nasta", "khabar", "kheyechi", "khelam", "bhat",
        "paratha", "juice", "ice cream", "dessert", "fast food", "takeaway", "takeout",
        "fried chicken", "noodles", "pasta",
        "খাবার", "খাওয়া", "খাওয়া", "খেয়েছি", "খেয়েছি", "খেলাম", "খাইছি", "খাইলাম",
        "নাস্তা", "সকালের নাস্তা", "দুপুরের খাবার", "রাতের খাবার", "দুপুরে", "ভাত", "রুটি", "পরোটা",
        "খিচুড়ি", "খিচুড়ি", "তেহারি", "কাচ্চি", "বিরিয়ানি", "বিরিয়ানি", "পোলাও", "কাবাব",
        "শর্মা", "শাওয়ারমা", "শাওয়ারমা", "বার্গার", "পিৎজা", "পিজ্জা", "স্যান্ডউইচ", "ফাস্টফুড",
        "হোটেল", "হোটেলে", "রেস্টুরেন্ট", "রেস্টুরেন্টে", "রেস্তোরাঁ", "ক্যাফে", "কফি",
        "চা-নাস্তা", "চা নাস্তা", "এক কাপ চা", "সিঙ্গারা", "সমুচা", "মিষ্টি", "আইসক্রিম", "জুস",
        "লাঞ্চ", "ডিনার", "ব্রেকফাস্ট", "স্ন্যাকস", "ফুডপান্ডা", "ফুড", "ডাইনিং"
    )

    private val mealConsumptionKeywords = listOf(
        "lunch", "dinner", "breakfast", "brunch", "supper", "restaurant", "cafe", "ate", "eating", "dining",
        "biryani", "kacchi", "burger", "pizza", "shawarma", "coffee", "foodpanda", "talabat",
        "খেয়েছি", "খেয়েছি", "খেলাম", "খাইছি", "খাইলাম", "রেস্টুরেন্ট", "রেস্টুরেন্টে",
        "ক্যাফে", "নাস্তা", "লাঞ্চ", "ডিনার", "ব্রেকফাস্ট", "দুপুরের খাবার", "রাতের খাবার",
        "বিরিয়ানি", "বিরিয়ানি", "কাচ্চি", "বার্গার", "পিৎজা", "পিজ্জা", "কফি"
    )

    private val strongGroceryKeywords = listOf(
        "grocery", "groceries", "grocer", "supermarket", "super shop", "supershop", "hypermarket",
        "shwapno", "agora", "meena bazar", "meena", "unimart", "chaldal", "lulu", "carrefour",
        "sultan center", "sultan", "bazar", "bazaar", "kacha bazar", "raw market", "mart",
        "কাঁচাবাজার", "কাঁচা বাজার", "বাজার খরচ", "বাজার করেছি", "বাজার করলাম", "বাজার",
        "গ্রোসারি", "মুদি", "মুদিখানা", "সুপারশপ", "সুপার শপ", "হাইপারমার্কেট",
        "স্বপ্ন", "আগোরা", "মীনা বাজার", "চালডাল"
    )

    private val rawGroceryItemKeywords = listOf(
        "vegetables", "vegetable", "veggies", "fruits", "raw fish", "raw meat", "lentils", "spices",
        "flour", "rice", "milk", "eggs", "market",
        "সবজি", "শাকসবজি", "তরকারি", "মাছ", "মাংস", "চাল", "ডাল", "আটা", "ময়দা", "ময়দা",
        "চিনি", "লবণ", "পেঁয়াজ", "পেঁয়াজ", "রসুন", "আদা", "মসলা", "ডিম", "দুধ"
    )

    private val housingRentKeywords = listOf(
        "house rent", "room rent", "flat rent", "apartment rent", "home rent", "rent", "housing",
        "landlord", "hostel", "mess", "accommodation", "mortgage", "service charge", "basha bhara", "bara",
        "বাসা ভাড়া", "বাসা ভাড়া", "বাড়ি ভাড়া", "বাড়ি ভাড়া", "রুম ভাড়া", "রুম ভাড়া",
        "আবাসন", "ফ্ল্যাট ভাড়া", "ফ্ল্যাট ভাড়া", "মেস ভাড়া", "মেস ভাড়া", "সার্ভিস চার্জ"
    )

    private val mobileInternetKeywords = listOf(
        "wifi", "wi-fi", "internet", "broadband", "mobile recharge", "recharge", "telecom",
        "sim", "esim", "e-sim", "roaming", "data pack", "internet pack", "minute pack", "bundle pack",
        "zain", "ooredoo", "stc", "grameenphone", "robi", "banglalink", "airtel", "teletalk",
        "postpaid", "prepaid", "satellite internet", "starlink",
        "ইন্টারনেট", "ওয়াইফাই", "ওয়াইফাই", "ওয়াই-ফাই", "ব্রডব্যান্ড", "মোবাইল রিচার্জ",
        "রিচার্জ", "ফ্লেক্সিলোড", "মিনিট প্যাক", "ইন্টারনেট প্যাক", "সিম", "রোমিং"
    )

    private val utilitiesBillKeywords = listOf(
        "electricity", "electric", "power bill", "desco", "dpdc", "nesco", "wasa", "titas",
        "gas bill", "water bill", "utility", "utilities", "bill", "current bill",
        "বিদ্যুৎ", "বিদ্যুৎ বিল", "কারেন্ট বিল", "গ্যাস", "গ্যাস বিল", "পানি", "পানির বিল",
        "ওয়াসা", "ওয়াসা", "ডেসকো", "ডিপিডিসি", "তিতাস", "ইউটিলিটি", "বিল"
    )

    private val transportKeywords = listOf(
        "uber", "pathao", "careem", "cng", "rickshaw", "bus", "metro", "train",
        "taxi", "cab", "commute", "transport", "fare", "auto", "launch", "boat",
        "রিকশা", "উবার", "পাঠাও", "সিএনজি", "বাস", "বাস ভাড়া", "বাস ভাড়া", "মেট্রো", "মেট্রোরেল",
        "ট্রেন", "লঞ্চ", "নৌকা", "গাড়ি ভাড়া", "গাড়ি ভাড়া", "ভাড়া", "ভাড়া", "যাতায়াত", "যাতায়াত", "পরিবহন", "ট্যাক্সি"
    )

    private val vehicleKeywords = listOf(
        "fuel", "petrol", "octane", "diesel", "gasoline", "parking", "toll", "car wash",
        "car service", "bike service", "garage", "workshop", "spare parts", "tyre", "tire",
        "engine oil", "vehicle", "registration", "fitness",
        "তেল", "ফুয়েল", "ফুয়েল", "পেট্রোল", "অকটেন", "ডিজেল", "পার্কিং", "টোল",
        "গাড়ি মেরামত", "গাড়ি মেরামত", "বাইক মেরামত", "সার্ভিসিং", "পার্টস"
    )

    private val educationKeywords = listOf(
        "tuition", "school fee", "college fee", "university", "semester", "exam fee", "coaching",
        "books", "study", "course", "training", "education", "admission",
        "শিক্ষা", "পড়াশোনা", "পড়াশোনা", "টিউশন", "স্কুল ফি", "কলেজ ফি", "বিশ্ববিদ্যালয়", "কোচিং", "পরীক্ষার ফি", "বই"
    )

    private val familyKeywords = listOf(
        "family support", "family expense", "parents", "mother", "father", "wife", "spouse",
        "children", "elder care", "home support", "family", "baba", "ma", "ammu", "abbu", "pets",
        "পরিবার", "পরিবারের", "মা-বাবা", "মা বাবা", "আব্বু", "আম্মু", "বউ", "সন্তান", "আত্মীয়", "পোষা প্রাণী"
    )

    private val sendRemittanceKeywords = listOf(
        "remittance", "send home", "sent home", "bashay pathiyechi", "deshe pathiyechi",
        "money abroad", "send to family",
        "রেমিট্যান্স", "দেশে পাঠিয়েছি", "দেশে পাঠিয়েছি", "বাসায় পাঠিয়েছি", "বাসায় পাঠিয়েছি",
        "বাড়িতে পাঠিয়েছি", "বাড়িতে পাঠিয়েছি", "দেশে পাঠানো", "বিদেশে টাকা পাঠানো"
    )

    private val healthKeywords = listOf(
        "medicine", "pharmacy", "doctor", "hospital", "clinic", "health", "medical", "med", "meds",
        "lab", "test", "diagnostic", "checkup", "dental", "dentist", "surgery", "prescription",
        "lazz pharma", "apollo", "evercare", "square hospital", "popular diagnostic", "telemedicine",
        "ঔষধ", "ওষুধ", "ডাক্তার", "ডাক্তার ফি", "হাসপাতাল", "ক্লিনিক", "ফার্মেসি",
        "চিকিৎসা", "স্বাস্থ্য", "রক্ত পরীক্ষা", "টেস্ট", "ডায়াগনস্টিক", "ডায়াগনস্টিক", "প্রেসক্রিপশন"
    )

    private val personalCareKeywords = listOf(
        "salon", "barber", "haircut", "gym", "fitness", "workout", "skin care", "skincare", "laundry", "dry clean",
        "সেলুন", "স্যালন", "জিম", "ব্যায়াম", "ব্যায়াম", "ত্বকের যত্ন", "লন্ড্রি", "ব্যক্তিগত যত্ন"
    )

    private val onlineShoppingKeywords = listOf(
        "daraz", "amazon", "chaldal", "online shopping", "online store", "ecommerce", "delivery charge",
        "অনলাইন কেনাকাটা", "অনলাইন শপ", "ডেলিভারি চার্জ", "দারাজ"
    )

    private val shoppingKeywords = listOf(
        "shopping", "clothes", "clothing", "apparel", "shirt", "pant", "pants", "shoe", "shoes",
        "dress", "saree", "panjabi", "electronics", "aarong", "gadget",
        "phone", "laptop", "mall", "store", "shop", "fashion", "watch", "bag", "cosmetics", "perfume",
        "কেনাকাটা", "পোশাক", "জামা", "কাপড়", "কাপড়", "শার্ট", "প্যান্ট", "জুতা", "শপিং",
        "শাড়ি", "শাড়ি", "পাঞ্জাবি", "ইলেকট্রনিক্স", "গ্যাজেট", "মোবাইল ফোন", "কসমেটিকস", "আড়ং", "আড়ং"
    )

    private val subscriptionsKeywords = listOf(
        "subscription", "subscriptions", "netflix", "spotify", "youtube", "icloud", "google one",
        "chatgpt", "openai", "prime video", "hoichoi", "chorki", "bioscope", "apple music",
        "canva", "adobe", "microsoft 365", "domain", "hosting", "vpn", "saas", "digital",
        "streaming", "app store", "play store", "ott", "dish bill", "cloud storage",
        "সাবস্ক্রিপশন", "ডিজিটাল", "ডিজিটাল সেবা", "নেটফ্লিক্স", "স্পটিফাই", "ইউটিউব",
        "হইচই", "চরকি", "স্ট্রিমিং", "সফটওয়্যার", "সফটওয়্যার", "ডিশ বিল", "ক্লাউড স্টোরেজ"
    )

    private val entertainmentKeywords = listOf(
        "cinema", "movie", "movies", "concert", "theme park", "sports", "recreation", "hobby", "gaming", "game",
        "সিনেমা", "কনসার্ট", "থিম পার্ক", "খেলাধুলা", "বিনোদন", "গেমিং", "গেম"
    )

    private val travelKeywords = listOf(
        "travel", "vacation", "holiday", "tour", "trip", "flight", "airline", "air ticket",
        "boarding", "hotel booking", "resort", "airbnb", "cox's bazar", "coxs bazar", "sylhet",
        "sajek", "visa", "passport", "luggage", "outing", "picnic", "sightseeing",
        "ভ্রমণ", "ভ্রমন", "ছুটি", "ট্যুর", "ট্রিপ", "ফ্লাইট", "এয়ার টিকেট", "এয়ার টিকেট",
        "বিমান টিকেট", "রিসোর্ট", "হোটেল বুকিং", "ভিসা", "পাসপোর্ট", "পিকনিক", "ঘুরতে", "কক্সবাজার"
    )

    private val donationSadaqahKeywords = listOf(
        "charity", "donation", "donate", "zakat", "sadaqah", "sadaka", "fitra", "mosque", "masjid",
        "madrasa", "orphanage", "relief", "help for needy",
        "দান", "সদকা", "সদকাহ", "যাকাত", "জাকাত", "ফিতরা", "মসজিদ", "মাদ্রাসা", "এতিমখানা",
        "অনুদান", "ত্রাণ", "সহযোগিতা"
    )

    private val religiousFestivalKeywords = listOf(
        "ramadan", "iftar", "sehri", "eid", "qurbani", "hajj", "umrah", "puja", "christmas",
        "রমজান", "ইফতার", "সেহরি", "ঈদুল ফিতর", "ঈদুল আযহা", "কোরবানি", "হজ", "ওমরাহ", "পূজা", "বড়দিন"
    )

    private val giftsKeywords = listOf(
        "gift", "gifts", "present", "wedding gift", "birthday gift", "salami", "eidi", "tips",
        "উপহার", "গিফট", "সালামি", "ঈদি", "বকশিশ"
    )

    private val eventsKeywords = listOf(
        "wedding", "birthday party", "anniversary", "graduation", "family gathering", "event",
        "বিয়ে", "বিয়ে", "জন্মদিন", "বার্ষিকী", "অনুষ্ঠান"
    )

    private val govtDeductionKeywords = listOf(
        "govt ded", "gov ded", "govt deduction", "government deduction", "govt tax", "govt fee",
        "সরকারি কর্তন", "সরকারি ফি"
    )

    private val taxFeesInsuranceKeywords = listOf(
        "income tax", "tax", "vat", "bank charge", "service fee", "fine", "penalty", "insurance", "legal fee",
        "আয়কর", "আয়কর", "ট্যাক্স", "ভ্যাট", "ব্যাংক চার্জ", "জরিমানা", "বিমা", "বীমা", "আইনি ফি"
    )

    private val loanInstallmentKeywords = listOf(
        "emi", "installment", "instalment", "loan emi", "home loan emi", "car loan emi", "credit card installment",
        "ইএমআই", "কিস্তি", "ঋণের কিস্তি"
    )

    private val workBusinessExpenseKeywords = listOf(
        "office expense", "office supply", "office supplies", "printing", "photocopy", "business expense",
        "অফিস খরচ", "প্রিন্টিং", "ফটোকপি", "ব্যবসায়িক খরচ", "ব্যবসায়িক খরচ"
    )

    // --- Income Category Keywords (12 Categories) ---
    private val incomeSalaryKeywords = listOf(
        "salary", "wages", "payroll", "allowance", "stipend", "paycheck", "monthly pay",
        "overtime", "house rent allowance", "medical allowance", "beton", "bhata",
        "বেতন", "মাসিক বেতন", "ভাতা", "মাসিক ভাতা", "ওভারটাইম", "স্যালারি", "মাইনে"
    )

    private val incomeBonusKeywords = listOf(
        "bonus", "incentive", "incentives", "festival bonus", "eid bonus", "commission",
        "performance bonus", "appraisal", "increment", "baksheesh",
        "বোনাস", "ঈদ বোনাস", "উৎসব বোনাস", "ইনসেনটিভ", "কমিশন", "ইনক্রিমেন্ট"
    )

    private val incomeFreelancingKeywords = listOf(
        "freelance", "freelancing", "remote work", "upwork", "fiverr", "hourly income", "project income",
        "ফ্রিল্যান্স", "ফ্রিল্যান্সিং", "রিমোট কাজ", "প্রজেক্ট আয়", "ঘণ্টাভিত্তিক আয়"
    )

    private val incomeContentSocialKeywords = listOf(
        "youtube", "facebook", "tiktok", "adsense", "sponsorship", "affiliate", "creator", "content",
        "ইউটিউব", "ফেসবুক", "টিকটক", "স্পনসরশিপ", "অ্যাফিলিয়েট", "কনটেন্ট"
    )

    private val incomeRentPropertyKeywords = listOf(
        "house rent income", "shop rent", "office rent", "land lease", "rent income", "rental income", "property income",
        "বাসা ভাড়া আয়", "দোকান ভাড়া", "অফিস ভাড়া", "জমি লিজ", "ভাড়া আয়", "ভাড়া আয়"
    )

    private val incomeInvestmentReturnKeywords = listOf(
        "investment return", "investment income", "business profit", "profit share", "dividend", "roi", "payout",
        "quarterly return", "monthly profit", "capital return profit", "dps", "fdr", "savings certificate", "interest",
        "বিনিয়োগ রিটার্ন", "বিনিয়োগ রিটার্ন", "বিনিয়োগ থেকে আয়", "ব্যবসায়িক লাভ", "ব্যবসায়িক লাভ",
        "লভ্যাংশ", "মুনাফা", "মাসিক লাভ", "সঞ্চয়পত্র", "ডিপিএস", "এফডিআর", "প্রফিট", "রিটার্ন"
    )

    private val incomeRemittanceKeywords = listOf(
        "remittance", "money from abroad", "family support", "gift money", "inheritance",
        "রেমিট্যান্স", "বিদেশ থেকে টাকা", "পারিবারিক সহায়তা", "উপহারের টাকা", "উত্তরাধিকার"
    )

    private val incomeGovtBenefitsKeywords = listOf(
        "pension", "scholarship", "stipend", "govt allowance", "government allowance", "subsidy", "freedom fighter",
        "পেনশন", "বৃত্তি", "সরকারি ভাতা", "ভর্তুকি", "মুক্তিযোদ্ধা ভাতা"
    )

    private val incomeAgricultureKeywords = listOf(
        "crop", "agriculture", "livestock", "fishery", "dairy", "poultry", "farm",
        "ফসল", "কৃষি", "গবাদিপশু", "মৎস্য", "দুগ্ধ", "পোল্ট্রি"
    )

    private val incomeServiceProfessionalKeywords = listOf(
        "tuition income", "tuition", "coaching", "consultancy", "consulting", "training", "professional fee",
        "টিউশন", "টিউশনি", "কোচিং", "কনসালটেন্সি", "প্রশিক্ষণ", "পেশাদার"
    )

    private val incomeBusinessKeywords = listOf(
        "business", "side income", "side hustle", "client", "project", "sales", "shop income",
        "profit", "revenue", "partnership",
        "ব্যবসা", "ব্যবসায়িক", "ব্যবসায়িক", "সাইড ইনকাম", "ক্লায়েন্ট", "ক্লায়েন্ট",
        "বিক্রি", "বিক্রয়", "লাভ", "দোকান"
    )

    private val incomeRefundKeywords = listOf(
        "refund", "refunded", "cashback", "cash back", "rebate", "reimbursement", "reimbursed",
        "reversal", "reversed", "return money", "money back", "chargeback", "discount back", "reward", "prize", "used item",
        "রিফান্ড", "ক্যাশব্যাক", "ক্যাশ ব্যাক", "ফেরত", "টাকা ফেরত", "রিভার্সাল", "রিইম্বার্সমেন্ট", "পুরস্কার"
    )

    // --- Lending / Borrowing / Loan Return / Loan Repayment Keywords ---
    private val giveLoanKeywords = listOf(
        "give loan", "gave loan", "loan given", "lent", "lend", "lending", "cash help", "urgent loan",
        "ধার প্রদান", "ধার দিয়েছি", "ধার দিয়েছি", "ধার দিলাম", "ধার দেয়া", "ধার দেওয়া",
        "কর্জ দিয়েছি", "কর্জ দিয়েছি", "কর্জ প্রদান", "হাওলাত দিয়েছি", "হাওলাত দিয়েছি",
        "নগদ সহায়তা", "নগদ সহায়তা", "জরুরি ধার", "dhar diyechi", "dhar dilam"
    )

    private val loanRepaidKeywords = listOf(
        "loan repaid", "repaid loan", "repay loan", "loan repayment", "debt repaid", "debt repayment",
        "cash repaid", "partial repaid", "paid back loan",
        "ধার শোধ", "ঋণ শোধ", "দেনা শোধ", "ধার পরিশোধ", "ঋণ পরিশোধ", "দেনা পরিশোধ",
        "কর্জ শোধ", "কর্জ পরিশোধ", "নগদ পরিশোধ", "আংশিক পরিশোধ",
        "ব্যাংক / কার্ড থেকে", "mfs থেকে", "dhar shodh", "dena shodh"
    )

    private val takeLoanKeywords = listOf(
        "take loan", "took loan", "loan taken", "borrow", "borrowed", "borrowing", "urgent need",
        "ধার গ্রহণ", "ধার নিয়েছি", "ধার নিয়েছি", "ধার নিলাম", "ঋণ গ্রহণ", "ঋণ নিয়েছি", "ঋণ নিয়েছি",
        "কর্জ নিয়েছি", "কর্জ নিয়েছি", "হাওলাত নিয়েছি", "হাওলাত নিয়েছি",
        "নগদ গ্রহণ", "জরুরি প্রয়োজন", "জরুরি প্রয়োজন", "dhar niyechi", "dhar nilam"
    )

    private val loanReceivedKeywords = listOf(
        "loan received", "loan return", "loan returned", "loan collected", "receivable return",
        "cash return", "partial return", "got back loan", "paid me back",
        "পাওনা ফেরত", "ধার ফেরত", "কর্জ ফেরত", "হাওলাত ফেরত", "পাওনা পেয়েছি", "পাওনা পেয়েছি",
        "ব্যাংক / কার্ডে ফেরত", "mfs-এ ফেরত", "নগদ ফেরত", "আংশিক ফেরত", "paona ferot"
    )

    // --- Unified Transaction Type Signals ---
    private val typeTransferKeywords = listOf(
        "transfer", "transferred", "remit", "remitted", "send to", "sent to", "move to", "moved to",
        "bank transfer", "wallet transfer", "beftn", "npsb", "->",
        "ট্রান্সফার", "স্থানান্তর", "পাঠিয়েছি", "পাঠিয়েছি", "পাঠালাম", "পাঠাইছি", "সরালাম",
        "pathiyechi", "pathalam", "pathaichi"
    )

    private val typeIncomeKeywords = listOf(
        "income", "salary", "received", "receive", "credited", "cash in", "cash-in", "cashin",
        "add money", "deposit", "deposited", "bonus", "incentive", "refund", "cashback",
        "freelance", "got paid", "paid me", "earned", "dividend", "profit", "side income",
        "beton", "peyechi", "pelam", "dhukeche", "dhukse", "dhuklo", "joma hoyeche", "joma", "eseche",
        "ঢুকেছে", "ঢুকছে", "ঢুকলো", "ঢুকল", "পেয়েছি", "পেয়েছি", "পেলাম", "পাওয়া গেছে", "পাওয়া গেছে",
        "জমা হয়েছে", "জমা হয়েছে", "জমা হলো", "জমা হল", "জমা", "এসেছে", "আসছে",
        "আয়", "আয়", "বেতন", "ভাতা", "বোনাস", "ইনসেনটিভ", "ক্যাশ ইন", "অ্যাড মানি", "রিফান্ড", "ক্যাশব্যাক", "মুনাফা", "লাভ"
    )

    private val typeExpenseKeywords = listOf(
        "spent", "spend", "paid", "bought", "buy", "expense", "cost", "purchase", "purchased",
        "cash out", "cash-out", "debited", "withdraw", "ate", "eating", "pay bill", "payment",
        "খরচ", "কিনেছি", "কিনলাম", "দিয়েছি", "দিয়েছি", "দিলাম", "কেটেছে", "ক্যাশ আউট",
        "পেমেন্ট", "বিল দিয়েছি", "বিল দিয়েছি", "খেয়েছি", "খেয়েছি", "খেলাম", "খাইছি",
        "khoroch", "kinechi", "kinlam", "kheyechi", "khelam", "dilam", "diyechi"
    )

    fun detectTransactionType(
        text: String,
        fallbackType: TransactionType = TransactionType.EXPENSE
    ): TransactionType {
        val raw = text.trim()
        if (raw.isBlank()) return fallbackType
        val lower = ReceiptVoucherMatcher.toAsciiDigits(raw).lowercase(Locale.US)

        val hasTransferVerb = typeTransferKeywords.any { matchesKeyword(lower, it) }
        val hasDirectionalTransfer = Regex("(?:from|theke|থেকে|হতে).+(?:to|te|তে|একাউন্টে|অ্যাকাউন্টে|ব্যাংকে|ওয়ালেটে|ওয়ালেটে|->)")
            .containsMatchIn(lower)
        val lowerForExpense = lower.replace("got paid", " ").replace("paid me", " ")
        val hasIncome = typeIncomeKeywords.any { matchesKeyword(lower, it) } ||
            (matchesKeyword(lower, "credit") && !lower.contains("credit card") && !lower.contains("credit limit"))
        val hasExpense = typeExpenseKeywords.any { matchesKeyword(lowerForExpense, it) }

        val isGiveOrRepayLoan = giveLoanKeywords.any { matchesKeyword(lower, it) } ||
            loanRepaidKeywords.any { matchesKeyword(lower, it) }
        val isTakeOrReceiveLoan = takeLoanKeywords.any { matchesKeyword(lower, it) } ||
            loanReceivedKeywords.any { matchesKeyword(lower, it) }

        return when {
            isGiveOrRepayLoan && !isTakeOrReceiveLoan -> TransactionType.EXPENSE
            isTakeOrReceiveLoan && !isGiveOrRepayLoan -> TransactionType.INCOME
            hasTransferVerb && (hasDirectionalTransfer || !hasIncome) -> TransactionType.TRANSFER
            hasIncome && !hasExpense && !hasTransferVerb -> TransactionType.INCOME
            hasExpense && !hasIncome -> TransactionType.EXPENSE
            hasIncome && !lower.contains("খরচ") && !lower.contains("ক্যাশ আউট") && !lower.contains("cash out") -> TransactionType.INCOME
            else -> fallbackType
        }
    }

    /**
     * Detects the most accurate [ManagedCategoryItem] and its mapped [ExpenseCategory] for [text]
     * under [type]. Always checks active user-added custom categories first so newly added custom
     * categories synchronize immediately into smart detection across Voice, Receipt, and `+` Entry.
     */
    fun detectCategory(
        text: String,
        type: TransactionType,
        managedCategories: List<ManagedCategoryItem> = BuiltInCategoriesCatalog.all,
        language: AppLanguage = AppLanguage.BN
    ): DetectedCategoryMatch {
        val activeForType = managedCategories
            .filter { it.type == type && it.isActive }
            .ifEmpty { BuiltInCategoriesCatalog.defaultsFor(type) }

        val raw = text.trim()
        val lower = ReceiptVoucherMatcher.toAsciiDigits(raw).lowercase(Locale.US)

        // 1. Check user-created custom categories FIRST (exact, punctuation-normalized, or semantic narration match)
        if (lower.isNotBlank()) {
            val customMatch = activeForType
                .filter { !it.isBuiltIn }
                .map { item -> item to scoreCustomCategoryMatch(lower, item) }
                .filter { (_, score) -> score > 0 }
                .maxByOrNull { (_, score) -> score }
                ?.first
            if (customMatch != null) {
                return DetectedCategoryMatch(
                    managedCategory = customMatch,
                    legacyCategory = customMatch.legacyCategory ?: fallbackLegacy(type),
                    isExactCustomMatch = true,
                    matchedSubcategory = findBestSubcategory(raw, customMatch)
                )
            }
        }

        // 2. Built-in / expanded category detection by transaction type
        val targetId = when (type) {
            TransactionType.TRANSFER -> detectTransferCategoryId(lower)
            TransactionType.INCOME -> detectIncomeCategoryId(lower)
            TransactionType.EXPENSE -> detectExpenseCategoryId(lower)
        }

        // 3. Also check if user typed the exact label of any built-in/renamed category
        val isGenericFallbackTarget = targetId in setOf("exp_other", "inc_other", "trf_wallet")
        val matchedItem = activeForType.firstOrNull { it.id == targetId }
            ?: BuiltInCategoriesCatalog.defaultsFor(type).firstOrNull { it.id == targetId }
            ?: (if (!isGenericFallbackTarget) BuiltInCategoriesCatalog.byId(targetId) else null)
            ?: activeForType.firstOrNull { item -> matchesCustomCategory(lower, item) }
            ?: BuiltInCategoriesCatalog.byId(targetId)
            ?: activeForType.first()

        return DetectedCategoryMatch(
            managedCategory = matchedItem,
            legacyCategory = matchedItem.legacyCategory ?: fallbackLegacy(type),
            isExactCustomMatch = false,
            matchedSubcategory = if (lower.isNotBlank()) findBestSubcategory(raw, matchedItem) else null
        )
    }

    private fun detectTransferCategoryId(lower: String): String = when {
        listOf(
            "bank loan", "personal loan", "family loan", "friend loan", "business loan",
            "ব্যাংক ঋণ", "ব্যক্তিগত ঋণ", "পারিবারিক ঋণ", "বন্ধু থেকে ঋণ", "ব্যবসায়িক ঋণ", "ব্যবসায়িক ঋণ"
        ).any { matchesKeyword(lower, it) } ->
            com.example.data.model.LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID
        giveLoanKeywords.any { matchesKeyword(lower, it) } ||
            takeLoanKeywords.any { matchesKeyword(lower, it) } ||
            loanReceivedKeywords.any { matchesKeyword(lower, it) } ||
            loanRepaidKeywords.any { matchesKeyword(lower, it) } ->
            com.example.data.model.LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID
        sendRemittanceKeywords.any { matchesKeyword(lower, it) } ->
            com.example.data.model.LoanCategoryCodec.SEND_REMITTANCE_CATEGORY_ID
        listOf("dps", "fdr", "savings", "stock", "gold", "sanchaypatra", "ডিপিএস", "এফডিআর", "সঞ্চয়", "সঞ্চয়", "সঞ্চয়পত্র", "শেয়ার", "সোনা")
            .any { matchesKeyword(lower, it) } -> "trf_savings_investment"
        listOf("land", "flat", "apartment", "house purchase", "house sale", "জমি", "ফ্ল্যাট", "বাড়ি কেনা", "বাড়ি কেনা")
            .any { matchesKeyword(lower, it) } -> "trf_land_house"
        listOf("car purchase", "car sale", "bike purchase", "bike sale", "vehicle purchase", "গাড়ি কেনা", "বাইক কেনা")
            .any { matchesKeyword(lower, it) } -> "trf_vehicle_purchase_sale"
        listOf("asset sale", "sell gold", "sell gadget", "সম্পদ বিক্রি")
            .any { matchesKeyword(lower, it) } -> "trf_asset_sale"
        else -> "trf_wallet"
    }

    private fun detectIncomeCategoryId(lower: String): String {
        if (lower.isBlank()) return "inc_salary"
        return when {
            listOf(
                "bank loan", "personal loan", "family loan", "friend loan", "business loan",
                "ব্যাংক ঋণ", "ব্যক্তিগত ঋণ", "পারিবারিক ঋণ", "বন্ধু থেকে ঋণ", "ব্যবসায়িক ঋণ"
            ).any { matchesKeyword(lower, it) } ->
                com.example.data.model.LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID
            takeLoanKeywords.any { matchesKeyword(lower, it) } ||
                loanReceivedKeywords.any { matchesKeyword(lower, it) } ->
                com.example.data.model.LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID
            incomeInvestmentReturnKeywords.any { matchesKeyword(lower, it) } ->
                com.example.data.model.InvestmentReturnCodec.INVESTMENT_RETURN_CATEGORY_ID
            incomeRefundKeywords.any { matchesKeyword(lower, it) } -> "inc_refund"
            incomeBonusKeywords.any { matchesKeyword(lower, it) } -> "inc_salary"
            incomeFreelancingKeywords.any { matchesKeyword(lower, it) } -> "inc_freelancing"
            incomeContentSocialKeywords.any { matchesKeyword(lower, it) } -> "inc_content_social"
            incomeRentPropertyKeywords.any { matchesKeyword(lower, it) } -> "inc_rent_property"
            incomeRemittanceKeywords.any { matchesKeyword(lower, it) } -> "inc_remittance_family"
            incomeGovtBenefitsKeywords.any { matchesKeyword(lower, it) } -> "inc_govt_benefits"
            incomeAgricultureKeywords.any { matchesKeyword(lower, it) } -> "inc_agriculture"
            incomeServiceProfessionalKeywords.any { matchesKeyword(lower, it) } -> "inc_service_professional"
            incomeBusinessKeywords.any { matchesKeyword(lower, it) } -> "inc_business"
            incomeSalaryKeywords.any { matchesKeyword(lower, it) } -> "inc_salary"
            else -> "inc_other"
        }
    }

    private fun detectExpenseCategoryId(lower: String): String {
        if (lower.isBlank()) return "exp_other"

        // Strip travel place names that contain "বাজার"/"bazar" (e.g., কক্সবাজার / Cox's Bazar)
        // before running grocery matching so travel entries never misclassify as Groceries.
        val lowerForGroceryCheck = lower
            .replace("কক্সবাজার", " ")
            .replace("cox's bazar", " ")
            .replace("coxs bazar", " ")

        val hasDining = diningAndMealKeywords.any { matchesKeyword(lower, it) } ||
            standaloneBanglaTeaRegex.containsMatchIn(lower)
        val hasMealConsumption = mealConsumptionKeywords.any { matchesKeyword(lower, it) }
        val hasStrongGrocery = strongGroceryKeywords.any { matchesKeyword(lowerForGroceryCheck, it) }
        val hasRawGroceryItem = rawGroceryItemKeywords.any { matchesKeyword(lowerForGroceryCheck, it) }

        return when {
            // Lending / Debt Repayment map to Debt & Receivables
            giveLoanKeywords.any { matchesKeyword(lower, it) } ||
                loanRepaidKeywords.any { matchesKeyword(lower, it) } ->
                com.example.data.model.LoanCategoryCodec.DEBT_RECEIVABLES_CATEGORY_ID

            // Reserve Groceries for explicit market/grocery shopping (not eating out / meals)
            hasStrongGrocery && !hasMealConsumption -> "exp_groceries"

            // Meals, dining out, lunch, dinner, breakfast, snacks, biryani, restaurant, food items
            hasDining -> "exp_food_dining"

            // Raw grocery items when no dining/eating context is present
            hasRawGroceryItem -> "exp_groceries"

            // Donation & Sadaqah
            donationSadaqahKeywords.any { matchesKeyword(lower, it) } -> "exp_donation_sadaqah"

            // Gifts
            giftsKeywords.any { matchesKeyword(lower, it) } -> "exp_gifts"

            // Religious & Festivals
            religiousFestivalKeywords.any { matchesKeyword(lower, it) } -> "exp_religious_festivals"

            // Education
            educationKeywords.any { matchesKeyword(lower, it) } -> "exp_education"

            // Family (check before generic transport/other)
            familyKeywords.any { matchesKeyword(lower, it) } ||
                sendRemittanceKeywords.any { matchesKeyword(lower, it) } -> "exp_family"

            // Mobile & Internet Bills (distinct from Home & Utilities)
            mobileInternetKeywords.any { matchesKeyword(lower, it) } -> "exp_mobile_internet"

            // Home & Utilities (house rent, electricity, gas, water, service charge)
            housingRentKeywords.any { matchesKeyword(lower, it) } ||
                utilitiesBillKeywords.any { matchesKeyword(lower, it) } -> "exp_housing_rent"

            // Health & Medical
            healthKeywords.any { matchesKeyword(lower, it) } -> "exp_health"

            // Personal Care
            personalCareKeywords.any { matchesKeyword(lower, it) } -> "exp_personal_care"

            // Travel & Holidays (flights, tours, resorts, visa — check before generic transport)
            travelKeywords.any { matchesKeyword(lower, it) } -> "exp_travel"

            // Vehicle Expenses (fuel, garage, parking, toll)
            vehicleKeywords.any { matchesKeyword(lower, it) } -> "exp_vehicle"

            // Transport
            transportKeywords.any { matchesKeyword(lower, it) } -> "exp_transport"

            // Government Deduction
            govtDeductionKeywords.any { matchesKeyword(lower, it) } -> "exp_govt_deduction"

            // Loan & Installments
            loanInstallmentKeywords.any { matchesKeyword(lower, it) } -> "exp_loan_installments"

            // Tax, Fees & Insurance
            taxFeesInsuranceKeywords.any { matchesKeyword(lower, it) } -> "exp_tax_fees_insurance"

            // Digital Subscriptions
            subscriptionsKeywords.any { matchesKeyword(lower, it) } -> "exp_subscriptions"

            // Entertainment
            entertainmentKeywords.any { matchesKeyword(lower, it) } -> "exp_entertainment"

            // Events
            eventsKeywords.any { matchesKeyword(lower, it) } -> "exp_events"

            // Work & Business
            workBusinessExpenseKeywords.any { matchesKeyword(lower, it) } -> "exp_work_business"

            // Online Shopping
            onlineShoppingKeywords.any { matchesKeyword(lower, it) } -> "exp_online_shopping"

            // Shopping
            shoppingKeywords.any { matchesKeyword(lower, it) } -> "exp_shopping"

            else -> "exp_other"
        }
    }

    private data class SemanticCustomConcept(
        val categoryLabelHints: List<String>,
        val receiptNarrationHints: List<String>,
        val bonusScore: Int = 50
    )

    private val semanticCustomConcepts = listOf(
        // Government deduction / tax / levy / statutory withholding (e.g., "10% Govt Ded" -> "সরকারি কর্তন।")
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "সরকারি কর্তন", "সরকারি", "কর্তন", "ট্যাক্স", "আয়কর", "আয়কর", "ভ্যাট", "শুল্ক",
                "govt ded", "gov ded", "govt deduction", "government deduction", "deduction",
                "tax", "income tax", "vat", "withholding", "levy", "excise", "duty", "surcharge"
            ),
            receiptNarrationHints = listOf(
                "govt ded", "gov ded", "govt. ded", "govt deduction", "gov deduction",
                "government deduction", "government ded", "govt tax", "gov tax", "govt fee",
                "govt levy", "govt charge", "deduction", "deducted", "withholding tax",
                "income tax", "tax ded", "tax deduction", "excise duty", "customs duty",
                "vat", "surcharge", "cess", "সরকারি কর্তন", "কর্তন", "আয়কর", "আয়কর", "ট্যাক্স", "ভ্যাট", "শুল্ক"
            ),
            bonusScore = 75
        ),
        // Loan / EMI / Installment repayment
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "লোন", "ঋণ", "কিস্তি", "ইএমআই", "loan", "emi", "installment", "repayment", "mortgage"
            ),
            receiptNarrationHints = listOf(
                "loan", "emi", "installment", "instalment", "repayment", "mortgage", "debt",
                "লোন", "ঋণ", "কিস্তি", "ইএমআই"
            ),
            bonusScore = 60
        ),
        // Savings / DPS / FDR / Investment
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "সঞ্চয়", "সঞ্চয়", "ডিপিএস", "এফডিআর", "বিনিয়োগ", "বিনিয়োগ", "শেয়ার", "শেয়ার",
                "saving", "savings", "dps", "fdr", "investment", "mutual fund", "stock", "share"
            ),
            receiptNarrationHints = listOf(
                "dps", "fdr", "savings", "saving deposit", "fixed deposit", "investment",
                "mutual fund", "sanchaypatra", "সঞ্চয়", "সঞ্চয়", "ডিপিএস", "এফডিআর", "বিনিয়োগ", "বিনিয়োগ"
            ),
            bonusScore = 60
        ),
        // Insurance / Policy premium
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "বীমা", "বিমা", "ইনস্যুরেন্স", "পলিসি", "insurance", "premium", "policy"
            ),
            receiptNarrationHints = listOf(
                "insurance", "premium", "policy", "metlife", "green delta", "বীমা", "বিমা", "ইনস্যুরেন্স"
            ),
            bonusScore = 60
        ),
        // Bank charges / service fee / fine / penalty
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "ব্যাংক চার্জ", "সার্ভিস চার্জ", "চার্জ", "জরিমানা", "ফি",
                "bank charge", "service charge", "fee", "fine", "penalty", "charge"
            ),
            receiptNarrationHints = listOf(
                "bank charge", "service charge", "annual fee", "card fee", "sms fee",
                "maintenance fee", "late fee", "penalty", "fine", "ব্যাংক চার্জ", "সার্ভিস চার্জ", "জরিমানা"
            ),
            bonusScore = 50
        ),
        // Education / Tuition / School / Books
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "শিক্ষা", "পড়াশোনা", "পড়াশোনা", "স্কুল", "কলেজ", "বিশ্ববিদ্যালয়", "বিশ্ববিদ্যালয়",
                "টিউশন", "বই", "education", "tuition", "school", "college", "university", "books", "course"
            ),
            receiptNarrationHints = listOf(
                "tuition", "school fee", "college fee", "university", "semester", "exam fee",
                "admission", "course", "books", "stationery", "শিক্ষা", "স্কুল", "কলেজ", "টিউশন"
            ),
            bonusScore = 55
        ),
        // Vehicle / Car / Bike maintenance & repair
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "গাড়ি", "গাড়ি", "বাইক", "মোটরসাইকেল", "মেরামত", "সার্ভিসিং",
                "car", "vehicle", "bike", "repair", "maintenance", "servicing", "garage"
            ),
            receiptNarrationHints = listOf(
                "car service", "car wash", "garage", "workshop", "auto repair", "vehicle",
                "spare parts", "tyre", "tire", "engine oil", "maintenance", "মেরামত", "সার্ভিসিং"
            ),
            bonusScore = 55
        ),
        // Gym / Fitness / Salon / Laundry / Personal care
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "জিম", "ব্যায়াম", "ব্যায়াম", "স্যালন", "সেলুন", "লন্ড্রি", "পার্সোনাল কেয়ার",
                "gym", "fitness", "salon", "barber", "laundry", "personal care", "grooming"
            ),
            receiptNarrationHints = listOf(
                "gym", "fitness", "workout", "salon", "barber", "haircut", "laundry", "dry clean",
                "জিম", "স্যালন", "সেলুন", "লন্ড্রি"
            ),
            bonusScore = 55
        ),
        // Office / Work supplies
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "অফিস", "অফিস খরচ", "কাজ", "office", "work", "supplies", "stationery"
            ),
            receiptNarrationHints = listOf(
                "office supply", "office supplies", "stationery", "printing", "photocopy", "courier",
                "অফিস", "কুরিয়ার", "কুরিয়ার"
            ),
            bonusScore = 50
        ),
        // Pet care
        SemanticCustomConcept(
            categoryLabelHints = listOf(
                "পোষা", "পোষা প্রাণী", "বিড়াল", "বিড়াল", "কুকুর", "pet", "pets", "vet"
            ),
            receiptNarrationHints = listOf(
                "pet shop", "pet food", "cat food", "dog food", "vet", "veterinary", "পোষা"
            ),
            bonusScore = 55
        )
    )

    private val stripCategoryPunctuationRegex = Regex("[।.,!?:;\\-–—()\\[\\]{}\"'/\\\\|]+")

    private fun normalizeCategoryText(raw: String): String =
        ReceiptVoucherMatcher.toAsciiDigits(raw)
            .lowercase(Locale.US)
            .replace(stripCategoryPunctuationRegex, " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun scoreCustomCategoryMatch(lower: String, item: ManagedCategoryItem): Int {
        val normalizedInput = normalizeCategoryText(lower)
        val candidates = buildList {
            if (item.en.isNotBlank()) add(item.en)
            if (item.bn.isNotBlank()) add(item.bn)
            item.subcategories.forEach { sub ->
                if (sub.en.isNotBlank()) add(sub.en)
                if (sub.bn.isNotBlank()) add(sub.bn)
            }
        }
            .map { normalizeCategoryText(it) }
            .filter { it.length >= 2 }
            .distinct()

        if (candidates.isEmpty()) return 0

        // 1. Exact/phrase match against punctuation-normalized label or subcategory
        if (candidates.any { candidate -> matchesKeyword(lower, candidate) || matchesKeyword(normalizedInput, candidate) }) {
            return 120
        }

        // 2. Bilingual semantic concept match (e.g., "10% Govt Ded" -> custom category "সরকারি কর্তন।")
        var bestConceptScore = 0
        for (concept in semanticCustomConcepts) {
            val categoryHitCount = concept.categoryLabelHints.count { hint ->
                candidates.any { cand -> matchesKeyword(cand, hint) }
            }
            if (categoryHitCount > 0) {
                val narrationHitCount = concept.receiptNarrationHints.count { hint ->
                    matchesKeyword(lower, hint) || matchesKeyword(normalizedInput, hint)
                }
                if (narrationHitCount > 0) {
                    val score = concept.bonusScore + (categoryHitCount * 10) + (narrationHitCount * 8)
                    if (score > bestConceptScore) {
                        bestConceptScore = score
                    }
                }
            }
        }
        if (bestConceptScore > 0) return bestConceptScore

        // 3. Multi-word token match when all significant words of a custom category appear in the text
        for (candidate in candidates) {
            val words = candidate.split(" ").filter { it.length >= 3 }
            if (words.size >= 2 && words.all { w -> matchesKeyword(normalizedInput, w) }) {
                return 90
            }
        }

        return 0
    }

    private val percentTokenRegex = Regex("""\d+(?:\.\d+)?%""")

    /**
     * Finds the best matching [SubcategoryOption] on [category] for [rawText], supporting exact
     * Bengali/English labels, Bangla-to-ASCII numeric/percentage normalization (e.g. "10%" <-> "১০%"),
     * and bilingual semantic concepts (e.g. "10% Govt Ded" -> "১০% সরকারি কর্তন").
     */
    fun findBestSubcategory(rawText: String, category: ManagedCategoryItem): SubcategoryOption? {
        if (category.subcategories.isEmpty()) return null
        val lower = ReceiptVoucherMatcher.toAsciiDigits(rawText).lowercase(Locale.US).trim()
        if (lower.isBlank()) return null
        val normalizedInput = normalizeCategoryText(lower)
        val inputPercents = percentTokenRegex.findAll(lower).map { it.value }.toSet()

        var bestOption: SubcategoryOption? = null
        var bestScore = 0

        for (sub in category.subcategories) {
            val candidates = listOf(sub.en, sub.bn, sub.key)
                .map { normalizeCategoryText(it) }
                .filter { it.length >= 2 }
                .distinct()
            if (candidates.isEmpty()) continue

            var score = 0
            // 1. Direct exact / phrase match
            if (candidates.any { cand -> matchesKeyword(lower, cand) || matchesKeyword(normalizedInput, cand) }) {
                score = maxOf(score, 120)
            }

            // 2. Bilingual semantic concept match on subcategory text
            for (concept in semanticCustomConcepts) {
                val subHintHits = concept.categoryLabelHints.count { hint ->
                    candidates.any { cand -> matchesKeyword(cand, hint) }
                }
                if (subHintHits > 0) {
                    val inputHintHits = concept.receiptNarrationHints.count { hint ->
                        matchesKeyword(lower, hint) || matchesKeyword(normalizedInput, hint)
                    }
                    if (inputHintHits > 0) {
                        score = maxOf(score, concept.bonusScore + (subHintHits * 8) + (inputHintHits * 8))
                    }
                }
            }

            // 3. Percentage / numeric rate match bonus (e.g. "10%" in "10% Govt Ded" <-> "১০%" in "১০% সরকারি কর্তন")
            val subLower = ReceiptVoucherMatcher.toAsciiDigits("${sub.en} ${sub.bn}").lowercase(Locale.US)
            val subPercents = percentTokenRegex.findAll(subLower).map { it.value }.toSet()
            if (inputPercents.isNotEmpty() && subPercents.any { it in inputPercents }) {
                score += 45
            }

            // 4. Token overlap fallback
            if (score == 0) {
                for (cand in candidates) {
                    val words = cand.split(" ").filter { it.length >= 2 }
                    val hitCount = words.count { w -> matchesKeyword(normalizedInput, w) }
                    if (hitCount > 0 && (hitCount == words.size || hitCount >= 2)) {
                        score = maxOf(score, 50 + (hitCount * 12))
                    }
                }
            }

            if (score > bestScore) {
                bestScore = score
                bestOption = sub
            }
        }
        return bestOption
    }

    private fun matchesCustomCategory(lower: String, item: ManagedCategoryItem): Boolean =
        scoreCustomCategoryMatch(lower, item) > 0

    private fun fallbackLegacy(type: TransactionType): ExpenseCategory = when (type) {
        TransactionType.INCOME -> ExpenseCategory.SALARY_INCOME
        TransactionType.TRANSFER -> ExpenseCategory.TRANSFER
        TransactionType.EXPENSE -> ExpenseCategory.OTHER
    }

    internal fun matchesKeyword(text: String, token: String): Boolean {
        if (token.isBlank()) return false
        val isPureAscii = token.all { it.code < 128 }
        return if (isPureAscii) {
            Regex("(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])").containsMatchIn(text)
        } else {
            text.contains(token)
        }
    }
}
