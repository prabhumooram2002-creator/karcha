package app.kharcha.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.round

/** Money you lent to someone, or borrowed from someone. Plain Kotlin, unit tested on the JVM. */

enum class Direction { LENT, BORROWED }

/** How the interest rate is read. */
enum class RateBasis {
    /** A one-off percentage of the amount, e.g. 8% of ₹50,000 = ₹4,000, whatever the length. */
    FLAT,
    /** Percent per month, simple interest (the common "2 rupees per hundred" style). */
    PER_MONTH,
    /** Percent per year, simple interest. */
    PER_YEAR,
}

enum class Frequency { WEEKLY, MONTHLY }

enum class LoanStatus { ACTIVE, OVERDUE, REPAID }

data class Repayment(val id: String, val date: Long, val amount: Double, val note: String = "")

data class Lending(
    val id: String,
    val direction: Direction = Direction.LENT,
    val person: String,
    val contact: String = "",
    /** Amount given, in [currency]. */
    val principal: Double,
    val currency: String = "INR",
    /** Day the money was given, as epoch day. */
    val dateGiven: Long,
    /** Day the whole amount is due back (one-time loans), or null for no fixed date. */
    val dueDate: Long? = null,
    val ratePct: Double = 0.0,
    val rateBasis: RateBasis = RateBasis.FLAT,
    /** 1 for one-time repayment; more for instalments. */
    val instalments: Int = 1,
    val frequency: Frequency = Frequency.MONTHLY,
    /** Day of the first instalment, as epoch day (instalment loans only). */
    val firstDue: Long? = null,
    val repayments: List<Repayment> = emptyList(),
    val notes: String = "",
    val reminders: Boolean = true,
    /** Set when the user marks the loan settled even though money is left (e.g. waived). */
    val settledOn: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val isInstalments: Boolean get() = instalments > 1
}

data class Instalment(val number: Int, val date: LocalDate, val amount: Double, val paid: Double) {
    val left: Double get() = (amount - paid).coerceAtLeast(0.0)
    val isPaid: Boolean get() = left < 0.005
}

object LoanMath {
    private fun r2(x: Double): Double = round(x * 100) / 100

    fun instalmentDates(l: Lending): List<LocalDate> {
        if (!l.isInstalments) return emptyList()
        val first = LocalDate.ofEpochDay(l.firstDue ?: defaultFirstDue(l.dateGiven, l.frequency))
        return (0 until l.instalments).map { i ->
            if (l.frequency == Frequency.WEEKLY) first.plusWeeks(i.toLong()) else first.plusMonths(i.toLong())
        }
    }

    fun defaultFirstDue(given: Long, f: Frequency): Long {
        val d = LocalDate.ofEpochDay(given)
        return (if (f == Frequency.WEEKLY) d.plusWeeks(1) else d.plusMonths(1)).toEpochDay()
    }

    /** Last day of the loan: final instalment, due date, or null when open-ended. */
    fun endDate(l: Lending): LocalDate? =
        if (l.isInstalments) instalmentDates(l).last() else l.dueDate?.let { LocalDate.ofEpochDay(it) }

    /** Months between two days, counting whole calendar months then the leftover days as a fraction of 30. */
    fun monthsBetween(a: LocalDate, b: LocalDate): Double {
        if (!b.isAfter(a)) return 0.0
        val whole = ChronoUnit.MONTHS.between(a, b)
        val rest = ChronoUnit.DAYS.between(a.plusMonths(whole), b)
        return whole + rest / 30.0
    }

    /**
     * Simple interest on the full amount. For a per-month or per-year rate the period runs from the
     * day given to the end date; with no end date it runs to [today] (it keeps growing until repaid).
     */
    fun interest(l: Lending, today: LocalDate = LocalDate.now()): Double {
        if (l.ratePct <= 0.0 || l.principal <= 0.0) return 0.0
        val start = LocalDate.ofEpochDay(l.dateGiven)
        val end = endDate(l) ?: run {
            // Open-ended: stop counting once fully repaid on the last repayment day.
            val last = l.repayments.maxOfOrNull { it.date }?.let { LocalDate.ofEpochDay(it) }
            val settledDay = l.settledOn?.let { LocalDate.ofEpochDay(it) }
            settledDay ?: if (last != null && repaidSum(l) >= l.principal * (1 + flatShare(l, start, last)) - 0.005) last else today
        }
        return r2(l.principal * flatShare(l, start, end))
    }

    private fun flatShare(l: Lending, start: LocalDate, end: LocalDate): Double = when (l.rateBasis) {
        RateBasis.FLAT -> l.ratePct / 100.0
        RateBasis.PER_MONTH -> l.ratePct / 100.0 * monthsBetween(start, end)
        RateBasis.PER_YEAR -> l.ratePct / 100.0 * ChronoUnit.DAYS.between(start, end).coerceAtLeast(0) / 365.0
    }

    fun totalDue(l: Lending, today: LocalDate = LocalDate.now()): Double = r2(l.principal + interest(l, today))
    fun repaidSum(l: Lending): Double = r2(l.repayments.sumOf { it.amount })
    fun remaining(l: Lending, today: LocalDate = LocalDate.now()): Double =
        if (l.settledOn != null) 0.0 else (totalDue(l, today) - repaidSum(l)).coerceAtLeast(0.0).let(::r2)

    fun fractionRepaid(l: Lending, today: LocalDate = LocalDate.now()): Double {
        val t = totalDue(l, today)
        return if (t <= 0) 1.0 else (repaidSum(l) / t).coerceIn(0.0, 1.0)
    }

    /** Equal instalments of the total due; the last one takes the rounding so they add up exactly. Repayments fill them in order. */
    fun schedule(l: Lending, today: LocalDate = LocalDate.now()): List<Instalment> {
        val dates = instalmentDates(l)
        if (dates.isEmpty()) return emptyList()
        val total = totalDue(l, today)
        val each = r2(total / dates.size)
        var pool = repaidSum(l)
        return dates.mapIndexed { i, d ->
            val amt = if (i == dates.size - 1) r2(total - each * (dates.size - 1)) else each
            val paid = minOf(pool, amt).coerceAtLeast(0.0)
            pool -= paid
            Instalment(i + 1, d, amt, r2(paid))
        }
    }

    /** The next date money is due back and how much is due then, or null when nothing is left. */
    fun nextDue(l: Lending, today: LocalDate = LocalDate.now()): Pair<LocalDate, Double>? {
        if (remaining(l, today) < 0.005) return null
        if (l.isInstalments) {
            val next = schedule(l, today).firstOrNull { !it.isPaid } ?: return null
            return next.date to next.left
        }
        val due = l.dueDate ?: return null
        return LocalDate.ofEpochDay(due) to remaining(l, today)
    }

    /** Amount that should have been paid by today but wasn't. */
    fun overdueAmount(l: Lending, today: LocalDate = LocalDate.now()): Double {
        if (remaining(l, today) < 0.005) return 0.0
        return if (l.isInstalments) r2(schedule(l, today).filter { it.date.isBefore(today) }.sumOf { it.left })
        else if (l.dueDate != null && LocalDate.ofEpochDay(l.dueDate).isBefore(today)) remaining(l, today) else 0.0
    }

    fun status(l: Lending, today: LocalDate = LocalDate.now()): LoanStatus = when {
        remaining(l, today) < 0.005 -> LoanStatus.REPAID
        overdueAmount(l, today) > 0.005 -> LoanStatus.OVERDUE
        else -> LoanStatus.ACTIVE
    }

    fun daysOverdue(l: Lending, today: LocalDate = LocalDate.now()): Long {
        if (status(l, today) != LoanStatus.OVERDUE) return 0
        val first = if (l.isInstalments) schedule(l, today).firstOrNull { !it.isPaid && it.date.isBefore(today) }?.date
                    else l.dueDate?.let { LocalDate.ofEpochDay(it) }
        return first?.let { ChronoUnit.DAYS.between(it, today) } ?: 0
    }

    /** Days since the money was given, for loans still open. */
    fun daysOpen(l: Lending, today: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(LocalDate.ofEpochDay(l.dateGiven), today).coerceAtLeast(0)

    fun rateText(l: Lending): String {
        if (l.ratePct <= 0) return "No interest"
        val r = if (l.ratePct % 1.0 == 0.0) l.ratePct.toLong().toString() else "%.2f".format(java.util.Locale.ROOT, l.ratePct).trimEnd('0').trimEnd('.')
        return when (l.rateBasis) {
            RateBasis.FLAT -> "$r% flat"
            RateBasis.PER_MONTH -> "$r% a month"
            RateBasis.PER_YEAR -> "$r% a year"
        }
    }

    /** A reminder for the user's own phone: what is due, when. Null when no reminder is due today. */
    fun reminderFor(l: Lending, today: LocalDate, daysBefore: Int): String? {
        if (!l.reminders || l.settledOn != null) return null
        val (date, amount) = nextDue(l, today) ?: return null
        val gap = ChronoUnit.DAYS.between(today, date)
        val who = l.person
        val amt = Money.fmt(l.currency, amount)
        val verb = if (l.direction == Direction.LENT) "$who owes you" else "You owe $who"
        return when {
            gap == 0L -> "$verb $amt today"
            gap > 0 && gap == daysBefore.toLong() -> "$verb $amt " + if (gap == 1L) "tomorrow" else "in $gap days"
            gap < 0 -> {
                val late = -gap
                // Overdue: remind on day 1, 3, 7, then once a week.
                if (late == 1L || late == 3L || late == 7L || (late > 7 && late % 7 == 0L))
                    "$verb ${Money.fmt(l.currency, overdueAmount(l, today))}, $late ${if (late == 1L) "day" else "days"} overdue" else null
            }
            else -> null
        }
    }

    /** A polite message the user can send the borrower themselves (WhatsApp or SMS). */
    fun borrowerMessage(l: Lending, today: LocalDate = LocalDate.now()): String {
        val left = Money.fmt(l.currency, remaining(l, today))
        val paid = repaidSum(l)
        val next = nextDue(l, today)
        val given = LocalDate.ofEpochDay(l.dateGiven).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH))
        val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH)
        val sb = StringBuilder("Hi ${l.person.split(' ').first()}, a gentle reminder about the ${Money.fmt(l.currency, l.principal)} from $given.")
        if (next != null) {
            val (d, a) = next
            sb.append(if (d.isBefore(today)) " ${Money.fmt(l.currency, overdueAmount(l, today))} was due on ${d.format(fmt)}."
                      else " ${Money.fmt(l.currency, a)} is due on ${d.format(fmt)}.")
        }
        if (paid > 0) sb.append(" Received so far: ${Money.fmt(l.currency, paid)}.")
        sb.append(" Remaining: $left. Thank you!")
        return sb.toString()
    }

    fun close(a: Double, b: Double) = abs(a - b) < 0.01
}

/** Totals for the Loans summary, in rupees. Amounts in other currencies use the rates the user set. */
data class LendingSummary(val count: Int, val given: Double, val repaid: Double, val outstanding: Double, val interest: Double, val overdue: Int) {
    val fractionRepaid: Double get() = if (repaid + outstanding <= 0) 0.0 else repaid / (repaid + outstanding)
}

fun summarize(list: List<Lending>, rates: Map<String, Double>, today: LocalDate = LocalDate.now()): LendingSummary {
    fun inr(l: Lending, x: Double) = x * (rates[l.currency] ?: 1.0)
    return LendingSummary(
        count = list.size,
        given = list.sumOf { inr(it, it.principal) },
        repaid = list.sumOf { inr(it, LoanMath.repaidSum(it)) },
        outstanding = list.sumOf { inr(it, LoanMath.remaining(it, today)) },
        interest = list.sumOf { inr(it, LoanMath.interest(it, today)) },
        overdue = list.count { LoanMath.status(it, today) == LoanStatus.OVERDUE },
    )
}
