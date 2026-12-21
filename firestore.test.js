const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "gen-lang-client-0066829062";
const DATABASE_ID = "ai-studio-android-amarhisa-49fa6844-e1d0-4f66-a917-6042d5964bc7";
const ALICE = "user_alice_123";
const BOB = "user_bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: emulatorHost,
      port: emulatorPort,
      rules: fs.readFileSync("./firestore.rules", "utf8"),
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function dbFor(uid) {
  const ctx = uid ? testEnv.authenticatedContext(uid) : testEnv.unauthenticatedContext();
  return ctx.firestore(DATABASE_ID);
}

function nowDate() {
  return new Date(Date.now() - 1000);
}

function validProfile(uid, ts = nowDate()) {
  return {
    userId: uid,
    displayName: "MD Shariful Islam",
    userCountryCode: "BD",
    mainCurrencyCode: "BDT",
    secondaryCurrencyCode: "KWD",
    monthlyBudget: 45000,
    monthlyBudgetsByCurrency: { BDT: 45000, KWD: 250.5, USD: 1200 },
    accountOrder: [3, 1, 2],
    categoryOrderExpense: ["custom_exp_govt_ded", "exp_health", "exp_food_dining"],
    categoryOrderIncome: ["inc_business", "inc_salary"],
    categoryOrderTransfer: ["trf_bank", "trf_mfs"],
    categorySortMode: "CUSTOM",
    deletedCategoryIds: ["exp_travel"],
    homeSectionOrder: ["SUMMARY", "WALLETS", "BUDGET"],
    hiddenHomeSections: ["FINANCIAL_HEALTH"],
    homeLayoutStyle: "WALLET_STACK",
    languageCode: "bn",
    themeMode: "DARK",
    colourTheme: "CUSTOM",
    customThemeColorArgb: 4287837951,
    customAvatarId: "preset:emerald_crown",
    hideBalances: true,
    enableSubcategories: true,
    autoOpenKeypad: true,
    defaultAccountId: 3,
    startOfWeek: "SATURDAY",
    hapticFeedbackEnabled: true,
    notifBudgetAlerts: true,
    notifCreditAlerts: true,
    notifLoanReminders: true,
    notifDailyReminderEnabled: true,
    notifDailyReminderHour: 21,
    notifDailyReminderMinute: 0,
    voiceAlertEnabled: true,
    voiceAlertHonorific: "SIR",
    notifLoanDayBeforeEnabled: true,
    notifLoanReminderHour: 10,
    notifLoanReminderMinute: 0,
    notifHighSpendAlertEnabled: true,
    notifDailySpendLimit: 5000,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validManagedCategory(uid, ts = nowDate()) {
  return {
    userId: uid,
    categoryId: "custom_exp_govt_ded",
    type: "EXPENSE",
    en: "Govt Deduction",
    bn: "সরকারি কর্তন।",
    colorArgb: 4294198070,
    iconKey: "receipt",
    builtIn: false,
    active: true,
    legacyCategory: "OTHER",
    sortOrder: 0,
    subcategories: [
      { key: "tax_10", en: "10% Govt Ded", bn: "১০% সরকারি কর্তন" },
    ],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAccount(uid, ts = nowDate()) {
  return {
    userId: uid,
    localId: 1,
    name: "Trust Bank Salary",
    type: "DEBIT_BANK",
    balance: 52000.5,
    creditLimit: 0,
    bankOrProvider: "Trust Bank",
    accountSubtype: "Savings",
    cardNetwork: "Visa",
    accountNumberLast4: "4321",
    colorArgb: 4278355143,
    cardPattern: "islamic_geo",
    currencyCode: "BDT",
    multiCurrency: true,
    secondaryCurrencyCode: "USD",
    secondaryBalance: 250.0,
    secondaryCreditLimit: 1000.0,
    sortOrder: 1,
    localCreatedAtMillis: 1763800000000,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTransaction(uid, includeTransferTo = false, ts = nowDate()) {
  const payload = {
    userId: uid,
    localId: 101,
    title: "Weekly Bazaar",
    amount: 1500.0,
    type: includeTransferTo ? "TRANSFER" : "EXPENSE",
    category: includeTransferTo ? "TRANSFER" : "GROCERIES",
    subcategory: "Market",
    accountLocalId: 1,
    note: "Parsed via Voice Entry",
    currencyCode: "BDT",
    timestampMillis: 1763800001000,
    createdAt: ts,
    updatedAt: ts,
  };
  if (includeTransferTo) {
    payload.toAccountLocalId = 2;
  }
  return payload;
}

function validGoal(uid, ts = nowDate()) {
  return {
    userId: uid,
    localId: 10,
    name: "Emergency Fund",
    targetAmount: 100000,
    savedAmount: 25000,
    dueDateMillis: 1795000000000,
    colorArgb: 4279286657,
    currencyCode: "KWD",
    localCreatedAtMillis: 1763800000000,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLoan(uid, ts = nowDate()) {
  return {
    userId: uid,
    localId: 20,
    personName: "Rahim",
    loanType: "OWED_TO_ME",
    totalAmount: 10000,
    paidAmount: 2000,
    note: "Short-term loan",
    dueDateMillis: 1795000000000,
    currencyCode: "BDT",
    localCreatedAtMillis: 1763800000000,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBudget(uid, ts = nowDate()) {
  return {
    userId: uid,
    categoryName: "custom_exp_govt_ded::KWD",
    limitAmount: 150,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("denies all unauthenticated reads and writes across all collections", async () => {
  const anonDb = dbFor(null);
  await assertFails(anonDb.collection("users").doc(ALICE).get());
  await assertFails(anonDb.collection("users").doc(ALICE).set(validProfile(ALICE)));
  await assertFails(anonDb.collection("users").doc(ALICE).collection("categories").get());
  await assertFails(anonDb.collection("users").doc(ALICE).collection("categories").doc("cat_custom_exp_govt_ded").set(validManagedCategory(ALICE)));
  await assertFails(anonDb.collection("users").doc(ALICE).collection("accounts").get());
  await assertFails(anonDb.collection("users").doc(ALICE).collection("accounts").doc("acc_1").set(validAccount(ALICE)));
  await assertFails(anonDb.collection("users").doc(ALICE).collection("transactions").get());
  await assertFails(anonDb.collection("users").doc(ALICE).collection("transactions").doc("tx_101").set(validTransaction(ALICE)));
  await assertFails(anonDb.collection("users").doc(ALICE).collection("goals").get());
  await assertFails(anonDb.collection("users").doc(ALICE).collection("loans").get());
  await assertFails(anonDb.collection("users").doc(ALICE).collection("budgets").get());
});

test("enforces strict cross-user isolation across profile, categories, accounts, and transactions", async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(validProfile(ALICE)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("categories").doc("cat_custom_exp_govt_ded").set(validManagedCategory(ALICE)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("accounts").doc("acc_1").set(validAccount(ALICE)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("transactions").doc("tx_101").set(validTransaction(ALICE)));

  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("categories").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("categories").doc("cat_custom_exp_govt_ded").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("categories").doc("cat_custom_exp_govt_ded").update({ sortOrder: 5, updatedAt: nowDate() }));
  await assertFails(bobDb.collection("users").doc(ALICE).collection("accounts").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("accounts").doc("acc_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("accounts").doc("acc_2").set(validAccount(BOB)));
  await assertFails(bobDb.collection("users").doc(ALICE).collection("accounts").doc("acc_1").update({ balance: 0, updatedAt: nowDate() }));
  await assertFails(bobDb.collection("users").doc(ALICE).collection("accounts").doc("acc_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("transactions").get());
});

test("allows owner CRUD & partial updates across profile customizations, categories, accounts, transactions, goals, loans, and budgets", async () => {
  const aliceDb = dbFor(ALICE);

  // Profile with multi-currency budgets & custom ordering
  const profileRef = aliceDb.collection("users").doc(ALICE);
  await assertSucceeds(profileRef.set(validProfile(ALICE)));
  await assertSucceeds(profileRef.get());
  await assertSucceeds(profileRef.update({
    displayName: "Shariful Updated",
    monthlyBudgetsByCurrency: { BDT: 50000, KWD: 300, USD: 1500 },
    categoryOrderExpense: ["exp_health", "custom_exp_govt_ded"],
    accountOrder: [2, 1, 3],
    customThemeColorArgb: 4294198070,
    customAvatarId: "preset:royal_gold",
    hideBalances: false,
    updatedAt: nowDate(),
  }));

  // Managed categories with sub-categories and explicit sortOrder
  const catRef = aliceDb.collection("users").doc(ALICE).collection("categories").doc("cat_custom_exp_govt_ded");
  await assertSucceeds(catRef.set(validManagedCategory(ALICE)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("categories").get());
  await assertSucceeds(catRef.update({
    sortOrder: 2,
    subcategories: [
      { key: "tax_10", en: "10% Govt Ded", bn: "১০% সরকারি কর্তন" },
      { key: "levy", en: "Levy", bn: "শুল্ক" },
    ],
    updatedAt: nowDate(),
  }));
  await assertSucceeds(catRef.delete());

  // Accounts / Cards (including sortOrder & INVESTMENT)
  const accRef = aliceDb.collection("users").doc(ALICE).collection("accounts").doc("acc_1");
  await assertSucceeds(accRef.set(validAccount(ALICE)));
  const invAccRef = aliceDb.collection("users").doc(ALICE).collection("accounts").doc("acc_2");
  await assertSucceeds(invAccRef.set({
    ...validAccount(ALICE),
    localId: 2,
    name: "Rahman E-Commerce",
    type: "INVESTMENT",
    balance: 250000,
    bankOrProvider: "E-Commerce / Online Shop",
    accountSubtype: "Partner 50%",
    cardNetwork: "",
    accountNumberLast4: "",
    sortOrder: 0,
  }));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("accounts").get());
  await assertSucceeds(accRef.update({
    balance: 48500.5,
    cardPattern: "ocean_wave",
    type: "PREPAID_CARD",
    multiCurrency: true,
    secondaryCurrencyCode: "USD",
    secondaryBalance: 400.0,
    secondaryCreditLimit: 0.0,
    sortOrder: 2,
    updatedAt: nowDate(),
  }));
  await assertSucceeds(invAccRef.update({ balance: 300000, updatedAt: nowDate() }));
  await assertSucceeds(invAccRef.delete());

  // Transactions
  const txRef = aliceDb.collection("users").doc(ALICE).collection("transactions").doc("tx_101");
  await assertSucceeds(txRef.set(validTransaction(ALICE, false)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("transactions").doc("tx_102").set(validTransaction(ALICE, true)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("transactions").get());
  await assertSucceeds(txRef.update({ amount: 1650.0, updatedAt: nowDate() }));
  await assertSucceeds(txRef.delete());

  // Goals (with currencyCode)
  const goalRef = aliceDb.collection("users").doc(ALICE).collection("goals").doc("goal_10");
  await assertSucceeds(goalRef.set(validGoal(ALICE)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("goals").get());
  await assertSucceeds(goalRef.update({ savedAmount: 35000, currencyCode: "USD", updatedAt: nowDate() }));
  await assertSucceeds(goalRef.delete());

  // Loans
  const loanRef = aliceDb.collection("users").doc(ALICE).collection("loans").doc("loan_20");
  await assertSucceeds(loanRef.set(validLoan(ALICE)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("loans").get());
  await assertSucceeds(loanRef.update({ paidAmount: 5000, updatedAt: nowDate() }));
  await assertSucceeds(loanRef.delete());

  // Budgets (including custom category + currency key)
  const budgetRef = aliceDb.collection("users").doc(ALICE).collection("budgets").doc("budget_custom_exp_govt_ded__KWD");
  await assertSucceeds(budgetRef.set(validBudget(ALICE)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("budgets").get());
  await assertSucceeds(budgetRef.update({ limitAmount: 200, updatedAt: nowDate() }));
  await assertSucceeds(budgetRef.delete());

  await assertSucceeds(accRef.delete());
});

test("rejects shadow-field injection, immutable createdAt/userId mutation, future timestamps, and invalid category/profile bounds", async () => {
  const aliceDb = dbFor(ALICE);
  const accRef = aliceDb.collection("users").doc(ALICE).collection("accounts").doc("acc_1");
  const catRef = aliceDb.collection("users").doc(ALICE).collection("categories").doc("cat_bad");

  // Shadow field injection
  await assertFails(accRef.set({ ...validAccount(ALICE), isAdmin: true }));
  await assertFails(accRef.set({ ...validAccount(ALICE), id: "acc_1" }));
  await assertFails(catRef.set({ ...validManagedCategory(ALICE), isAdmin: true }));

  // Invalid sortMode / negative sortOrder
  await assertFails(aliceDb.collection("users").doc(ALICE).set({
    ...validProfile(ALICE),
    categorySortMode: "RANDOM_INVALID",
  }));
  await assertFails(catRef.set({
    ...validManagedCategory(ALICE),
    sortOrder: -1,
  }));

  // Oversized string
  await assertFails(accRef.set({ ...validAccount(ALICE), name: "X".repeat(121) }));

  // Future timestamp spoofing
  const futureTs = new Date(Date.now() + 3600_000);
  await assertFails(accRef.set({ ...validAccount(ALICE), createdAt: futureTs }));

  // Invalid zero/negative transaction amount
  await assertFails(aliceDb.collection("users").doc(ALICE).collection("transactions").doc("tx_bad").set({
    ...validTransaction(ALICE),
    amount: 0,
  }));

  // Valid create, then immutable createdAt / userId update rejection
  await assertSucceeds(accRef.set(validAccount(ALICE)));
  await assertFails(accRef.update({ createdAt: new Date(1700000000000), updatedAt: nowDate() }));
  await assertFails(accRef.update({ userId: BOB, updatedAt: nowDate() }));
});

test("supports recurring bills, newer notification toggles, custom label translations, compressed custom avatar, and rejects app-lock PIN/security fields", async () => {
  const aliceDb = dbFor(ALICE);
  const profileRef = aliceDb.collection("users").doc(ALICE);

  // Legacy profile without the new optional fields still succeeds
  await assertSucceeds(profileRef.set(validProfile(ALICE)));

  // Upgrading profile with recurring bills, 10 newer notification toggles, custom label translations, and bounded base64 avatar succeeds
  await assertSucceeds(profileRef.update({
    notifAppUpdateEnabled: false,
    notifRecurringBillEnabled: true,
    notifCategoryBudgetEnabled: false,
    notifSyncProblemEnabled: true,
    notifUnusualSpendEnabled: false,
    notifLowWalletBalanceEnabled: true,
    notifLowWalletBalanceThreshold: 2500.5,
    notifSavingsGoalEnabled: false,
    notifPeriodicSummaryEnabled: true,
    notifBackupEnabled: false,
    recurringBills: [
      {
        id: "bill_internet",
        name: "Home Fiber Internet",
        amount: 1200,
        currencyCode: "BDT",
        nextDueDateMillis: 1798000000000,
        cycle: "MONTHLY",
        isActive: true,
      },
    ],
    customLabelTranslationsJson: JSON.stringify({
      t: { "office lunch": { en: "Office Lunch", bn: "অফিস লাঞ্চ" } },
      nt: ["custom shop"],
    }),
    customAvatarId: "",
    customAvatarImageBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aF9sAAAAASUVORK5CYII=",
    updatedAt: nowDate(),
  }));

  // Negative threshold or oversized avatar/translations rejected
  await assertFails(profileRef.update({
    notifLowWalletBalanceThreshold: -50,
    updatedAt: nowDate(),
  }));
  await assertFails(profileRef.update({
    customAvatarImageBase64: "A".repeat(200001),
    updatedAt: nowDate(),
  }));
  await assertFails(profileRef.update({
    customLabelTranslationsJson: "A".repeat(120001),
    updatedAt: nowDate(),
  }));
  await assertFails(profileRef.update({
    recurringBills: Array.from({ length: 61 }, (_, i) => ({ id: `b_${i}` })),
    updatedAt: nowDate(),
  }));

  // App-lock PIN / security fields MUST NEVER be allowed in Firestore
  await assertFails(profileRef.update({
    appLockEnabled: true,
    updatedAt: nowDate(),
  }));
  await assertFails(profileRef.update({
    appLockPin: "1234",
    updatedAt: nowDate(),
  }));
  await assertFails(profileRef.update({
    appLockCredentialHash: "hashed_secret",
    updatedAt: nowDate(),
  }));
  await assertFails(profileRef.update({
    biometricUnlockEnabled: true,
    updatedAt: nowDate(),
  }));
});

