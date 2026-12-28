package app.kharcha.data

import android.content.Context
import android.util.Log
import app.kharcha.core.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Holds all app data in memory and saves it to one JSON file in the app's private storage.
 * Nothing leaves the phone: there is no network permission in the manifest.
 */
object Store {
    private const val FILE = "kharcha.json"
    private var file: File? = null
    private val writer = Executors.newSingleThreadExecutor()
    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    fun newId(): String = UUID.randomUUID().toString()

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.applicationContext.filesDir, FILE)
        file = f
        if (f.exists()) {
            try { _data.value = Json.decode(f.readText()) } catch (e: Exception) {
                Log.e("Kharcha", "Could not read saved data", e)
                f.copyTo(File(f.parentFile, "$FILE.broken-${System.currentTimeMillis()}"), overwrite = true)
            }
        }
    }

    @Synchronized
    fun update(change: (AppData) -> AppData) {
        val next = change(_data.value)
        _data.value = next
        val f = file ?: return
        val text = Json.encode(next)
        writer.execute {
            try {
                val tmp = File(f.parentFile, "$FILE.tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(f)) { f.writeText(text); tmp.delete() }
            } catch (e: Exception) { Log.e("Kharcha", "Save failed", e) }
        }
    }

    fun replaceAll(d: AppData) = update { d }

    // Transactions
    fun saveTxn(t: Txn) = update { d -> d.copy(txns = d.txns.filterNot { it.id == t.id } + t) }
    fun deleteTxn(id: String) = update { d -> d.copy(txns = d.txns.filterNot { it.id == id }) }

    // Categories
    fun saveCategory(c: Category) = update { d -> d.copy(categories = d.categories.map { if (it.id == c.id) c else it }.let { if (it.any { x -> x.id == c.id }) it else it + c }) }
    fun deleteCategory(id: String) = update { d ->
        // Entries in a removed category move to "Other" so nothing is lost.
        val fallback = if (d.categories.find { it.id == id }?.kind == "income") "other_income" else "other"
        d.copy(
            categories = d.categories.filterNot { it.id == id },
            txns = d.txns.map { if (it.categoryId == id) it.copy(categoryId = fallback) else it },
            budgets = d.budgets.filterNot { it.categoryId == id },
        )
    }

    // Budgets, goals, loans, splits
    fun saveBudget(b: Budget) = update { d -> d.copy(budgets = d.budgets.filterNot { it.id == b.id || it.categoryId == b.categoryId } + b) }
    fun deleteBudget(id: String) = update { d -> d.copy(budgets = d.budgets.filterNot { it.id == id }) }
    fun saveGoal(g: Goal) = update { d -> d.copy(goals = d.goals.filterNot { it.id == g.id } + g) }
    fun deleteGoal(id: String) = update { d -> d.copy(goals = d.goals.filterNot { it.id == id }) }
    fun saveLoan(l: Loan) = update { d -> d.copy(loans = d.loans.filterNot { it.id == l.id } + l) }
    fun deleteLoan(id: String) = update { d -> d.copy(loans = d.loans.filterNot { it.id == id }) }
    fun saveSplit(s: Split) = update { d -> d.copy(splits = d.splits.filterNot { it.id == s.id } + s) }
    fun deleteSplit(id: String) = update { d -> d.copy(splits = d.splits.filterNot { it.id == id }) }

    fun saveLending(l: Lending) = update { d -> d.copy(lendings = d.lendings.filterNot { it.id == l.id } + l) }
    fun deleteLending(id: String) = update { d -> d.copy(lendings = d.lendings.filterNot { it.id == id }) }
    fun addRepayment(loanId: String, r: Repayment) = update { d ->
        d.copy(lendings = d.lendings.map { if (it.id == loanId) it.copy(repayments = it.repayments + r) else it })
    }
    fun deleteRepayment(loanId: String, repaymentId: String) = update { d ->
        d.copy(lendings = d.lendings.map { if (it.id == loanId) it.copy(repayments = it.repayments.filterNot { r -> r.id == repaymentId }) else it })
    }

    fun setSettings(s: Settings) = update { d -> d.copy(settings = s) }
}
