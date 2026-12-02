package com.happyfamily.contract.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LoanTest {
    @Test
    fun 금액_읽기() {
        assertEquals(350_000_000L, Loans.parseWon("3억 5000만"))
        assertEquals(350_000_000L, Loans.parseWon("3.5억"))
        assertEquals(350_000_000L, Loans.parseWon("350,000,000"))
        assertEquals(50_000_000L, Loans.parseWon("5000만원"))
        assertEquals(120_000_000L, Loans.parseWon("1억2천만"))
        assertEquals(0L, Loans.parseWon(""))
        assertNull(Loans.parseWon("abc"))
    }

    @Test
    fun 금리_읽기() {
        assertEquals(4.2, Loans.parseRate("4.2")!!, 1e-9)
        assertEquals(4.2, Loans.parseRate("4,2%")!!, 1e-9)
        assertNull(Loans.parseRate("백"))
    }

    @Test
    fun 월이자_자동계산과_직접입력() {
        assertEquals(1_225_000L, Loan(principal = 350_000_000, rate = 4.2).monthlyInterest)
        assertEquals(150_000L, Loan(principal = 30_000_000, rate = 5.0, monthlyInterestManual = 150_000).monthlyInterest)
    }

    @Test
    fun 다음_이자_납부일() {
        val today = LocalDate.of(2026, 12, 2)
        assertEquals(LocalDate.of(2026, 12, 10), Loans.nextPaymentDate(10, today))
        assertEquals(LocalDate.of(2026, 12, 2), Loans.nextPaymentDate(2, today))
        assertEquals(LocalDate.of(2027, 1, 1), Loans.nextPaymentDate(1, today))
        // 2월에 31일이 없으면 말일
        assertEquals(LocalDate.of(2027, 2, 28), Loans.nextPaymentDate(31, LocalDate.of(2027, 2, 1)))
        assertNull(Loans.nextPaymentDate(0, today))
    }

    @Test
    fun 합계는_갚는_중인_대출만() {
        val t = Loans.totals(
            listOf(
                Loan(principal = 100_000_000, rate = 4.0),
                Loan(principal = 300_000_000, rate = 3.0),
                Loan(principal = 50_000_000, rate = 9.0, repaid = true),
            ),
        )
        assertEquals(2, t.count)
        assertEquals(400_000_000L, t.principal)
        assertEquals(3.25, t.averageRate, 1e-9)
    }
}
