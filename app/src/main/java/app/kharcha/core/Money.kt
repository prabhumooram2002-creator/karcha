package app.kharcha.core

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

object Money {
    /** Formats with Indian digit grouping: 1234567.5 -> "₹12,34,567.50". */
    fun inr(value: Double, decimals: Boolean = true): String {
        val neg = value < 0
        val paise = (abs(value) * 100).roundToLong()
        val rupees = paise / 100
        val frac = paise % 100
        val s = rupees.toString()
        val grouped = if (s.length <= 3) s else {
            val last3 = s.takeLast(3)
            var rest = s.dropLast(3)
            val parts = ArrayList<String>()
            while (rest.length > 2) { parts.add(0, rest.takeLast(2)); rest = rest.dropLast(2) }
            if (rest.isNotEmpty()) parts.add(0, rest)
            parts.joinToString(",") + "," + last3
        }
        val body = if (decimals && frac != 0L) "$grouped.${frac.toString().padStart(2, '0')}" else grouped
        return (if (neg) "-₹" else "₹") + body
    }

    /** Monthly EMI for a loan. ratePct is the yearly rate in percent. */
    fun emi(principal: Double, ratePct: Double, months: Int): Double {
        if (months <= 0) return 0.0
        val r = ratePct / 12.0 / 100.0
        if (r == 0.0) return principal / months
        val f = (1 + r).pow(months)
        return principal * r * f / (f - 1)
    }

    /** Principal still owed after [paid] EMIs. */
    fun outstanding(principal: Double, ratePct: Double, months: Int, paid: Int): Double {
        if (paid >= months) return 0.0
        val r = ratePct / 12.0 / 100.0
        if (r == 0.0) return principal * (months - paid) / months
        val e = emi(principal, ratePct, months)
        val fp = (1 + r).pow(paid)
        return (principal * fp - e * (fp - 1) / r).coerceAtLeast(0.0)
    }

    /** Parses user input like "1,250.50" or "₹ 300". Returns null if not a number. */
    fun parse(text: String): Double? =
        text.replace(",", "").replace("₹", "").trim().toDoubleOrNull()

    fun monthOf(epochDay: Long): YearMonth = YearMonth.from(LocalDate.ofEpochDay(epochDay))
}

object Csv {
    private fun esc(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    fun transactions(txns: List<Txn>, categories: List<Category>): String {
        val names = categories.associate { it.id to it.name }
        val sb = StringBuilder("Date,Type,Amount (INR),Original amount,Currency,Category,Merchant,Note,Account,Bank,Source\n")
        for (t in txns.sortedBy { it.date }) {
            sb.append(listOf(
                LocalDate.ofEpochDay(t.date).toString(),
                if (t.type == TxnType.EXPENSE) "Expense" else "Income",
                "%.2f".format(java.util.Locale.ROOT, t.amount),
                "%.2f".format(java.util.Locale.ROOT, t.origAmount),
                t.currency, names[t.categoryId] ?: t.categoryId, t.merchant, t.note, t.account, t.bank, t.source,
            ).joinToString(",") { esc(it) }).append('\n')
        }
        return sb.toString()
    }
}
