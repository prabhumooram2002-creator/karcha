@file:OptIn(ExperimentalMaterial3Api::class)

package app.kharcha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kharcha.core.*
import app.kharcha.data.Store
import java.time.LocalDate
import java.time.YearMonth

@Composable
private fun Screen(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp), content = content)
}

@Composable
private fun BigFigure(label: String, value: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color? = null) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------- Home ----------------

@Composable
fun HomeScreen(data: AppData, month: YearMonth, onMonth: (YearMonth) -> Unit, onEdit: (Txn) -> Unit, onSeeAll: () -> Unit, onLoans: () -> Unit = {}) {
    val cats = data.categories.associateBy { it.id }
    val list = Stats.inMonth(data.txns, month)
    val spent = Stats.spent(list); val earned = Stats.earned(list)
    Screen {
        MonthBar(month, onMonth)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)) {
            Column(Modifier.padding(20.dp)) {
                Text("Spent this month", style = MaterialTheme.typography.labelLarge)
                Text(Money.inr(spent), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.height(12.dp))
                Row {
                    Column(Modifier.weight(1f)) {
                        Text("Income", style = MaterialTheme.typography.labelMedium); Text(Money.inr(earned), fontWeight = FontWeight.SemiBold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Left over", style = MaterialTheme.typography.labelMedium); Text(Money.inr(earned - spent), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (data.budgets.isNotEmpty()) {
            SectionTitle("Budgets")
            AppCard {
                data.budgets.sortedByDescending { Stats.budgetUse(it, data.txns, month) }.take(4).forEach { b ->
                    val c = cats[b.categoryId]
                    val used = Stats.budgetSpent(b, data.txns, month)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(c?.name ?: "Category", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${Money.inr(used, false)} / ${Money.inr(b.limit, false)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Bar(used / b.limit, paletteColor(c?.color ?: 0), Modifier.padding(top = 4.dp, bottom = 4.dp))
                }
            }
        }
        val today = LocalDate.now()
        val coming = data.lendings.mapNotNull { l -> LoanMath.nextDue(l, today)?.let { l to it } }
            .filter { (_, d) -> !d.first.isAfter(today.plusDays(7)) }.sortedBy { it.second.first }
        if (coming.isNotEmpty()) {
            SectionTitle("Loans due this week", action = { TextButton(onClick = onLoans) { Text("All loans") } })
            AppCard {
                coming.take(5).forEach { (l, d) ->
                    val late = d.first.isBefore(today)
                    Row(Modifier.fillMaxWidth().clickable(onClick = onLoans).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(l.person, 32); Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text((if (l.direction == Direction.LENT) "" else "To ") + l.person, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (late) "Overdue since ${d.first.format(ShortDayFmt)}" else d.first.format(ShortDayFmt), style = MaterialTheme.typography.bodySmall,
                                color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(Money.fmt(l.currency, if (late) LoanMath.overdueAmount(l, today) else d.second), fontWeight = FontWeight.SemiBold,
                            color = if (l.direction == Direction.LENT) IncomeColor else ExpenseColor)
                    }
                }
            }
        }
        val dueSoon = data.loans.mapNotNull { l -> Stats.nextEmiDate(l)?.let { l to it } }.sortedBy { it.second }.take(3)
        if (dueSoon.isNotEmpty()) {
            SectionTitle("Next bank EMIs")
            AppCard {
                dueSoon.forEach { (l, d) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(l.name); Text(d.format(ShortDayFmt), style = MaterialTheme.typography.bodySmall,
                                color = if (d.isBefore(LocalDate.now())) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(Money.inr(Money.emi(l.principal, l.ratePct, l.tenureMonths)), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        SectionTitle("Recent", action = { TextButton(onClick = onSeeAll) { Text("See all") } })
        AppCard {
            val recent = list.sortedWith(compareByDescending<Txn> { it.date }.thenByDescending { it.createdAt }).take(8)
            if (recent.isEmpty()) EmptyNote("Nothing logged for this month yet. Tap + to add an expense or income.")
            recent.forEach { TxnRow(it, cats) { onEdit(it) } }
        }
    }
}

// ---------------- History ----------------

@Composable
fun HistoryScreen(data: AppData, onEdit: (Txn) -> Unit) {
    val cats = data.categories.associateBy { it.id }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var catFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val q = query.trim().lowercase()
    val shown = data.txns.filter { t ->
        (filter == "all" || (filter == "expense" && t.type == TxnType.EXPENSE) || (filter == "income" && t.type == TxnType.INCOME)) &&
            (catFilter == null || t.categoryId == catFilter) &&
            (q.isEmpty() || t.merchant.lowercase().contains(q) || t.note.lowercase().contains(q) ||
                (cats[t.categoryId]?.name?.lowercase()?.contains(q) == true) || Money.inr(t.amount).contains(q))
    }.sortedWith(compareByDescending<Txn> { it.date }.thenByDescending { it.createdAt })
    val groups = shown.groupBy { it.date }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
            placeholder = { Text("Search shop, note, category or amount") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") } })
        Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("all" to "All", "expense" to "Expenses", "income" to "Income").forEach { (k, v) ->
                FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(v) })
            }
        }
        Picker("Category", listOf<Category?>(null) + data.categories, catFilter?.let { cats[it] }, { it?.name ?: "All categories" }, { catFilter = it?.id })
        Text("${shown.size} entries · spent ${Money.inr(Stats.spent(shown))} · income ${Money.inr(Stats.earned(shown))}",
            Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 96.dp)) {
            if (shown.isEmpty()) item { EmptyNote("No entries match.") }
            groups.forEach { (day, rows) ->
                item(key = "h$day") {
                    Text(LocalDate.ofEpochDay(day).format(ShortDayFmt), Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                items(rows, key = { it.id }) { t -> TxnRow(t, cats) { onEdit(t) } }
            }
        }
    }
}

// ---------------- Plan: budgets, goals, loans, splits ----------------

@Composable
fun PlanScreen(data: AppData, month: YearMonth, initialTab: Int = 0, onMonth: (YearMonth) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val tabs = listOf("Budgets", "Goals")
    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
        }
        when (tab) {
            0 -> BudgetsTab(data, month, onMonth)
            else -> GoalsTab(data)
        }
    }
}

@Composable
private fun AddButton(text: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text(text)
    }
}

@Composable
private fun BudgetsTab(data: AppData, month: YearMonth, onMonth: (YearMonth) -> Unit) {
    var editing by remember { mutableStateOf<Budget?>(null) }
    var adding by remember { mutableStateOf(false) }
    val cats = data.categories.associateBy { it.id }
    Screen {
        MonthBar(month, onMonth)
        val total = data.budgets.sumOf { it.limit }
        val used = data.budgets.sumOf { Stats.budgetSpent(it, data.txns, month) }
        if (data.budgets.isNotEmpty()) AppCard {
            Row { BigFigure("Budgeted", Money.inr(total, false), Modifier.weight(1f)); BigFigure("Used", Money.inr(used, false), Modifier.weight(1f)) }
            Bar(if (total > 0) used / total else 0.0, MaterialTheme.colorScheme.primary, Modifier.padding(top = 10.dp), 10)
        }
        AddButton("Add a budget") { adding = true }
        if (data.budgets.isEmpty()) EmptyNote("Set a monthly limit for any category, as many as you like.")
        data.budgets.sortedBy { cats[it.categoryId]?.name ?: "" }.forEach { b ->
            val c = cats[b.categoryId]; val spent = Stats.budgetSpent(b, data.txns, month); val f = spent / b.limit
            AppCard(Modifier.clickable { editing = b }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(paletteColor(c?.color ?: 0)); Spacer(Modifier.width(8.dp))
                    Text(c?.name ?: "Category", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${(f * 100).toInt()}%", color = if (f > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Bar(f, paletteColor(c?.color ?: 0), Modifier.padding(vertical = 8.dp), 10)
                val left = b.limit - spent
                Text(if (left >= 0) "${Money.inr(spent)} spent · ${Money.inr(left)} left of ${Money.inr(b.limit)}"
                     else "${Money.inr(-left)} over a ${Money.inr(b.limit)} budget", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (adding) BudgetEditor(null, data) { adding = false }
    editing?.let { BudgetEditor(it, data) { editing = null } }
}

@Composable
private fun GoalsTab(data: AppData) {
    var editing by remember { mutableStateOf<Goal?>(null) }
    var adding by remember { mutableStateOf(false) }
    var money by remember { mutableStateOf<Goal?>(null) }
    Screen {
        AddButton("Add a savings goal") { adding = true }
        if (data.goals.isEmpty()) EmptyNote("Save towards a phone, a trip or an emergency fund. Add as many goals as you like.")
        data.goals.forEach { g ->
            val f = if (g.target > 0) g.saved / g.target else 0.0
            AppCard(Modifier.clickable { editing = g }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${(f * 100).toInt().coerceAtMost(100)}%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
                Bar(f.coerceAtMost(1.0), MaterialTheme.colorScheme.secondary, Modifier.padding(vertical = 8.dp), 10)
                Text("${Money.inr(g.saved)} of ${Money.inr(g.target)}", style = MaterialTheme.typography.bodyMedium)
                g.targetDate?.let { td ->
                    val per = Stats.goalMonthly(g, LocalDate.now())
                    Text("By ${dayText(td)}" + (per?.takeIf { g.saved < g.target }?.let { " · save ${Money.inr(it)} a month" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (g.saved >= g.target) Text("Goal reached", color = IncomeColor, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { money = g }) { Text("Add or take out money") }
            }
        }
    }
    if (adding) GoalEditor(null) { adding = false }
    editing?.let { GoalEditor(it) { editing = null } }
    money?.let { GoalMoneyDialog(it) { money = null } }
}

@Composable
fun EmiSection(data: AppData) {
    var editing by remember { mutableStateOf<Loan?>(null) }
    var adding by remember { mutableStateOf(false) }
    var logEmi by rememberSaveable { mutableStateOf(true) }
    Column {
        val monthly = data.loans.filter { it.paidEmis < it.tenureMonths }.sumOf { Money.emi(it.principal, it.ratePct, it.tenureMonths) }
        val owed = data.loans.sumOf { Money.outstanding(it.principal, it.ratePct, it.tenureMonths, it.paidEmis) }
        if (data.loans.isNotEmpty()) AppCard {
            Row { BigFigure("EMIs a month", Money.inr(monthly, false), Modifier.weight(1f)); BigFigure("Still owed", Money.inr(owed, false), Modifier.weight(1f)) }
        }
        AddButton("Add a bank loan or EMI") { adding = true }
        if (data.loans.isEmpty()) EmptyNote("Track home, car, bike, education or phone EMIs with their monthly EMI worked out.")
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(logEmi, { logEmi = it }); Text("Log each EMI I mark as paid as an expense", style = MaterialTheme.typography.bodySmall)
        }
        data.loans.forEach { l ->
            val emi = Money.emi(l.principal, l.ratePct, l.tenureMonths)
            val next = Stats.nextEmiDate(l)
            AppCard(Modifier.clickable { editing = l }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(l.name, fontWeight = FontWeight.SemiBold)
                        if (l.lender.isNotBlank()) Text(l.lender, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Money.inr(emi), fontWeight = FontWeight.Bold)
                }
                Bar(l.paidEmis.toDouble() / l.tenureMonths, MaterialTheme.colorScheme.primary, Modifier.padding(vertical = 8.dp), 10)
                Text("${l.paidEmis} of ${l.tenureMonths} EMIs paid · ${Money.inr(Money.outstanding(l.principal, l.ratePct, l.tenureMonths, l.paidEmis))} left · ${l.ratePct}% a year",
                    style = MaterialTheme.typography.bodySmall)
                Text("Total interest: ${Money.inr(emi * l.tenureMonths - l.principal)}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (next != null) {
                        Text("Next: ${next.format(ShortDayFmt)}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                            color = if (next.isBefore(LocalDate.now())) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = {
                            Store.saveLoan(l.copy(paidEmis = l.paidEmis + 1))
                            if (logEmi) Store.saveTxn(Txn(Store.newId(), TxnType.EXPENSE, emi, categoryId = "emi", merchant = l.name,
                                note = "EMI ${l.paidEmis + 1} of ${l.tenureMonths}", date = next.toEpochDay(), source = "loan"))
                        }) { Text("Mark paid") }
                    } else Text("Fully paid", Modifier.weight(1f), color = IncomeColor, fontWeight = FontWeight.SemiBold)
                    if (l.paidEmis > 0) TextButton(onClick = { Store.saveLoan(l.copy(paidEmis = l.paidEmis - 1)) }) { Text("Undo") }
                }
            }
        }
    }
    if (adding) EmiEditor(null) { adding = false }
    editing?.let { EmiEditor(it) { editing = null } }
}

@Composable
fun SplitsTab(data: AppData) {
    var editing by remember { mutableStateOf<Split?>(null) }
    var adding by remember { mutableStateOf(false) }
    Screen {
        val owed = data.splits.filter { it.paidBy.equals("me", true) }.sumOf { Stats.splitOwed(it) }
        val iOwe = data.splits.filter { !it.paidBy.equals("me", true) }.sumOf { s -> s.members.filter { it.name.equals("me", true) && !it.settled }.sumOf { it.share } }
        if (data.splits.isNotEmpty()) AppCard {
            Row { BigFigure("Others owe you", Money.inr(owed, false), Modifier.weight(1f), IncomeColor); BigFigure("You owe", Money.inr(iOwe, false), Modifier.weight(1f), ExpenseColor) }
        }
        AddButton("Split a bill") { adding = true }
        if (data.splits.isEmpty()) EmptyNote("Split a dinner, trip or rent between friends. Call yourself \"Me\" so the app knows which share is yours.")
        data.splits.sortedByDescending { it.date }.forEach { s ->
            AppCard(Modifier.clickable { editing = s }) {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(s.title, fontWeight = FontWeight.SemiBold)
                        Text("${dayText(s.date)} · paid by ${s.paidBy}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Money.inr(s.total), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                s.members.forEachIndexed { i, m ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(m.settled, { v -> Store.saveSplit(s.copy(members = s.members.toMutableList().also { it[i] = m.copy(settled = v) })) })
                        Text(m.name, Modifier.weight(1f))
                        Text(Money.inr(m.share), color = if (m.settled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    }
                }
                val left = Stats.splitOwed(s)
                Text(if (left > 0) "${Money.inr(left)} still to settle (tick a name when paid)" else "All settled",
                    style = MaterialTheme.typography.bodySmall, color = if (left > 0) MaterialTheme.colorScheme.onSurfaceVariant else IncomeColor)
            }
        }
    }
    if (adding) SplitEditor(null) { adding = false }
    editing?.let { SplitEditor(it) { editing = null } }
}

// ---------------- Insights ----------------

@Composable
fun InsightsScreen(data: AppData, month: YearMonth, onMonth: (YearMonth) -> Unit) {
    val cats = data.categories.associateBy { it.id }
    val list = Stats.inMonth(data.txns, month)
    val spent = Stats.spent(list)
    val days = if (month == YearMonth.now()) LocalDate.now().dayOfMonth else month.lengthOfMonth()
    Screen {
        MonthBar(month, onMonth)
        AppCard {
            Row {
                BigFigure("Spent", Money.inr(spent, false), Modifier.weight(1f), ExpenseColor)
                BigFigure("Income", Money.inr(Stats.earned(list), false), Modifier.weight(1f), IncomeColor)
            }
            Spacer(Modifier.height(8.dp))
            BigFigure("Average a day", Money.inr(spent / days, false))
        }
        SectionTitle("Where it went")
        AppCard {
            val by = Stats.byCategory(list)
            if (by.isEmpty()) EmptyNote("No expenses this month.")
            val top = by.firstOrNull()?.second ?: 1.0
            by.forEach { (id, amt) ->
                val c = cats[id]
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(paletteColor(c?.color ?: 0)); Spacer(Modifier.width(8.dp))
                    Text(c?.name ?: id, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${Money.inr(amt, false)} · ${(amt / spent * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                }
                Bar(amt / top, paletteColor(c?.color ?: 0), Modifier.padding(top = 4.dp), 10)
            }
        }
        SectionTitle("Last 6 months")
        AppCard {
            val trend = Stats.trend(data.txns, month, 6)
            val max = trend.maxOf { maxOf(it.second, it.third) }.takeIf { it > 0 } ?: 1.0
            Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                trend.forEach { (_, s, e) ->
                    Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.width(12.dp).fillMaxHeight((s / max).toFloat().coerceAtLeast(0.01f)).clip(RoundedCornerShape(4.dp)).background(ExpenseColor))
                        Box(Modifier.width(12.dp).fillMaxHeight((e / max).toFloat().coerceAtLeast(0.01f)).clip(RoundedCornerShape(4.dp)).background(IncomeColor))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                trend.forEach { (m, _, _) -> Text(m.format(ShortMonthFmt), style = MaterialTheme.typography.labelSmall) }
            }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(ExpenseColor, 10); Text(" Spent   ", style = MaterialTheme.typography.labelSmall)
                Dot(IncomeColor, 10); Text(" Income", style = MaterialTheme.typography.labelSmall)
            }
        }
        val merchants = Stats.topMerchants(list)
        if (merchants.isNotEmpty()) {
            SectionTitle("Top places you paid")
            AppCard {
                merchants.forEach { (m, a) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(m, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text(Money.inr(a), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
