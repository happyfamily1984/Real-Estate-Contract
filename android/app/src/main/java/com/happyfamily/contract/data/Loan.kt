package com.happyfamily.contract.data

import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/**
 * 대출 한 건. 사용자가 직접 입력한다 (AI 분석 없음).
 * Firestore: users/{uid}/loans/{id}
 */
data class Loan(
    val id: String = "",
    /** 대출기관(채권자) — 돈을 빌려준 곳. 은행·캐피탈·개인 이름 등 */
    val lender: String = "",
    /** 대출 종류 (주택담보, 전세자금, 신용, 사업자, 개인 등) */
    val kind: String = "",
    /** 현재 대출 잔액(원) */
    val principal: Long = 0,
    /** 연 금리(%) — 예상치 */
    val rate: Double = 0.0,
    /** 직접 입력한 월 이자(원). 0 이면 잔액 × 금리 ÷ 12 로 계산한다. */
    val monthlyInterestManual: Long = 0,
    /** 이자 납부일 (매월 며칠, 1~31). 0 이면 모름 */
    val interestDay: Int = 0,
    /** 상환 예정일(만기) YYYY-MM-DD. 모르면 "" */
    val maturityDate: String = "",
    /** 연결한 부동산 폴더 (없어도 됨) */
    val folderId: String? = null,
    val memo: String = "",
    /** 다 갚은 대출 */
    val repaid: Boolean = false,
    /** 상환 방식: [REPAY_INTEREST] 만기일시(이자만), [REPAY_ANNUITY] 원리금균등, [REPAY_PRINCIPAL] 원금균등 */
    val repayment: String = REPAY_INTEREST,
    /** 직접 입력한 월 납입액(원리금, 원). 0 이면 계산한다. 원리금균등·원금균등에서만 쓴다. */
    val monthlyPaymentManual: Long = 0,
    /** 남은 상환 기간(개월). 0 이면 상환 예정일로 계산한다. */
    val termMonths: Int = 0,
) {
    val isAmortizing: Boolean get() = repayment == REPAY_ANNUITY || repayment == REPAY_PRINCIPAL

    val repaymentLabel: String get() = REPAYMENT_LABELS[repayment] ?: "만기일시"

    /** 남은 납입 횟수(개월). [termMonths] 를 넣었으면 그것, 아니면 상환 예정일까지. 모르면 null */
    fun remainingMonths(today: LocalDate = LocalDate.now()): Int? {
        if (termMonths > 0) return termMonths
        val end = maturity() ?: return null
        if (!end.isAfter(today)) return null
        val months = ChronoUnit.MONTHS.between(today.withDayOfMonth(1), end.withDayOfMonth(1)).toInt()
        return months.coerceAtLeast(1)
    }

    /**
     * 금리를 비워 두었을 때 다른 값으로 거꾸로 계산한 금리(%).
     *  - 만기일시: 월 이자 × 12 ÷ 잔액
     *  - 원리금균등: 월 납입액·잔액·남은 기간으로 풀기
     *  - 원금균등: (월 납입액 − 잔액÷기간) × 12 ÷ 잔액
     */
    val derivedRate: Double? get() {
        if (rate > 0 || principal <= 0) return null
        return when (repayment) {
            REPAY_ANNUITY -> {
                val n = remainingMonths() ?: return null
                if (monthlyPaymentManual <= 0) null else Loans.annuityRate(principal, monthlyPaymentManual, n)
            }
            REPAY_PRINCIPAL -> {
                val n = remainingMonths() ?: return null
                if (monthlyPaymentManual <= 0) return null
                val interest = monthlyPaymentManual - principal.toDouble() / n
                if (interest <= 0) null else interest * 12 / principal * 100
            }
            else -> if (monthlyInterestManual > 0) monthlyInterestManual * 12.0 / principal * 100 else null
        }
    }

    /** 화면·합계에 쓰는 금리: 입력한 금리, 없으면 역산한 금리 */
    val effectiveRate: Double get() = if (rate > 0) rate else derivedRate ?: 0.0

    val rateIsDerived: Boolean get() = rate <= 0 && derivedRate != null

    /** 금리로 계산한 이번 달 이자 (원 단위 반올림) */
    val monthlyInterestAuto: Long get() = (principal * effectiveRate / 100.0 / 12.0).roundToLong()

    /** 이번 달 이자. 만기일시에서 월 이자를 직접 넣었으면 그 값 */
    val monthlyInterest: Long get() =
        if (!isAmortizing && monthlyInterestManual > 0) monthlyInterestManual else monthlyInterestAuto

    val interestIsAuto: Boolean get() = isAmortizing || monthlyInterestManual <= 0

    /** 계산한 월 납입액. 기간을 모르면 null */
    val monthlyPaymentAuto: Long? get() {
        val n = remainingMonths() ?: return null
        return when (repayment) {
            REPAY_ANNUITY -> Loans.annuityPayment(principal, effectiveRate, n)
            REPAY_PRINCIPAL -> (principal.toDouble() / n).roundToLong() + monthlyInterestAuto
            else -> monthlyInterest
        }
    }

    /** 매달 내는 돈. 만기일시는 이자, 원리금·원금균등은 원금+이자 */
    val monthlyPayment: Long get() = when {
        !isAmortizing -> monthlyInterest
        monthlyPaymentManual > 0 -> monthlyPaymentManual
        else -> monthlyPaymentAuto ?: monthlyInterest
    }

    val paymentIsAuto: Boolean get() = !isAmortizing || monthlyPaymentManual <= 0

    /** 이번 달 갚는 원금 (월 납입액 − 이자) */
    val monthlyPrincipalPart: Long get() = (monthlyPayment - monthlyInterest).coerceAtLeast(0)

    /** 다음 이자 납부일. 납부일을 모르면 null */
    fun nextInterestDate(today: LocalDate = LocalDate.now()): LocalDate? =
        Loans.nextPaymentDate(interestDay, today)

    fun maturity(): LocalDate? = runCatching { LocalDate.parse(maturityDate) }.getOrNull()

    fun daysToMaturity(today: LocalDate = LocalDate.now()): Long? =
        maturity()?.let { ChronoUnit.DAYS.between(today, it) }

    fun toMap(): Map<String, Any?> = mapOf(
        "lender" to lender.trim(),
        "kind" to kind.trim(),
        "principal" to principal,
        "rate" to rate,
        "monthlyInterestManual" to monthlyInterestManual,
        "interestDay" to interestDay,
        "maturityDate" to maturityDate,
        "folderId" to folderId,
        "memo" to memo,
        "repaid" to repaid,
        "repayment" to repayment,
        "monthlyPaymentManual" to monthlyPaymentManual,
        "termMonths" to termMonths,
    )

    companion object {
        val KINDS = listOf("주택담보", "전세자금", "신용", "사업자", "중도금", "개인", "기타")

        const val REPAY_INTEREST = "interest"
        const val REPAY_ANNUITY = "annuity"
        const val REPAY_PRINCIPAL = "principal"
        val REPAYMENT_LABELS = linkedMapOf(
            REPAY_INTEREST to "만기일시 (이자만)",
            REPAY_ANNUITY to "원리금균등",
            REPAY_PRINCIPAL to "원금균등",
        )

        fun from(doc: DocumentSnapshot) = Loan(
            id = doc.id,
            lender = doc.getString("lender").orEmpty(),
            kind = doc.getString("kind").orEmpty(),
            principal = doc.getLong("principal") ?: 0,
            rate = doc.getDouble("rate") ?: 0.0,
            monthlyInterestManual = doc.getLong("monthlyInterestManual") ?: 0,
            interestDay = doc.getLong("interestDay")?.toInt() ?: 0,
            maturityDate = doc.getString("maturityDate").orEmpty(),
            folderId = doc.getString("folderId")?.takeIf { it.isNotBlank() },
            memo = doc.getString("memo").orEmpty(),
            repaid = doc.getBoolean("repaid") ?: false,
            repayment = doc.getString("repayment")?.takeIf { it in REPAYMENT_LABELS } ?: REPAY_INTEREST,
            monthlyPaymentManual = doc.getLong("monthlyPaymentManual") ?: 0,
            termMonths = doc.getLong("termMonths")?.toInt() ?: 0,
        )
    }
}

/** 대출 목록 합계 */
data class LoanTotals(
    val count: Int,
    val principal: Long,
    val monthlyInterest: Long,
    /** 매달 내는 돈 합계 (이자 + 원리금 상환분) */
    val monthlyPayment: Long,
    /** 잔액으로 가중 평균한 금리(%) */
    val averageRate: Double,
)

object Loans {
    /** 매월 [day]일 납부일 때 [today] 포함 다음 납부일. 그 달에 그 날이 없으면 말일. */
    fun nextPaymentDate(day: Int, today: LocalDate): LocalDate? {
        if (day !in 1..31) return null
        fun inMonth(base: LocalDate): LocalDate = base.withDayOfMonth(minOf(day, base.lengthOfMonth()))
        val thisMonth = inMonth(today)
        return if (!thisMonth.isBefore(today)) thisMonth else inMonth(today.plusMonths(1).withDayOfMonth(1))
    }

    fun totals(loans: List<Loan>): LoanTotals {
        val active = loans.filter { !it.repaid }
        val principal = active.sumOf { it.principal }
        val weighted = active.sumOf { it.principal * it.effectiveRate }
        return LoanTotals(
            count = active.size,
            principal = principal,
            monthlyInterest = active.sumOf { it.monthlyInterest },
            monthlyPayment = active.sumOf { it.monthlyPayment },
            averageRate = if (principal > 0) weighted / principal else 0.0,
        )
    }

    /** 화면 순서: 갚는 중인 대출 먼저, 그 안에서 다음 이자 납부일이 가까운 순 */
    fun sorted(loans: List<Loan>, today: LocalDate = LocalDate.now()): List<Loan> =
        loans.sortedWith(
            compareBy<Loan> { it.repaid }
                .thenBy { it.nextInterestDate(today) ?: LocalDate.MAX }
                .thenByDescending { it.principal },
        )

    /** 원리금균등 월 납입액: 잔액 B, 연 금리 rate%, n개월 → B·r / (1 − (1+r)^−n) */
    fun annuityPayment(principal: Long, rate: Double, months: Int): Long {
        if (months <= 0 || principal <= 0) return 0
        val r = rate / 100.0 / 12.0
        if (r <= 0) return (principal.toDouble() / months).roundToLong()
        return (principal * r / (1 - Math.pow(1 + r, -months.toDouble()))).roundToLong()
    }

    /** 원리금균등 월 납입액으로 금리(연 %) 거꾸로 찾기. 납입액이 너무 작거나 크면 null */
    fun annuityRate(principal: Long, payment: Long, months: Int): Double? {
        if (principal <= 0 || payment <= 0 || months <= 0) return null
        if (payment * months.toDouble() < principal - 1) return null // 원금도 못 갚는 납입액
        var lo = 0.0
        var hi = 0.05 // 월 5% = 연 60%
        fun pay(r: Double) = if (r <= 0) principal.toDouble() / months else principal * r / (1 - Math.pow(1 + r, -months.toDouble()))
        if (pay(hi) < payment) return null
        repeat(100) {
            val mid = (lo + hi) / 2
            if (pay(mid) < payment) lo = mid else hi = mid
        }
        return (lo + hi) / 2 * 12 * 100
    }

    /** "4.5" → 4.5, "4,5" 도 허용. 잘못된 값이면 null */
    fun parseRate(text: String): Double? =
        text.trim().replace(',', '.').removeSuffix("%").trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
            ?.takeIf { it in 0.0..100.0 }

    /** "3억 5000만", "350,000,000", "3.5억", "5000만원" → 원 */
    fun parseWon(text: String): Long? {
        val t = text.replace(",", "").replace(" ", "").removeSuffix("원")
        if (t.isEmpty()) return 0
        t.toLongOrNull()?.let { return it.takeIf { v -> v >= 0 } }
        val m = Regex("""^(?:(\d+(?:\.\d+)?)억)?(?:(\d+(?:\.\d+)?)천만?)?(?:(\d+(?:\.\d+)?)만)?(\d+)?$""").find(t) ?: return null
        val (eok, cheon, man, rest) = m.destructured
        if (eok.isEmpty() && cheon.isEmpty() && man.isEmpty()) return null
        var total = 0.0
        if (eok.isNotEmpty()) total += eok.toDouble() * 100_000_000
        if (cheon.isNotEmpty()) total += cheon.toDouble() * 10_000_000
        if (man.isNotEmpty()) total += man.toDouble() * 10_000
        if (rest.isNotEmpty()) total += rest.toDouble()
        return total.roundToLong()
    }
}

object LoanRepository {
    private val db get() = Firebase.firestore

    private fun uid(): String = AuthRepository.currentUser?.uid ?: error("로그인이 필요합니다.")

    private fun loans() = db.collection("users").document(uid()).collection("loans")

    fun loansFlow(): Flow<List<Loan>> = callbackFlow {
        val reg = loans().addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            trySend(snap?.documents.orEmpty().map(Loan::from))
        }
        awaitClose { reg.remove() }
    }

    suspend fun allLoans(): List<Loan> = loans().get().await().documents.map(Loan::from)

    /** 새 대출이면 만들고, 있으면 고친다. id 를 돌려준다. */
    suspend fun save(loan: Loan): String {
        val data = loan.toMap() + mapOf("updatedAt" to FieldValue.serverTimestamp())
        return if (loan.id.isBlank()) {
            val doc = loans().document()
            doc.set(data + mapOf("createdAt" to FieldValue.serverTimestamp())).await()
            doc.id
        } else {
            loans().document(loan.id).set(data, com.google.firebase.firestore.SetOptions.merge()).await()
            loan.id
        }
    }

    suspend fun delete(id: String) {
        loans().document(id).delete().await()
    }
}
