package app.kharcha

import app.kharcha.core.*
import app.kharcha.data.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LendingTest {
    private val dec28 = LocalDate.of(2026, 12, 28)
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()

    private fun loan(rate: Double, basis: RateBasis, due: Long? = day(2027, 1, 28), n: Int = 1, first: Long? = null, reps: List<Repayment> = emptyList()) =
        Lending("x", Direction.LENT, "Sanjay", "9876543210", 50000.0, "INR", dec28.toEpochDay(), due, rate, basis, n, Frequency.MONTHLY, first, reps)

    @Test fun flatInterest() {
        // 8% flat on ₹50,000 = ₹4,000, total ₹54,000, whatever the length.
        val l = loan(8.0, RateBasis.FLAT)
        assertEquals(4000.0, LoanMath.interest(l, dec28), 0.001)
        assertEquals(54000.0, LoanMath.totalDue(l, dec28), 0.001)
        assertEquals(54000.0, LoanMath.remaining(l, dec28), 0.001)
        assertEquals(LoanStatus.ACTIVE, LoanMath.status(l, dec28))
    }

    @Test fun perMonthInterest() {
        // 2% a month for 3 months on ₹50,000 = ₹3,000.
        val l = loan(2.0, RateBasis.PER_MONTH, day(2027, 3, 28))
        assertEquals(3000.0, LoanMath.interest(l, dec28), 0.001)
        // 2% a month for 1 month and 15 days = 1.5 months = ₹1,500.
        assertEquals(1500.0, LoanMath.interest(loan(2.0, RateBasis.PER_MONTH, day(2027, 2, 12)), dec28), 0.001)
    }

    @Test fun perYearInterest() {
        // 12% a year for 365 days on ₹50,000 = ₹6,000.
        assertEquals(6000.0, LoanMath.interest(loan(12.0, RateBasis.PER_YEAR, day(2027, 12, 28)), dec28), 0.001)
    }

    @Test fun openEndedInterestGrowsUntilRepaid() {
        val l = loan(2.0, RateBasis.PER_MONTH, due = null)
        assertEquals(0.0, LoanMath.interest(l, dec28), 0.001)
        assertEquals(2000.0, LoanMath.interest(l, LocalDate.of(2027, 2, 28)), 0.001)
        // Paid ₹51,000 in full on 28 Jan: interest stops there.
        val paid = l.copy(repayments = listOf(Repayment("r", day(2027, 1, 28), 51000.0)))
        assertEquals(1000.0, LoanMath.interest(paid, LocalDate.of(2027, 6, 1)), 0.001)
        assertEquals(LoanStatus.REPAID, LoanMath.status(paid, LocalDate.of(2027, 6, 1)))
        assertNull(LoanMath.nextDue(l, dec28))
    }

    @Test fun partialRepaymentAndOverdue() {
        val l = loan(8.0, RateBasis.FLAT, reps = listOf(Repayment("a", day(2027, 1, 10), 20000.0)))
        assertEquals(34000.0, LoanMath.remaining(l, dec28), 0.001)
        assertEquals(20000.0 / 54000.0, LoanMath.fractionRepaid(l, dec28), 0.0001)
        val after = LocalDate.of(2027, 2, 2)
        assertEquals(LoanStatus.OVERDUE, LoanMath.status(l, after))
        assertEquals(5L, LoanMath.daysOverdue(l, after))
        assertEquals(34000.0, LoanMath.overdueAmount(l, after), 0.001)
    }

    @Test fun instalmentSchedule() {
        // ₹50,000 at 2% a month over 10 monthly instalments from 28 Jan: 10 months of interest = ₹10,000, total ₹60,000, ₹6,000 each.
        val l = loan(2.0, RateBasis.PER_MONTH, due = null, n = 10)
        val s = LoanMath.schedule(l, dec28)
        assertEquals(10, s.size)
        assertEquals(LocalDate.of(2027, 1, 28), s.first().date)
        assertEquals(LocalDate.of(2027, 10, 28), s.last().date)
        assertEquals(60000.0, LoanMath.totalDue(l, dec28), 0.001)
        assertTrue(s.all { LoanMath.close(it.amount, 6000.0) })
        // ₹9,000 paid covers the first and half the second.
        val p = l.copy(repayments = listOf(Repayment("a", day(2027, 1, 28), 9000.0)))
        val ps = LoanMath.schedule(p, dec28)
        assertTrue(ps[0].isPaid); assertEquals(3000.0, ps[1].left, 0.001)
        assertEquals(LocalDate.of(2027, 2, 28) to 3000.0, LoanMath.nextDue(p, dec28))
        assertEquals(LoanStatus.OVERDUE, LoanMath.status(p, LocalDate.of(2027, 3, 1)))
        assertEquals(3000.0, LoanMath.overdueAmount(p, LocalDate.of(2027, 3, 1)), 0.001)
    }

    @Test fun instalmentsAddUpWithRounding() {
        val l = Lending("y", person = "Anu", principal = 10000.0, dateGiven = dec28.toEpochDay(), instalments = 3)
        val s = LoanMath.schedule(l, dec28)
        assertEquals(10000.0, s.sumOf { it.amount }, 0.001)
        assertEquals(3333.33, s[0].amount, 0.001); assertEquals(3333.34, s[2].amount, 0.001)
    }

    @Test fun weeklyInstalments() {
        val l = Lending("w", person = "Ravi", principal = 4000.0, dateGiven = dec28.toEpochDay(), instalments = 4, frequency = Frequency.WEEKLY)
        assertEquals(listOf(LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 18), LocalDate.of(2027, 1, 25)), LoanMath.instalmentDates(l))
    }

    @Test fun reminders() {
        val l = loan(8.0, RateBasis.FLAT)
        assertEquals("Sanjay owes you ₹54,000 tomorrow", LoanMath.reminderFor(l, LocalDate.of(2027, 1, 27), 1))
        assertEquals("Sanjay owes you ₹54,000 today", LoanMath.reminderFor(l, LocalDate.of(2027, 1, 28), 1))
        assertNull(LoanMath.reminderFor(l, LocalDate.of(2027, 1, 20), 1))
        assertEquals("Sanjay owes you ₹54,000, 1 day overdue", LoanMath.reminderFor(l, LocalDate.of(2027, 1, 29), 1))
        assertNull(LoanMath.reminderFor(l, LocalDate.of(2027, 1, 30), 1))
        assertNull(LoanMath.reminderFor(l.copy(reminders = false), LocalDate.of(2027, 1, 28), 1))
        val b = l.copy(direction = Direction.BORROWED)
        assertEquals("You owe Sanjay ₹54,000 in 3 days", LoanMath.reminderFor(b, LocalDate.of(2027, 1, 25), 3))
    }

    @Test fun borrowerMessage() {
        val l = loan(8.0, RateBasis.FLAT, reps = listOf(Repayment("a", day(2027, 1, 10), 4000.0)))
        assertEquals("Hi Sanjay, a gentle reminder about the ₹50,000 from 28 Dec 2026. ₹50,000 is due on 28 Jan 2027. Received so far: ₹4,000. Remaining: ₹50,000. Thank you!",
            LoanMath.borrowerMessage(l, dec28))
    }

    @Test fun summaryAndSettled() {
        val a = loan(8.0, RateBasis.FLAT)
        val b = Lending("b", person = "Ravi", principal = 100.0, currency = "USD", dateGiven = dec28.toEpochDay())
        val s = summarize(listOf(a, b), mapOf("INR" to 1.0, "USD" to 85.0), dec28)
        assertEquals(58500.0, s.given, 0.001); assertEquals(62500.0, s.outstanding, 0.001); assertEquals(4000.0, s.interest, 0.001)
        assertEquals(0.0, LoanMath.remaining(a.copy(settledOn = dec28.toEpochDay()), dec28), 0.001)
        assertEquals("$1,234.5", Money.fmt("USD", 1234.5))
        assertEquals("8% flat", LoanMath.rateText(a)); assertEquals("1.5% a month", LoanMath.rateText(a.copy(ratePct = 1.5, rateBasis = RateBasis.PER_MONTH)))
    }

    @Test fun jsonKeepsLoans() {
        val l = loan(2.0, RateBasis.PER_MONTH, due = null, n = 10, first = day(2027, 1, 5), reps = listOf(Repayment("a", day(2027, 1, 5), 6000.0, "UPI")))
        val d = AppData(lendings = listOf(l, l.copy(id = "z", direction = Direction.BORROWED, settledOn = dec28.toEpochDay())),
            settings = Settings(reminderHour = 20, remindDaysBefore = 3))
        assertEquals(d, Json.decode(Json.encode(d)))
        val csv = LoanCsv.loans(d.lendings, dec28)
        assertEquals(3, csv.lines().count { it.isNotBlank() })
        assertTrue(LoanCsv.repayments(d.lendings).contains("2027-01-05,Received,Sanjay,INR,6000.00,UPI"))
    }
}
