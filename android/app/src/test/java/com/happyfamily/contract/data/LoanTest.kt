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

    @Test
    fun 원리금균등_월납입액과_역산() {
        // 2억, 연 4%, 30년(360개월) → 월 954,831원
        assertEquals(954_831L, Loans.annuityPayment(200_000_000, 4.0, 360))
        assertEquals(4.0, Loans.annuityRate(200_000_000, 954_831, 360)!!, 0.001)
        val loan = Loan(principal = 200_000_000, repayment = Loan.REPAY_ANNUITY, monthlyPaymentManual = 954_831, termMonths = 360)
        assertEquals(4.0, loan.effectiveRate, 0.001)
        assertEquals(666_667L, loan.monthlyInterest)
        assertEquals(954_831L - 666_667L, loan.monthlyPrincipalPart)
        // 금리를 넣으면 월 납입액 계산
        assertEquals(954_831L, Loan(principal = 200_000_000, rate = 4.0, repayment = Loan.REPAY_ANNUITY, termMonths = 360).monthlyPayment)
        // 원금도 못 갚는 납입액은 역산 불가
        assertNull(Loans.annuityRate(200_000_000, 100_000, 360))
    }

    @Test
    fun 월이자로_금리_역산() {
        val loan = Loan(principal = 40_000_000, monthlyInterestManual = 349_578)
        assertEquals(10.49, loan.effectiveRate, 0.01)
        assertEquals(true, loan.rateIsDerived)
    }

    @Test
    fun 원금균등() {
        val loan = Loan(principal = 120_000_000, rate = 6.0, repayment = Loan.REPAY_PRINCIPAL, termMonths = 120)
        assertEquals(1_000_000L + 600_000L, loan.monthlyPayment)
        val back = Loan(principal = 120_000_000, repayment = Loan.REPAY_PRINCIPAL, monthlyPaymentManual = 1_600_000, termMonths = 120)
        assertEquals(6.0, back.effectiveRate, 0.001)
    }

    @Test
    fun 고정지출_월환산과_다음날짜() {
        val tax = FixedExpense(name = "재산세", amount = 1_200_000, cycle = FixedExpense.CYCLE_YEARLY, payMonth = 7, payDay = 31)
        assertEquals(100_000L, tax.monthlyAmount)
        assertEquals(LocalDate.of(2027, 7, 31), tax.nextDate(LocalDate.of(2026, 12, 2)))
        val fee = FixedExpense(name = "관리비", amount = 250_000, payDay = 25)
        assertEquals(LocalDate.of(2026, 12, 25), fee.nextDate(LocalDate.of(2026, 12, 2)))
        assertEquals(350_000L, FixedExpense.monthlyTotal(listOf(tax, fee, fee.copy(ended = true))))
    }

    @Test
    fun 휴대폰_의무유지기간_끝나는날() {
        val today = LocalDate.of(2026, 12, 31)
        val p = PhoneLine(id = "p1", number = "010-1234-5678", carrier = "SKT", joinDate = "2025-03-15", commitmentMonths = 24)
        assertEquals(LocalDate.of(2027, 3, 15), p.commitmentEnd)
        assertEquals(74L, p.daysToCommitmentEnd(today))
        assertEquals(21L, p.monthsSinceJoin(today))
        assertNull(p.copy(commitmentMonths = 0).commitmentEnd)
        // 일정에는 아직 안 끝난 것, 쓰고 있는 것만
        val events = PhoneLine.events(listOf(p, p.copy(id = "p2", joinDate = "2020-01-01"), p.copy(id = "p3", ended = true)), today)
        assertEquals(listOf("2027-03-15"), events.map { it.date })
        assertEquals("휴대폰 약정 만료", events.single().type)
    }

    @Test
    fun 휴대폰번호_모양() {
        assertEquals("010-1234-5678", PhoneLine.formatNumber("01012345678"))
        assertEquals("010-123", PhoneLine.formatNumber("010123"))
        assertEquals("011-123-4567", PhoneLine.formatNumber("0111234567"))
        assertEquals("02-123-4567", PhoneLine.formatNumber("021234567"))
    }
}
