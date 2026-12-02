package com.happyfamily.contract.data

import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * 대출 말고 매달·매년 고정으로 나가는 돈 (관리비, 보험료, 재산세 등). 직접 입력한다.
 * Firestore: users/{uid}/expenses/{id}
 */
data class FixedExpense(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    /** 한 번에 내는 금액(원) */
    val amount: Long = 0,
    /** [CYCLE_MONTHLY] 매월, [CYCLE_YEARLY] 매년 */
    val cycle: String = CYCLE_MONTHLY,
    /** 내는 날 (1~31). 0 이면 모름 */
    val payDay: Int = 0,
    /** 매년 내는 경우 몇 월 (1~12) */
    val payMonth: Int = 0,
    val folderId: String? = null,
    val memo: String = "",
    /** 더 이상 내지 않음 */
    val ended: Boolean = false,
) {
    val isYearly: Boolean get() = cycle == CYCLE_YEARLY

    /** 한 달로 환산한 금액 */
    val monthlyAmount: Long get() = if (isYearly) (amount / 12.0).roundToLong() else amount

    val cycleLabel: String get() = when {
        isYearly && payMonth in 1..12 && payDay > 0 -> "매년 ${payMonth}월 ${payDay}일"
        isYearly && payMonth in 1..12 -> "매년 ${payMonth}월"
        isYearly -> "매년"
        payDay > 0 -> "매월 ${payDay}일"
        else -> "매월"
    }

    /** 다음에 내는 날. 날짜를 모르면 null */
    fun nextDate(today: LocalDate = LocalDate.now()): LocalDate? {
        if (!isYearly) return Loans.nextPaymentDate(payDay, today)
        if (payMonth !in 1..12) return null
        val day = payDay.coerceIn(1, 31)
        fun inYear(y: Int): LocalDate {
            val first = LocalDate.of(y, payMonth, 1)
            return first.withDayOfMonth(minOf(day, first.lengthOfMonth()))
        }
        val thisYear = inYear(today.year)
        return if (!thisYear.isBefore(today)) thisYear else inYear(today.year + 1)
    }

    fun toMap(): Map<String, Any?> = mapOf(
        "name" to name.trim(),
        "category" to category,
        "amount" to amount,
        "cycle" to cycle,
        "payDay" to payDay,
        "payMonth" to payMonth,
        "folderId" to folderId,
        "memo" to memo,
        "ended" to ended,
    )

    companion object {
        const val CYCLE_MONTHLY = "monthly"
        const val CYCLE_YEARLY = "yearly"
        val CATEGORIES = listOf("관리비", "보험료", "세금", "공과금", "통신비", "구독", "임차료", "기타")

        fun from(doc: DocumentSnapshot) = FixedExpense(
            id = doc.id,
            name = doc.getString("name").orEmpty(),
            category = doc.getString("category").orEmpty(),
            amount = doc.getLong("amount") ?: 0,
            cycle = doc.getString("cycle")?.takeIf { it == CYCLE_YEARLY } ?: CYCLE_MONTHLY,
            payDay = doc.getLong("payDay")?.toInt() ?: 0,
            payMonth = doc.getLong("payMonth")?.toInt() ?: 0,
            folderId = doc.getString("folderId")?.takeIf { it.isNotBlank() },
            memo = doc.getString("memo").orEmpty(),
            ended = doc.getBoolean("ended") ?: false,
        )

        /** 내고 있는 것만, 한 달 환산 합계 */
        fun monthlyTotal(list: List<FixedExpense>): Long = list.filter { !it.ended }.sumOf { it.monthlyAmount }

        /** 내고 있는 것 먼저, 다음 낼 날이 가까운 순 */
        fun sorted(list: List<FixedExpense>, today: LocalDate = LocalDate.now()): List<FixedExpense> =
            list.sortedWith(compareBy<FixedExpense> { it.ended }.thenBy { it.nextDate(today) ?: LocalDate.MAX }.thenBy { it.name })
    }
}

object ExpenseRepository {
    private val db get() = Firebase.firestore

    private fun uid(): String = AuthRepository.currentUser?.uid ?: error("로그인이 필요합니다.")

    private fun expenses() = db.collection("users").document(uid()).collection("expenses")

    fun expensesFlow(): Flow<List<FixedExpense>> = callbackFlow {
        val reg = expenses().addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            trySend(snap?.documents.orEmpty().map(FixedExpense::from))
        }
        awaitClose { reg.remove() }
    }

    suspend fun allExpenses(): List<FixedExpense> = expenses().get().await().documents.map(FixedExpense::from)

    suspend fun save(e: FixedExpense): String {
        val data = e.toMap() + mapOf("updatedAt" to FieldValue.serverTimestamp())
        return if (e.id.isBlank()) {
            val doc = expenses().document()
            doc.set(data + mapOf("createdAt" to FieldValue.serverTimestamp())).await()
            doc.id
        } else {
            expenses().document(e.id).set(data, SetOptions.merge()).await()
            e.id
        }
    }

    suspend fun delete(id: String) {
        expenses().document(id).delete().await()
    }
}
