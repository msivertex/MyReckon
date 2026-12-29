package com.example.data.model

import com.example.data.local.LoanEntity
import com.example.data.local.TransactionEntity
import com.example.localization.AppLanguage
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Structured installment plan metadata stored compactly inside [LoanEntity.note]
 * so it remains 100% compatible with existing Room schema, deployed Firestore rules,
 * JSON/Drive backups, and multi-currency loan summaries without duplicating records.
 */
data class LoanInstallmentPlan(
    val amountReceived: Double,
    val totalPayable: Double,
    val monthlyInstallment: Double,
    val totalInstallments: Int,
    val remainingInstallments: Int,
    val partialPaidTowardCurrent: Double = 0.0,
    val receivingWalletId: Long? = null,
    val directToSeller: Boolean = false,
    val loanSubcategoryKey: String = "bank_loan",
    val expenseSubcategoryKey: String = "other"
) {
    val paidInstallments: Int
        get() = (totalInstallments - remainingInstallments).coerceIn(0, totalInstallments)

    fun nextSuggestedPayment(remainingAmount: Double): Double {
        if (remainingAmount <= 0.005) return 0.0
        val currentCycleRemaining = (monthlyInstallment - partialPaidTowardCurrent)
            .takeIf { it > 0.005 }
            ?: monthlyInstallment
        return currentCycleRemaining.coerceAtMost(remainingAmount)
    }
}

data class InstallmentPaymentApplication(
    val updatedLoan: LoanEntity,
    val updatedPlan: LoanInstallmentPlan,
    val appliedAmountLoanCurrency: Double,
    val installmentsCleared: Int,
    val previousDueDateMillis: Long?,
    val previousPartialPaid: Double,
    val isCompleted: Boolean
)

data class InstallmentPaymentTxRef(
    val loanId: Long,
    val appliedAmountLoanCurrency: Double,
    val installmentsCleared: Int,
    val previousDueDateMillis: Long?,
    val previousPartialPaid: Double
)

object LoanInstallmentPlanCodec {

    const val EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID = "exp_loan_installments"

    private val planTagRegex = Regex("""\s*\[loan_plan:([^\]]+)]""")
    private val disbursementTagRegex = Regex("""\s*\[loan_plan_disb:([0-9]+)]""")
    private val installmentPaymentTagRegex = Regex("""\s*\[inst_pay:([^\]]+)]""")

    fun isInstallmentPlan(loan: LoanEntity): Boolean = parse(loan.note) != null

    fun parse(note: String): LoanInstallmentPlan? {
        val raw = planTagRegex.find(note)?.groupValues?.getOrNull(1)?.trim() ?: return null
        val fields = raw.split("|").mapNotNull { token ->
            val idx = token.indexOf('=')
            if (idx <= 0) null
            else token.substring(0, idx).trim() to token.substring(idx + 1).trim()
        }.toMap()

        val totalPayable = fields["tp"]?.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() } ?: return null
        val amountReceived = fields["ar"]?.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() } ?: totalPayable
        val totalInst = fields["ti"]?.toIntOrNull()?.coerceAtLeast(1) ?: return null
        val remainingInst = fields["ri"]?.toIntOrNull()?.coerceIn(0, totalInst) ?: totalInst
        val monthly = fields["mi"]?.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
            ?: (totalPayable / totalInst.toDouble())
        val partial = fields["pp"]?.toDoubleOrNull()?.takeIf { it >= 0.0 && it.isFinite() } ?: 0.0
        val walletId = fields["w"]?.toLongOrNull()?.takeIf { it > 0L }
        val direct = fields["ds"] == "1"
        val loanSub = fields["ls"]?.takeIf { it.isNotBlank() } ?: "bank_loan"
        val expSub = fields["es"]?.takeIf { it.isNotBlank() } ?: defaultExpenseSubcategoryKeyForLoanSub(loanSub)

        return LoanInstallmentPlan(
            amountReceived = amountReceived,
            totalPayable = totalPayable,
            monthlyInstallment = monthly,
            totalInstallments = totalInst,
            remainingInstallments = remainingInst,
            partialPaidTowardCurrent = partial,
            receivingWalletId = if (direct) null else walletId,
            directToSeller = direct,
            loanSubcategoryKey = loanSub,
            expenseSubcategoryKey = expSub
        )
    }

    fun encode(userNote: String, plan: LoanInstallmentPlan): String {
        val clean = stripPlanTag(userNote)
        val payload = buildString {
            append("[loan_plan:v1")
            append("|ar=").append(fmtNum(plan.amountReceived))
            append("|tp=").append(fmtNum(plan.totalPayable))
            append("|mi=").append(fmtNum(plan.monthlyInstallment))
            append("|ti=").append(plan.totalInstallments.coerceAtLeast(1))
            append("|ri=").append(plan.remainingInstallments.coerceIn(0, plan.totalInstallments.coerceAtLeast(1)))
            if (plan.partialPaidTowardCurrent > 0.0005) {
                append("|pp=").append(fmtNum(plan.partialPaidTowardCurrent))
            }
            if (!plan.directToSeller && plan.receivingWalletId != null && plan.receivingWalletId > 0L) {
                append("|w=").append(plan.receivingWalletId)
            }
            append("|ds=").append(if (plan.directToSeller) "1" else "0")
            append("|ls=").append(sanitizeKey(plan.loanSubcategoryKey, "bank_loan"))
            append("|es=").append(sanitizeKey(plan.expenseSubcategoryKey, "other"))
            append("]")
        }
        return if (clean.isNotBlank()) "$clean $payload" else payload
    }

    fun stripPlanTag(note: String): String =
        note.replace(planTagRegex, "").trim()

    fun encodeDisbursementTag(note: String, loanId: Long): String {
        val clean = stripDisbursementTag(note)
        val tag = "[loan_plan_disb:$loanId]"
        return if (clean.isNotBlank()) "$clean $tag" else tag
    }

    fun parseDisbursementLoanId(note: String): Long? =
        disbursementTagRegex.find(note)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }

    fun isLoanDisbursementTx(tx: TransactionEntity): Boolean =
        tx.type == TransactionType.TRANSFER &&
            tx.toAccountId == null &&
            parseDisbursementLoanId(tx.note) != null

    fun stripDisbursementTag(note: String): String =
        note.replace(disbursementTagRegex, "").trim()

    fun encodeInstallmentPaymentRef(note: String, ref: InstallmentPaymentTxRef): String {
        val clean = stripInstallmentPaymentTag(note)
        val tag = buildString {
            append("[inst_pay:l=").append(ref.loanId)
            append("|a=").append(fmtNum(ref.appliedAmountLoanCurrency))
            append("|c=").append(ref.installmentsCleared.coerceAtLeast(0))
            if (ref.previousDueDateMillis != null && ref.previousDueDateMillis > 0L) {
                append("|pd=").append(ref.previousDueDateMillis)
            }
            if (ref.previousPartialPaid > 0.0005) {
                append("|pp=").append(fmtNum(ref.previousPartialPaid))
            }
            append("]")
        }
        return if (clean.isNotBlank()) "$clean $tag" else tag
    }

    fun parseInstallmentPaymentRef(note: String): InstallmentPaymentTxRef? {
        val raw = installmentPaymentTagRegex.find(note)?.groupValues?.getOrNull(1)?.trim() ?: return null
        val fields = raw.split("|").mapNotNull { token ->
            val idx = token.indexOf('=')
            if (idx <= 0) null
            else token.substring(0, idx).trim() to token.substring(idx + 1).trim()
        }.toMap()

        val loanId = fields["l"]?.toLongOrNull()?.takeIf { it > 0L } ?: return null
        val amt = fields["a"]?.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() } ?: return null
        val cleared = fields["c"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val prevDue = fields["pd"]?.toLongOrNull()?.takeIf { it > 0L }
        val prevPartial = fields["pp"]?.toDoubleOrNull()?.takeIf { it >= 0.0 && it.isFinite() } ?: 0.0
        return InstallmentPaymentTxRef(
            loanId = loanId,
            appliedAmountLoanCurrency = amt,
            installmentsCleared = cleared,
            previousDueDateMillis = prevDue,
            previousPartialPaid = prevPartial
        )
    }

    fun stripInstallmentPaymentTag(note: String): String =
        note.replace(installmentPaymentTagRegex, "").trim()

    fun stripAllTags(note: String): String =
        note.replace(planTagRegex, "")
            .replace(disbursementTagRegex, "")
            .replace(installmentPaymentTagRegex, "")
            .trim()

    /**
     * Applies an installment payment in the loan's currency to [loan].
     *
     * Rules:
     * - Caps applied payment at [LoanEntity.remainingAmount] so remaining balance never goes negative.
     * - Partial payment (< monthly installment): increases paidAmount and accumulates partial progress
     *   without prematurely decrementing remainingInstallments or advancing due date.
     * - Full / multi-installment overpayment: decrements remainingInstallments by full installments
     *   cleared, carries partial remainder, and advances dueDateMillis by that many calendar months.
     * - Final payment (remaining <= 0.005): marks paidAmount = totalAmount, remainingInstallments = 0,
     *   partialPaidTowardCurrent = 0, and completes the plan.
     */
    fun applyInstallmentPayment(
        loan: LoanEntity,
        paymentAmountLoanCurrency: Double
    ): InstallmentPaymentApplication? {
        val plan = parse(loan.note) ?: return null
        if (!paymentAmountLoanCurrency.isFinite() || paymentAmountLoanCurrency <= 0.0) return null
        val remainingBefore = loan.remainingAmount
        if (remainingBefore <= 0.001) return null

        val decimals = AppCurrency.fromCode(loan.currencyCode).decimalPlaces.coerceIn(2, 3)
        val applied = roundDecimals(paymentAmountLoanCurrency.coerceAtMost(remainingBefore), decimals)
        if (applied <= 0.0) return null

        val newPaidRaw = roundDecimals(loan.paidAmount + applied, decimals)
        val isFinal = (loan.totalAmount - newPaidRaw) <= 0.005
        val newPaid = if (isFinal) loan.totalAmount else newPaidRaw.coerceAtMost(loan.totalAmount)
        val newRemaining = (loan.totalAmount - newPaid).coerceAtLeast(0.0)

        val prevDue = loan.dueDateMillis
        val prevPartial = plan.partialPaidTowardCurrent

        val cleared: Int
        val nextPartial: Double
        val nextRemainingInstallments: Int
        val nextDueMillis: Long?

        if (isFinal) {
            cleared = plan.remainingInstallments
            nextPartial = 0.0
            nextRemainingInstallments = 0
            nextDueMillis = prevDue
        } else {
            val combinedForCycle = prevPartial + applied
            val safeMonthly = plan.monthlyInstallment.takeIf { it > 0.005 }
                ?: (loan.totalAmount / plan.totalInstallments.coerceAtLeast(1).toDouble())
            val fullCyclesCleared = if (combinedForCycle + 0.005 >= safeMonthly) {
                floor((combinedForCycle + 0.005) / safeMonthly).toInt()
            } else {
                0
            }
            // Keep at least 1 remaining installment while remaining payable > 0.005
            cleared = fullCyclesCleared.coerceAtMost((plan.remainingInstallments - 1).coerceAtLeast(0))
            nextRemainingInstallments = (plan.remainingInstallments - cleared).coerceAtLeast(1)
            val leftover = roundDecimals((combinedForCycle - cleared * safeMonthly).coerceAtLeast(0.0), decimals)
            nextPartial = if (leftover <= 0.005) 0.0 else leftover
            nextDueMillis = if (prevDue != null && cleared > 0) {
                advanceMonths(prevDue, cleared)
            } else {
                prevDue
            }
        }

        val updatedPlan = plan.copy(
            totalPayable = loan.totalAmount,
            remainingInstallments = nextRemainingInstallments,
            partialPaidTowardCurrent = nextPartial
        )
        val updatedLoan = loan.copy(
            paidAmount = newPaid,
            dueDateMillis = nextDueMillis,
            note = encode(loan.note, updatedPlan)
        )

        return InstallmentPaymentApplication(
            updatedLoan = updatedLoan,
            updatedPlan = updatedPlan,
            appliedAmountLoanCurrency = applied,
            installmentsCleared = cleared,
            previousDueDateMillis = prevDue,
            previousPartialPaid = prevPartial,
            isCompleted = isFinal
        )
    }

    /**
     * Exact reversal of an installment payment on delete / undo / edit.
     */
    fun reverseInstallmentPayment(
        loan: LoanEntity,
        ref: InstallmentPaymentTxRef
    ): LoanEntity? {
        val plan = parse(loan.note) ?: return null
        val decimals = AppCurrency.fromCode(loan.currencyCode).decimalPlaces.coerceIn(2, 3)
        val restoredPaid = roundDecimals((loan.paidAmount - ref.appliedAmountLoanCurrency).coerceAtLeast(0.0), decimals)
        val restoredRemainingInstallments = (plan.remainingInstallments + ref.installmentsCleared)
            .coerceIn(if (loan.totalAmount - restoredPaid > 0.005) 1 else 0, plan.totalInstallments)
        val restoredDue = ref.previousDueDateMillis ?: loan.dueDateMillis
        val restoredPartial = if (restoredPaid <= 0.005) 0.0 else ref.previousPartialPaid
        val restoredPlan = plan.copy(
            remainingInstallments = restoredRemainingInstallments,
            partialPaidTowardCurrent = restoredPartial
        )
        return loan.copy(
            paidAmount = restoredPaid,
            dueDateMillis = restoredDue,
            note = encode(loan.note, restoredPlan)
        )
    }

    fun advanceMonths(timestampMillis: Long, months: Int): Long {
        if (months == 0) return timestampMillis
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestampMillis
            add(Calendar.MONTH, months)
        }
        return cal.timeInMillis
    }

    fun defaultExpenseSubcategoryKeyForLoanSub(loanSubcategoryKey: String): String {
        val norm = loanSubcategoryKey.trim().lowercase(Locale.ROOT)
        return when {
            norm.contains("business") -> "business_loan"
            norm.contains("cooperative") -> "cooperative_loan"
            norm.contains("credit_card") || norm.contains("credit") -> "credit_card_loan"
            norm.contains("car") -> "car"
            norm.contains("house") || norm.contains("home") -> "house"
            norm.contains("land") -> "land"
            norm.contains("product") -> "product"
            else -> "other"
        }
    }

    private fun normalizeSubKey(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("""[^a-z0-9]+"""), "_").trim('_')

    fun resolveExpenseSubcategoryLabel(
        expenseSubcategoryKey: String,
        language: AppLanguage
    ): String {
        val normTarget = normalizeSubKey(expenseSubcategoryKey)
        val cat = BuiltInCategoriesCatalog.defaultsFor(TransactionType.EXPENSE)
            .firstOrNull { it.id == EXPENSE_LOAN_INSTALLMENTS_CATEGORY_ID }
        val opt = cat?.subcategories?.firstOrNull {
            it.key.equals(expenseSubcategoryKey, ignoreCase = true) ||
                normalizeSubKey(it.key) == normTarget ||
                normalizeSubKey(it.en) == normTarget
        }
        return opt?.label(language) ?: if (language.isBangla) "ঋণ ও কিস্তি" else "Loan & Installments"
    }

    fun resolveLoanSourceSubcategoryLabel(
        loanSubcategoryKey: String,
        language: AppLanguage
    ): String {
        val normTarget = normalizeSubKey(loanSubcategoryKey)
        val cat = BuiltInCategoriesCatalog.defaultsFor(TransactionType.TRANSFER)
            .firstOrNull { it.id == LoanCategoryCodec.LOAN_RECEIVED_TRANSFER_CATEGORY_ID }
        val opt = cat?.subcategories?.firstOrNull {
            it.key.equals(loanSubcategoryKey, ignoreCase = true) ||
                normalizeSubKey(it.key) == normTarget ||
                normalizeSubKey(it.en) == normTarget
        }
        return opt?.label(language) ?: if (language.isBangla) "ঋণ গ্রহণ" else "Loan Received"
    }

    private fun fmtNum(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = round(value * 1000.0) / 1000.0
        val whole = rounded.toLong()
        return if (abs(rounded - whole.toDouble()) < 0.0005) {
            whole.toString()
        } else {
            String.format(Locale.US, "%.3f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    private fun sanitizeKey(raw: String, fallback: String): String {
        val clean = raw.trim().replace(Regex("""[^a-zA-Z0-9_.-]"""), "_")
        return clean.takeIf { it.isNotBlank() }?.take(40) ?: fallback
    }

    private fun roundDecimals(value: Double, decimals: Int): Double {
        val factor = when (decimals) {
            0 -> 1.0
            1 -> 10.0
            2 -> 100.0
            else -> 1000.0
        }
        return round(value * factor) / factor
    }
}
