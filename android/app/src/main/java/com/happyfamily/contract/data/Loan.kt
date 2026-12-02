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
) {
    /** 계산한 월 이자 (원 단위 반올림) */
    val monthlyInterestAuto: Long get() = (principal * rate / 100.0 / 12.0).roundToLong()

    val monthlyInterest: Long get() = if (monthlyInterestManual > 0) monthlyInterestManual else monthlyInterestAuto

    val interestIsAuto: Boolean get() = monthlyInterestManual <= 0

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
    )

    companion object {
        val KINDS = listOf("주택담보", "전세자금", "신용", "사업자", "중도금", "개인", "기타")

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
        )
    }
}

/** 대출 목록 합계 */
data class LoanTotals(
    val count: Int,
    val principal: Long,
    val monthlyInterest: Long,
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
        val weighted = active.sumOf { it.principal * it.rate }
        return LoanTotals(
            count = active.size,
            principal = principal,
            monthlyInterest = active.sumOf { it.monthlyInterest },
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
