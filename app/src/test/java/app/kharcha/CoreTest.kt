package app.kharcha

import app.kharcha.core.*
import app.kharcha.data.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CoreTest {
    private val day = LocalDate.of(2026, 12, 27).toEpochDay()

    @Test fun inrFormatting() {
        assertEquals("₹12,34,567.50", Money.inr(1234567.5))
        assertEquals("₹999", Money.inr(999.0))
        assertEquals("₹1,00,000", Money.inr(100000.0))
        assertEquals("₹10,00,00,000", Money.inr(100000000.0))
        assertEquals("-₹1,500", Money.inr(-1500.0))
        assertEquals("₹0.05", Money.inr(0.05))
    }

    @Test fun emi() {
        // 5 lakh at 10% a year for 60 months: EMI is about ₹10,624 (standard reducing-balance formula)
        assertEquals(10623.52, Money.emi(500000.0, 10.0, 60), 0.5)
        assertEquals(1000.0, Money.emi(12000.0, 0.0, 12), 0.001)
        assertEquals(500000.0, Money.outstanding(500000.0, 10.0, 60, 0), 0.5)
        assertEquals(0.0, Money.outstanding(500000.0, 10.0, 60, 60), 0.01)
        assertEquals(6000.0, Money.outstanding(12000.0, 0.0, 12, 6), 0.001)
    }

    @Test fun parseInput() {
        assertEquals(1250.5, Money.parse("₹1,250.50")!!, 0.001)
        assertNull(Money.parse("abc"))
    }

    @Test fun csv() {
        val t = Txn("1", TxnType.EXPENSE, 100.0, categoryId = "food", merchant = "Cafe, \"Good\"", date = day)
        val out = Csv.transactions(listOf(t), listOf(Category("food", "Food")))
        assertEquals("2026-12-27,Expense,100.00,100.00,INR,Food,\"Cafe, \"\"Good\"\"\",,,,manual", out.lines()[1])
    }

    @Test fun stats() {
        val dec = YearMonth.of(2026, 12)
        val txns = listOf(
            Txn("a", TxnType.EXPENSE, 300.0, categoryId = "food", merchant = "Swiggy", date = day),
            Txn("b", TxnType.EXPENSE, 200.0, categoryId = "food", merchant = "swiggy ", date = day - 3),
            Txn("c", TxnType.INCOME, 50000.0, categoryId = "salary", date = LocalDate.of(2026, 12, 1).toEpochDay()),
            Txn("d", TxnType.EXPENSE, 999.0, categoryId = "shopping", date = LocalDate.of(2026, 11, 30).toEpochDay()),
        )
        val m = Stats.inMonth(txns, dec)
        assertEquals(3, m.size)
        assertEquals(500.0, Stats.spent(m), 0.001)
        assertEquals(50000.0, Stats.earned(m), 0.001)
        assertEquals("food" to 500.0, Stats.byCategory(m).first())
        assertEquals(500.0, Stats.topMerchants(m).first().second, 0.001)
        assertEquals(0.5, Stats.budgetUse(Budget("x", "food", 1000.0), txns, dec), 0.001)
        val tr = Stats.trend(txns, dec, 2)
        assertEquals(999.0, tr[0].second, 0.001); assertEquals(500.0, tr[1].second, 0.001)
        assertEquals(LocalDate.of(2027, 3, 5), Stats.nextEmiDate(Loan("l", "Bike", principal = 1.0, ratePct = 1.0, tenureMonths = 12, startDate = LocalDate.of(2027, 1, 5).toEpochDay(), paidEmis = 2)))
        val s = Split("s", "Goa trip", 3000.0, "Me", day, listOf(SplitMember("Me", 1000.0, true), SplitMember("Ravi", 1000.0), SplitMember("Anu", 1000.0, true)))
        assertEquals(1000.0, Stats.splitOwed(s), 0.001)
        assertEquals(1000.0, Stats.goalMonthly(Goal("g", "Phone", 7000.0, 1000.0, LocalDate.of(2027, 6, 1).toEpochDay()), LocalDate.of(2026, 12, 28))!!, 0.001)
    }

    @Test fun jsonRoundTrip() {
        val d = AppData(
            txns = listOf(Txn("1", TxnType.EXPENSE, 850.0, 10.0, "USD", "travel", "Hotel", "note", day, 5L, "manual", "", "")),
            budgets = listOf(Budget("b", "food", 5000.0)),
            goals = listOf(Goal("g", "Bike", 90000.0, 1000.0, null), Goal("g2", "Trip", 5000.0, 0.0, day)),
            loans = listOf(Loan("l", "Home", "SBI", 2500000.0, 8.5, 240, day, 3)),
            splits = listOf(Split("s", "Dinner", 1200.0, "Me", day, listOf(SplitMember("Me", 600.0, true), SplitMember("Ravi", 600.0)))),
            settings = Settings(DEFAULT_RATES + ("THB" to 2.5)),
        )
        assertEquals(d, Json.decode(Json.encode(d)))
        // A file from an older or partial backup still loads with defaults.
        val partial = Json.decode("""{"txns":[{"id":"x","amount":10,"date":$day}]}""")
        assertEquals("other", partial.txns[0].categoryId)
        assertEquals(DEFAULT_CATEGORIES, partial.categories)
    }
}
