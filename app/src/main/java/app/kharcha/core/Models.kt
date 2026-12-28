package app.kharcha.core

/** Plain data types. No Android imports here, so they can be unit tested on the JVM. */

enum class TxnType { EXPENSE, INCOME }

data class Txn(
    val id: String,
    val type: TxnType,
    /** Amount in INR (converted if entered in another currency). */
    val amount: Double,
    /** Amount as entered, in [currency]. */
    val origAmount: Double = amount,
    val currency: String = "INR",
    val categoryId: String,
    val merchant: String = "",
    val note: String = "",
    /** Day of the transaction as LocalDate.toEpochDay(). */
    val date: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val source: String = "manual",
    val account: String = "",
    val bank: String = "",
)

data class Category(
    val id: String,
    val name: String,
    /** "expense", "income" or "both" */
    val kind: String = "expense",
    val color: Int = 0,
)

/** Monthly spending limit for one category. */
data class Budget(val id: String, val categoryId: String, val limit: Double)

data class Goal(
    val id: String,
    val name: String,
    val target: Double,
    val saved: Double = 0.0,
    /** Target date as epoch day, or null for none. */
    val targetDate: Long? = null,
)

data class Loan(
    val id: String,
    val name: String,
    val lender: String = "",
    val principal: Double,
    /** Yearly interest rate in percent, e.g. 10.5 */
    val ratePct: Double,
    val tenureMonths: Int,
    val startDate: Long,
    val paidEmis: Int = 0,
)

data class SplitMember(val name: String, val share: Double, val settled: Boolean = false)

data class Split(
    val id: String,
    val title: String,
    val total: Double,
    val paidBy: String,
    val date: Long,
    val members: List<SplitMember>,
)

data class Settings(
    /** INR value of one unit of each currency, e.g. "USD" to 85.0 */
    val rates: Map<String, Double> = DEFAULT_RATES,
    /** Loan reminders: hour of the day (0-23) and how many days before a due date. */
    val reminderHour: Int = 9,
    val remindDaysBefore: Int = 1,
)

val DEFAULT_RATES = linkedMapOf(
    "INR" to 1.0, "USD" to 85.0, "EUR" to 89.0, "GBP" to 107.0, "AED" to 23.1,
    "SGD" to 63.0, "SAR" to 22.6, "AUD" to 53.0, "CAD" to 60.0, "JPY" to 0.55,
)

data class AppData(
    val txns: List<Txn> = emptyList(),
    val categories: List<Category> = DEFAULT_CATEGORIES,
    val budgets: List<Budget> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val loans: List<Loan> = emptyList(),
    val splits: List<Split> = emptyList(),
    val lendings: List<Lending> = emptyList(),
    val settings: Settings = Settings(),
)

val DEFAULT_CATEGORIES: List<Category> = listOf(
    Category("food", "Food & dining", "expense", 0),
    Category("groceries", "Groceries", "expense", 1),
    Category("transport", "Transport", "expense", 2),
    Category("fuel", "Fuel", "expense", 3),
    Category("shopping", "Shopping", "expense", 4),
    Category("bills", "Bills & utilities", "expense", 5),
    Category("recharge", "Mobile & internet", "expense", 6),
    Category("rent", "Rent", "expense", 7),
    Category("emi", "Loan & EMI", "expense", 8),
    Category("health", "Health", "expense", 9),
    Category("education", "Education", "expense", 10),
    Category("entertainment", "Entertainment", "expense", 11),
    Category("travel", "Travel", "expense", 12),
    Category("personal", "Personal care", "expense", 13),
    Category("family", "Family & gifts", "expense", 14),
    Category("invest", "Savings & investments", "expense", 15),
    Category("transfer", "Transfers", "both", 16),
    Category("other", "Other", "both", 17),
    Category("salary", "Salary", "income", 18),
    Category("business", "Business income", "income", 19),
    Category("refund", "Refunds & cashback", "income", 20),
    Category("interest", "Interest", "income", 21),
    Category("other_income", "Other income", "income", 22),
)
