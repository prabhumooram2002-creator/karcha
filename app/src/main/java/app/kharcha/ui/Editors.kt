@file:OptIn(ExperimentalMaterial3Api::class)

package app.kharcha.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.kharcha.core.*
import app.kharcha.data.Store
import java.time.LocalDate
import java.util.Locale

private fun num(d: Double): String = if (d == 0.0) "" else if (d % 1.0 == 0.0) d.toLong().toString() else "%.2f".format(Locale.ROOT, d)

/** Shared frame for every add/edit dialog: scrolling body, Save, Cancel and an optional Delete. */
@Composable
fun EditorDialog(title: String, onDismiss: () -> Unit, onSave: () -> Boolean, onDelete: (() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp), content = body) },
        confirmButton = { TextButton(onClick = { if (onSave()) onDismiss() }) { Text("Save") } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
    if (confirmDelete && onDelete != null) ConfirmDialog("Delete this?", "This can't be undone.", "Delete", { onDelete(); onDismiss() }, { confirmDelete = false })
}

@Composable
fun TxnEditor(initial: Txn?, data: AppData, onDismiss: () -> Unit) {
    var type by remember { mutableStateOf(initial?.type ?: TxnType.EXPENSE) }
    var amount by remember { mutableStateOf(initial?.let { num(it.origAmount) } ?: "") }
    var currency by remember { mutableStateOf(initial?.currency ?: "INR") }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: "food") }
    var merchant by remember { mutableStateOf(initial?.merchant ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now().toEpochDay()) }
    var error by remember { mutableStateOf(false) }

    val kind = if (type == TxnType.EXPENSE) "expense" else "income"
    val cats = data.categories.filter { it.kind == kind || it.kind == "both" }
    val catId = if (cats.any { it.id == categoryId }) categoryId else cats.firstOrNull()?.id ?: "other"
    val rate = data.settings.rates[currency] ?: 1.0

    EditorDialog(
        title = if (initial == null) "Add entry" else "Edit entry",
        onDismiss = onDismiss,
        onSave = {
            val a = Money.parse(amount)
            if (a == null || a <= 0) { error = true; false } else {
                Store.saveTxn(Txn(initial?.id ?: Store.newId(), type, a * rate, a, currency, catId, merchant.trim(), note.trim(), date,
                    initial?.createdAt ?: System.currentTimeMillis(), initial?.source ?: "manual", initial?.account ?: "", initial?.bank ?: ""))
                true
            }
        },
        onDelete = initial?.let { { Store.deleteTxn(it.id) } },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = type == TxnType.EXPENSE, onClick = { type = TxnType.EXPENSE }, label = { Text("Expense") })
            FilterChip(selected = type == TxnType.INCOME, onClick = { type = TxnType.INCOME }, label = { Text("Income") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            NumberField("Amount", amount, { amount = it; error = false }, Modifier.weight(1.6f), isError = error)
            Picker("Currency", data.settings.rates.keys.toList(), currency, { it }, { currency = it }, Modifier.weight(1f))
        }
        if (currency != "INR") {
            val a = Money.parse(amount) ?: 0.0
            Text("= ${Money.inr(a * rate)} at ₹${num(rate)} per $currency (change rates in More)", style = MaterialTheme.typography.bodySmall)
        }
        if (error) Text("Enter an amount above zero", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Picker("Category", cats, cats.find { it.id == catId }, { it.name }, { categoryId = it.id })
        TextInput(if (type == TxnType.EXPENSE) "Paid to (shop, person)" else "Received from", merchant, { merchant = it })
        TextInput("Note", note, { note = it })
        DateField("Date", date, { date = it })
    }
}

@Composable
fun CategoryEditor(initial: Category?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var kind by remember { mutableStateOf(initial?.kind ?: "expense") }
    var color by remember { mutableStateOf(initial?.color ?: (0..22).random()) }
    var error by remember { mutableStateOf(false) }
    val kinds = listOf("expense" to "Expense", "income" to "Income", "both" to "Both")
    EditorDialog(
        title = if (initial == null) "New category" else "Edit category",
        onDismiss = onDismiss,
        onSave = {
            if (name.isBlank()) { error = true; false } else {
                Store.saveCategory(Category(initial?.id ?: Store.newId(), name.trim(), kind, color)); true
            }
        },
        onDelete = initial?.let { c -> { Store.deleteCategory(c.id) } },
    ) {
        OutlinedTextField(name, { name = it; error = false }, label = { Text("Name") }, singleLine = true, isError = error, modifier = Modifier.fillMaxWidth())
        Picker("Used for", kinds, kinds.find { it.first == kind }, { it.second }, { kind = it.first })
        Text("Colour", style = MaterialTheme.typography.labelMedium)
        ColorChooser(color) { color = it }
        if (initial != null) Text("Deleting moves its entries to Other.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun BudgetEditor(initial: Budget?, data: AppData, onDismiss: () -> Unit) {
    val cats = data.categories.filter { it.kind != "income" }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: cats.firstOrNull()?.id ?: "other") }
    var limit by remember { mutableStateOf(initial?.let { num(it.limit) } ?: "") }
    var error by remember { mutableStateOf(false) }
    EditorDialog(
        title = if (initial == null) "New budget" else "Edit budget",
        onDismiss = onDismiss,
        onSave = {
            val l = Money.parse(limit)
            if (l == null || l <= 0) { error = true; false } else { Store.saveBudget(Budget(initial?.id ?: Store.newId(), categoryId, l)); true }
        },
        onDelete = initial?.let { b -> { Store.deleteBudget(b.id) } },
    ) {
        Picker("Category", cats, cats.find { it.id == categoryId }, { it.name }, { categoryId = it.id })
        NumberField("Monthly limit (₹)", limit, { limit = it; error = false }, isError = error)
        Text("One budget per category. It resets every month.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun GoalEditor(initial: Goal?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var target by remember { mutableStateOf(initial?.let { num(it.target) } ?: "") }
    var saved by remember { mutableStateOf(initial?.let { num(it.saved) } ?: "") }
    var date by remember { mutableStateOf(initial?.targetDate) }
    var error by remember { mutableStateOf(false) }
    EditorDialog(
        title = if (initial == null) "New savings goal" else "Edit goal",
        onDismiss = onDismiss,
        onSave = {
            val t = Money.parse(target); val s = if (saved.isBlank()) 0.0 else Money.parse(saved)
            if (name.isBlank() || t == null || t <= 0 || s == null || s < 0) { error = true; false }
            else { Store.saveGoal(Goal(initial?.id ?: Store.newId(), name.trim(), t, s, date)); true }
        },
        onDelete = initial?.let { g -> { Store.deleteGoal(g.id) } },
    ) {
        TextInput("Goal name", name, { name = it; error = false })
        NumberField("Target amount (₹)", target, { target = it; error = false })
        NumberField("Saved so far (₹)", saved, { saved = it; error = false })
        DateField("Target date", date, { date = it })
        if (date != null) TextButton(onClick = { date = null }) { Text("Remove date") }
        if (error) Text("Add a name and a target above zero", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun GoalMoneyDialog(goal: Goal, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var withdraw by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    EditorDialog(
        title = goal.name,
        onDismiss = onDismiss,
        onSave = {
            val a = Money.parse(amount)
            if (a == null || a <= 0) { error = true; false } else {
                Store.saveGoal(goal.copy(saved = (goal.saved + if (withdraw) -a else a).coerceAtLeast(0.0))); true
            }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !withdraw, onClick = { withdraw = false }, label = { Text("Add money") })
            FilterChip(selected = withdraw, onClick = { withdraw = true }, label = { Text("Take out") })
        }
        NumberField("Amount (₹)", amount, { amount = it; error = false }, isError = error)
    }
}

@Composable
fun LoanEditor(initial: Loan?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var lender by remember { mutableStateOf(initial?.lender ?: "") }
    var principal by remember { mutableStateOf(initial?.let { num(it.principal) } ?: "") }
    var rate by remember { mutableStateOf(initial?.let { num(it.ratePct) } ?: "") }
    var months by remember { mutableStateOf(initial?.tenureMonths?.toString() ?: "") }
    var paid by remember { mutableStateOf(initial?.paidEmis?.toString() ?: "0") }
    var start by remember { mutableStateOf(initial?.startDate ?: LocalDate.now().toEpochDay()) }
    var error by remember { mutableStateOf(false) }
    val p = Money.parse(principal); val r = if (rate.isBlank()) 0.0 else Money.parse(rate); val n = months.toIntOrNull()
    EditorDialog(
        title = if (initial == null) "New loan or EMI" else "Edit loan",
        onDismiss = onDismiss,
        onSave = {
            val paidN = paid.toIntOrNull() ?: 0
            if (name.isBlank() || p == null || p <= 0 || r == null || r < 0 || n == null || n <= 0 || paidN < 0) { error = true; false }
            else { Store.saveLoan(Loan(initial?.id ?: Store.newId(), name.trim(), lender.trim(), p, r, n, start, paidN.coerceAtMost(n))); true }
        },
        onDelete = initial?.let { l -> { Store.deleteLoan(l.id) } },
    ) {
        TextInput("Name (e.g. Bike loan, Phone EMI)", name, { name = it; error = false })
        TextInput("Lender", lender, { lender = it })
        NumberField("Loan amount (₹)", principal, { principal = it; error = false })
        NumberField("Interest rate (% a year, 0 for no-cost EMI)", rate, { rate = it; error = false })
        NumberField("Number of EMIs (months)", months, { months = it; error = false }, decimal = false)
        NumberField("EMIs already paid", paid, { paid = it; error = false }, decimal = false)
        DateField("First EMI date", start, { start = it })
        if (p != null && r != null && n != null && n > 0) Text("EMI: ${Money.inr(Money.emi(p, r, n))} a month", style = MaterialTheme.typography.titleSmall)
        if (error) Text("Check the name, amount, rate and number of EMIs", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun SplitEditor(initial: Split?, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var total by remember { mutableStateOf(initial?.let { num(it.total) } ?: "") }
    var paidBy by remember { mutableStateOf(initial?.paidBy ?: "Me") }
    var people by remember { mutableStateOf(initial?.members?.joinToString(", ") { it.name } ?: "Me, ") }
    var custom by remember { mutableStateOf(initial?.members?.let { ms -> ms.map { it.share }.distinct().size > 1 } ?: false) }
    var shares by remember { mutableStateOf(initial?.members?.joinToString(", ") { num(it.share) } ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now().toEpochDay()) }
    var logMine by remember { mutableStateOf(initial == null) }
    var error by remember { mutableStateOf("") }
    val names = people.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    EditorDialog(
        title = if (initial == null) "Split a bill" else "Edit split",
        onDismiss = onDismiss,
        onSave = {
            val t = Money.parse(total)
            val s = if (custom) shares.split(",").map { Money.parse(it.trim()) } else emptyList()
            when {
                title.isBlank() || t == null || t <= 0 -> { error = "Add a title and a total above zero"; false }
                names.size < 2 -> { error = "Add at least two people, separated by commas"; false }
                custom && (s.size != names.size || s.any { it == null }) -> { error = "Give one share for each person, in the same order"; false }
                custom && kotlin.math.abs(s.sumOf { it!! } - t) > 0.5 -> { error = "Shares add up to ${Money.inr(s.sumOf { it!! })}, not ${Money.inr(t)}"; false }
                else -> {
                    val old = initial?.members?.associateBy { it.name } ?: emptyMap()
                    val members = names.mapIndexed { i, n ->
                        val share = if (custom) s[i]!! else t / names.size
                        SplitMember(n, share, old[n]?.settled ?: (n == paidBy.trim()))
                    }
                    Store.saveSplit(Split(initial?.id ?: Store.newId(), title.trim(), t, paidBy.trim().ifBlank { "Me" }, date, members))
                    val mine = members.find { it.name.equals("me", ignoreCase = true) }
                    if (logMine && mine != null) Store.saveTxn(Txn(Store.newId(), TxnType.EXPENSE, mine.share, categoryId = "other",
                        merchant = title.trim(), note = "My share of a split", date = date, source = "split"))
                    true
                }
            }
        },
        onDelete = initial?.let { x -> { Store.deleteSplit(x.id) } },
    ) {
        TextInput("What was it? (e.g. Goa trip dinner)", title, { title = it; error = "" })
        NumberField("Total bill (₹)", total, { total = it; error = "" })
        TextInput("People, separated by commas", people, { people = it; error = "" }, singleLine = false)
        TextInput("Paid by", paidBy, { paidBy = it })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(custom, { custom = it }); Text("Unequal shares")
        }
        if (custom) TextInput("Shares in the same order, e.g. 500, 300, 200", shares, { shares = it; error = "" })
        else Money.parse(total)?.let { t -> if (names.isNotEmpty()) Text("${Money.inr(t / names.size)} each", style = MaterialTheme.typography.bodySmall) }
        DateField("Date", date, { date = it })
        if (initial == null) Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(logMine, { logMine = it }); Text("Also log my share (\"Me\") as an expense")
        }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}
