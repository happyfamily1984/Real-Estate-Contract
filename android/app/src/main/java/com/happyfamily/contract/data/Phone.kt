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
import java.time.temporal.ChronoUnit

/**
 * 휴대폰 가입내역 (번호·가입일·통신사·요금제·의무유지기간). 직접 입력한다.
 * Firestore: users/{uid}/phones/{id}
 */
data class PhoneLine(
    val id: String = "",
    /** 휴대폰 번호 (010-1234-5678) */
    val number: String = "",
    /** 누구 폰인지 (본인, 배우자, 아이 등). 선택 */
    val owner: String = "",
    val carrier: String = "",
    val plan: String = "",
    /** 한 달 요금(원). 0 이면 모름 */
    val monthlyFee: Long = 0,
    /** 가입(개통)일 YYYY-MM-DD */
    val joinDate: String = "",
    /** 의무유지기간(개월). 0 이면 없음 */
    val commitmentMonths: Int = 0,
    val memo: String = "",
    /** 해지했거나 다른 곳으로 옮김 */
    val ended: Boolean = false,
) {
    val join: LocalDate? get() = runCatching { LocalDate.parse(joinDate) }.getOrNull()

    /** 의무유지기간이 끝나는 날 (가입일 + 개월 수). 이날부터 위약금 없이 바꿀 수 있다. */
    val commitmentEnd: LocalDate? get() = join?.takeIf { commitmentMonths > 0 }?.plusMonths(commitmentMonths.toLong())

    /** 의무유지기간이 끝나기까지 남은 날. 기간이 없으면 null */
    fun daysToCommitmentEnd(today: LocalDate = LocalDate.now()): Long? =
        commitmentEnd?.let { ChronoUnit.DAYS.between(today, it) }

    /** 가입하고 몇 개월째인지 (가입한 달 = 0) */
    fun monthsSinceJoin(today: LocalDate = LocalDate.now()): Long? =
        join?.takeIf { !it.isAfter(today) }?.let { ChronoUnit.MONTHS.between(it, today) }

    val commitmentLabel: String get() = when {
        commitmentMonths <= 0 -> "약정 없음"
        commitmentMonths % 12 == 0 -> "${commitmentMonths / 12}년 (${commitmentMonths}개월)"
        else -> "${commitmentMonths}개월"
    }

    val title: String get() = number.ifBlank { owner.ifBlank { "휴대폰" } }

    fun toMap(): Map<String, Any?> = mapOf(
        "number" to number.trim(),
        "owner" to owner.trim(),
        "carrier" to carrier.trim(),
        "plan" to plan.trim(),
        "monthlyFee" to monthlyFee,
        "joinDate" to joinDate,
        "commitmentMonths" to commitmentMonths,
        "memo" to memo,
        "ended" to ended,
    )

    companion object {
        val CARRIERS = listOf("SKT", "KT", "LG U+", "알뜰폰")
        val COMMITMENTS = listOf(0, 12, 24, 36)

        fun from(doc: DocumentSnapshot) = PhoneLine(
            id = doc.id,
            number = doc.getString("number").orEmpty(),
            owner = doc.getString("owner").orEmpty(),
            carrier = doc.getString("carrier").orEmpty(),
            plan = doc.getString("plan").orEmpty(),
            monthlyFee = doc.getLong("monthlyFee") ?: 0,
            joinDate = doc.getString("joinDate").orEmpty(),
            commitmentMonths = doc.getLong("commitmentMonths")?.toInt() ?: 0,
            memo = doc.getString("memo").orEmpty(),
            ended = doc.getBoolean("ended") ?: false,
        )

        /** 숫자만 받아 010-1234-5678 모양으로 */
        fun formatNumber(input: String): String {
            val d = input.filter { it.isDigit() }.take(11)
            return when {
                d.startsWith("02") && d.length > 2 -> when {
                    d.length <= 5 -> "02-${d.drop(2)}"
                    d.length <= 9 -> "02-${d.substring(2, d.length - 4)}-${d.takeLast(4)}"
                    else -> "02-${d.substring(2, 6)}-${d.substring(6)}"
                }
                d.length <= 3 -> d
                d.length <= 7 -> "${d.take(3)}-${d.drop(3)}"
                d.length <= 10 -> "${d.take(3)}-${d.substring(3, d.length - 4)}-${d.takeLast(4)}"
                else -> "${d.take(3)}-${d.substring(3, 7)}-${d.substring(7)}"
            }
        }

        /** 쓰는 것 먼저, 약정 끝나는 날이 가까운 순 */
        fun sorted(list: List<PhoneLine>): List<PhoneLine> =
            list.sortedWith(compareBy<PhoneLine> { it.ended }.thenBy { it.commitmentEnd ?: LocalDate.MAX }.thenBy { it.number })

        /** 쓰고 있는 폰 요금 합계 */
        fun monthlyTotal(list: List<PhoneLine>): Long = list.filter { !it.ended }.sumOf { it.monthlyFee }

        /** 향후 일정·알림에 넣을 "휴대폰 약정 만료" */
        fun events(list: List<PhoneLine>, today: LocalDate = LocalDate.now()): List<ScheduleEvent> =
            list.filter { !it.ended }.mapNotNull { p ->
                val end = p.commitmentEnd?.takeIf { !it.isBefore(today) } ?: return@mapNotNull null
                ScheduleEvent(
                    folderId = null,
                    folderName = listOf(p.owner, p.number).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "휴대폰" },
                    contractId = "phone:${p.id}",
                    type = "휴대폰 약정 만료",
                    date = end.toString(),
                    detail = listOf(p.carrier, p.plan).filter { it.isNotBlank() }.joinToString(" · ")
                        .let { if (it.isBlank()) "위약금 없이 바꿀 수 있어요" else "$it · 위약금 없이 바꿀 수 있어요" },
                )
            }
    }
}

object PhoneRepository {
    private val db get() = Firebase.firestore

    private fun uid(): String = AuthRepository.currentUser?.uid ?: error("로그인이 필요합니다.")

    private fun phones() = db.collection("users").document(uid()).collection("phones")

    fun phonesFlow(): Flow<List<PhoneLine>> = callbackFlow {
        val reg = phones().addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            trySend(snap?.documents.orEmpty().map(PhoneLine::from))
        }
        awaitClose { reg.remove() }
    }

    suspend fun allPhones(): List<PhoneLine> = phones().get().await().documents.map(PhoneLine::from)

    suspend fun save(p: PhoneLine): String {
        val data = p.toMap() + mapOf("updatedAt" to FieldValue.serverTimestamp())
        return if (p.id.isBlank()) {
            val doc = phones().document()
            doc.set(data + mapOf("createdAt" to FieldValue.serverTimestamp())).await()
            doc.id
        } else {
            phones().document(p.id).set(data, SetOptions.merge()).await()
            p.id
        }
    }

    suspend fun delete(id: String) {
        phones().document(id).delete().await()
    }
}
