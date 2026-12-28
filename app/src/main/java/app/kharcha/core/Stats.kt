package app.kharcha.core

import java.time.LocalDate
import java.time.YearMonth

/** Totals used by the home, budget and insights screens. */
object Stats {
    fun inMonth(txns: List<Txn>, month: YearMonth): List<Txn> {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        return txns.filter { it.date in from..to }
    }

    fun spent(txns: List<Txn>): Double = txns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amount }
    fun earned(txns: List<Txn>): Double = txns.filter { it.type == TxnType.INCOME }.sumOf { it.amount }

    /** Spending per category id, largest first. */
    fun byCategory(txns: List<Txn>, type: TxnType = TxnType.EXPENSE): List<Pair<String, Double>> =
        txns.filter { it.type == type }.groupBy { it.categoryId }
            .map { (k, v) -> k to v.sumOf { it.amount } }.sortedByDescending { it.second }

    /** Spending per merchant, largest first, for entries that have a merchant. */
    fun topMerchants(txns: List<Txn>, n: Int = 5): List<Pair<String, Double>> =
        txns.filter { it.type == TxnType.EXPENSE && it.merchant.isNotBlank() }
            .groupBy { it.merchant.trim().lowercase() }
            .map { (_, v) -> v.first().merchant.trim() to v.sumOf { it.amount } }
            .sortedByDescending { it.second }.take(n)

    /** Spent and earned for each of the last [count] months ending at [end]. */
    fun trend(txns: List<Txn>, end: YearMonth, count: Int = 6): List<Triple<YearMonth, Double, Double>> =
        (count - 1 downTo 0).map { i ->
            val m = end.minusMonths(i.toLong())
            val list = inMonth(txns, m)
            Triple(m, spent(list), earned(list))
        }

    /** How much of a budget is used this month, 0.0 to any value (above 1.0 means over budget). */
    fun budgetUse(b: Budget, txns: List<Txn>, month: YearMonth): Double {
        if (b.limit <= 0) return 0.0
        val used = inMonth(txns, month).filter { it.type == TxnType.EXPENSE && it.categoryId == b.categoryId }.sumOf { it.amount }
        return used / b.limit
    }

    fun budgetSpent(b: Budget, txns: List<Txn>, month: YearMonth): Double =
        inMonth(txns, month).filter { it.type == TxnType.EXPENSE && it.categoryId == b.categoryId }.sumOf { it.amount }

    /** Amount a person needs to save each month to reach a goal by its date, or null when there is no date. */
    fun goalMonthly(g: Goal, today: LocalDate): Double? {
        val end = g.targetDate?.let { LocalDate.ofEpochDay(it) } ?: return null
        val left = (g.target - g.saved).coerceAtLeast(0.0)
        val months = java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(end)).coerceAtLeast(1)
        return left / months
    }

    /** Date of the next EMI that is due, or null when the loan is fully paid. */
    fun nextEmiDate(l: Loan): LocalDate? =
        if (l.paidEmis >= l.tenureMonths) null else LocalDate.ofEpochDay(l.startDate).plusMonths(l.paidEmis.toLong())

    /** What each split member still owes the person who paid. */
    fun splitOwed(s: Split): Double = s.members.filter { !it.settled && it.name != s.paidBy }.sumOf { it.share }
}
