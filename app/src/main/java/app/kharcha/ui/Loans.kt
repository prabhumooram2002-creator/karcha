@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.kharcha.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.kharcha.core.*
import app.kharcha.data.Store
import java.time.LocalDate
import java.util.Locale

private val Amber = Color(0xFFF2A007)
private fun num(d: Double): String = if (d == 0.0) "" else if (d % 1.0 == 0.0) d.toLong().toString() else "%.2f".format(Locale.ROOT, d)

@Composable
fun statusColor(s: LoanStatus): Color = when (s) {
    LoanStatus.ACTIVE -> MaterialTheme.colorScheme.primary
    LoanStatus.OVERDUE -> MaterialTheme.colorScheme.error
    LoanStatus.REPAID -> IncomeColor
}

fun statusText(s: LoanStatus): String = when (s) { LoanStatus.ACTIVE -> "Active"; LoanStatus.OVERDUE -> "Overdue"; LoanStatus.REPAID -> "Repaid" }

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
        options.forEachIndexed { i, t ->
            val on = i == selected
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                .clickable { onSelect(i) }, contentAlignment = Alignment.Center) {
                Text(t, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun Avatar(name: String, size: Int = 44) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(paletteColor(name.trim().lowercase().hashCode())), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase().ifEmpty { "?" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size * 0.42).sp)
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Text(text, Modifier.clip(RoundedCornerShape(50)).border(1.dp, color, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
        color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Donut(fraction: Double, modifier: Modifier = Modifier) {
    val track = Amber
    val fill = IncomeColor
    Box(modifier.size(120.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val w = 18.dp.toPx()
            val s = Size(size.width - w, size.height - w)
            val tl = androidx.compose.ui.geometry.Offset(w / 2, w / 2)
            drawArc(track, 0f, 360f, false, tl, s, style = Stroke(w))
            if (fraction > 0) drawArc(fill, -90f, (360 * fraction.coerceIn(0.0, 1.0)).toFloat(), false, tl, s, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(fraction * 100).toInt()}%", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("repaid", style = MaterialTheme.typography.labelSmall)
        }
    }
}

// ---------------- Loans screen ----------------

@Composable
fun LoansScreen(data: AppData, onAdd: (Direction) -> Unit) {
    var top by rememberSaveable { mutableIntStateOf(0) }
    var dir by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Segmented(listOf("Loans", "Splits"), top, { top = it }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        if (top == 1) { SplitsTab(data); return@Column }
        Segmented(listOf("Lent", "Borrowed"), dir, { dir = it }, Modifier.padding(horizontal = 16.dp))
        LendingList(data, if (dir == 0) Direction.LENT else Direction.BORROWED, onAdd)
    }
}

@Composable
private fun LendingList(data: AppData, direction: Direction, onAdd: (Direction) -> Unit) {
    val today = LocalDate.now()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var byPerson by rememberSaveable { mutableStateOf(false) }
    var open by remember { mutableStateOf<String?>(null) }
    var person by remember { mutableStateOf<String?>(null) }
    var paying by remember { mutableStateOf<Lending?>(null) }
    val lent = direction == Direction.LENT
    val all = data.lendings.filter { it.direction == direction }
    val q = query.trim().lowercase()
    val shown = all.filter { l ->
        (q.isEmpty() || l.person.lowercase().contains(q) || l.contact.lowercase().contains(q) || l.notes.lowercase().contains(q)) &&
            (filter == null || LoanMath.status(l, today).name == filter)
    }.sortedWith(compareBy<Lending> { LoanMath.status(it, today).ordinal.let { o -> if (o == 1) 0 else if (o == 0) 1 else 2 } }
        .thenBy { LoanMath.nextDue(it, today)?.first ?: LocalDate.MAX }.thenByDescending { it.dateGiven })
    val sum = summarize(all, data.settings.rates, today)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 96.dp)) {
        Spacer(Modifier.height(8.dp))
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Donut(sum.fractionRepaid)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SumLine(if (lent) "Total lent" else "Total borrowed", Money.inr(sum.given, false), MaterialTheme.colorScheme.onSurface)
                    SumLine("Interest", Money.inr(sum.interest, false), Amber)
                    SumLine(if (lent) "Received" else "Paid back", Money.inr(sum.repaid, false), IncomeColor)
                    SumLine(if (lent) "Outstanding" else "You still owe", Money.inr(sum.outstanding, false), if (sum.outstanding > 0) Amber else IncomeColor)
                }
            }
            val longest = all.filter { LoanMath.status(it, today) != LoanStatus.REPAID }.maxByOrNull { LoanMath.daysOpen(it, today) }
            if (longest != null || sum.overdue > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Row {
                if (longest != null) Column(Modifier.weight(1f).clickable { open = longest.id }) {
                    Text("Longest open", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(longest.person, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val d = LoanMath.daysOpen(longest, today)
                    Text("$d ${if (d == 1L) "day" else "days"}", style = MaterialTheme.typography.bodySmall)
                }
                if (sum.overdue > 0) Column(Modifier.weight(1f).clickable { filter = LoanStatus.OVERDUE.name }) {
                    Text("Overdue", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${sum.overdue} ${if (sum.overdue == 1) "loan" else "loans"}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
            placeholder = { Text(if (lent) "Search by borrower" else "Search by lender") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") } })
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All ${all.size}") })
            LoanStatus.entries.forEach { s ->
                val n = all.count { LoanMath.status(it, today) == s }
                FilterChip(selected = filter == s.name, onClick = { filter = if (filter == s.name) null else s.name }, label = { Text("${statusText(s)} $n") })
            }
            FilterChip(selected = byPerson, onClick = { byPerson = !byPerson }, label = { Text("By person") })
        }
        if (all.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (lent) "No money lent yet" else "Nothing borrowed yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(if (lent) "Record who you gave money to, the interest and when it's due. You'll get a reminder before each due date."
                     else "Record money you borrowed from people, with interest and due dates.",
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onAdd(direction) }) { Text(if (lent) "Record money lent" else "Record money borrowed") }
            }
        } else if (shown.isEmpty()) EmptyNote("No loans match.")
        if (byPerson) {
            shown.groupBy { it.person.trim().lowercase() }.values.sortedByDescending { g -> g.sumOf { LoanMath.remaining(it, today) * (data.settings.rates[it.currency] ?: 1.0) } }.forEach { g ->
                val name = g.first().person.trim()
                val left = g.sumOf { LoanMath.remaining(it, today) * (data.settings.rates[it.currency] ?: 1.0) }
                val overdue = g.any { LoanMath.status(it, today) == LoanStatus.OVERDUE }
                AppCard(Modifier.clickable { person = name.lowercase() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(name); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.SemiBold)
                            Text("${g.size} ${if (g.size == 1) "loan" else "loans"}" + if (overdue) " · overdue" else "", style = MaterialTheme.typography.bodySmall,
                                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.inr(left), fontWeight = FontWeight.Bold, color = if (left > 0) Amber else IncomeColor)
                            Text("left", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else shown.forEach { l -> LendingCard(l, today, { open = l.id }, { paying = l }) }

        if (direction == Direction.BORROWED) {
            SectionTitle("Bank loans and EMIs")
            EmiSection(data)
        }
    }
    open?.let { id -> data.lendings.find { it.id == id }?.let { LoanDetail(it, data) { open = null } } }
    person?.let { key -> PersonDialog(data.lendings.filter { it.direction == direction && it.person.trim().lowercase() == key }, data, { open = it }) { person = null } }
    paying?.let { l -> RepaymentDialog(l) { paying = null } }
}

@Composable
private fun SumLine(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Figure(label: String, value: String, color: Color, modifier: Modifier, align: Alignment.Horizontal = Alignment.Start) {
    Column(modifier, horizontalAlignment = align) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, color = color, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
    }
}

fun dueLine(l: Lending, today: LocalDate): String {
    val st = LoanMath.status(l, today)
    if (st == LoanStatus.REPAID) return if (l.settledOn != null && LoanMath.repaidSum(l) < LoanMath.totalDue(l, today) - 0.005) "Marked settled" else "Fully repaid"
    val next = LoanMath.nextDue(l, today) ?: return "No due date"
    val (d, amt) = next
    val dateText = d.format(DayFmt)
    if (st == LoanStatus.OVERDUE) {
        val days = LoanMath.daysOverdue(l, today)
        return "Overdue $days ${if (days == 1L) "day" else "days"} · ${Money.fmt(l.currency, LoanMath.overdueAmount(l, today))}"
    }
    if (l.isInstalments) {
        val n = LoanMath.schedule(l, today).firstOrNull { !it.isPaid }?.number ?: l.instalments
        return "Next $dateText · ${Money.fmt(l.currency, amt)} ($n of ${l.instalments})"
    }
    return "Due $dateText"
}

@Composable
fun LendingCard(l: Lending, today: LocalDate, onOpen: () -> Unit, onPay: () -> Unit) {
    val st = LoanMath.status(l, today)
    val c = l.currency
    AppCard(Modifier.clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(l.person); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(l.person, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                Text((if (l.direction == Direction.LENT) "Given " else "Taken ") + dayText(l.dateGiven), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Pill(statusText(st), statusColor(st))
        }
        Spacer(Modifier.height(10.dp))
        Row {
            Figure("Amount", Money.fmt(c, l.principal), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            Figure("Interest", "+" + Money.fmt(c, LoanMath.interest(l, today)), Amber, Modifier.weight(1f), Alignment.CenterHorizontally)
            Figure("Remaining", Money.fmt(c, LoanMath.remaining(l, today)), if (st == LoanStatus.REPAID) IncomeColor else statusColor(st), Modifier.weight(1f), Alignment.End)
        }
        Text("${LoanMath.rateText(l)} · Total ${Money.fmt(c, LoanMath.totalDue(l, today))}" + if (l.isInstalments) " · ${l.instalments} instalments" else "",
            Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).background(Amber.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        Bar(LoanMath.fractionRepaid(l, today), IncomeColor, Modifier.padding(vertical = 10.dp), 8)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dueLine(l, today), style = MaterialTheme.typography.bodySmall, color = if (st == LoanStatus.OVERDUE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${(LoanMath.fractionRepaid(l, today) * 100).toInt()}% repaid", style = MaterialTheme.typography.labelSmall)
            }
            if (st != LoanStatus.REPAID) {
                if (l.direction == Direction.LENT) RemindButton(l, today)
                TextButton(onClick = onPay) { Text(if (l.direction == Direction.LENT) "Got paid" else "Paid") }
            }
        }
    }
}

@Composable
fun RemindButton(l: Lending, today: LocalDate, label: String = "Remind") {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { menu = true }) { Text(label) }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            val msg = LoanMath.borrowerMessage(l, today)
            val phone = Contact.phone(l.contact)
            if (phone != null) {
                DropdownMenuItem(text = { Text("WhatsApp") }, onClick = { menu = false; Actions.whatsApp(ctx, phone, msg) })
                DropdownMenuItem(text = { Text("SMS") }, onClick = { menu = false; Actions.sms(ctx, phone, msg) })
                DropdownMenuItem(text = { Text("Call") }, onClick = { menu = false; Actions.dial(ctx, phone) })
            }
            DropdownMenuItem(text = { Text("Other apps") }, onClick = { menu = false; Actions.share(ctx, msg) })
        }
    }
}

/** Reads a phone number out of the contact field. Returns digits with a country code, or null. */
object Contact {
    fun phone(contact: String): String? {
        if (contact.contains('@')) return null
        val digits = contact.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91" + digits.drop(1)
            digits.length in 11..15 -> digits
            else -> null
        }
    }
}

// ---------------- Full-screen dialogs ----------------

@Composable
fun FullDialog(title: String, onDismiss: () -> Unit, action: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Close") }
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    action?.invoke()
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            }
        }
    }
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) }) }
    }
}

@Composable
private fun Label(t: String) = Text(t, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun LoanEditor(initial: Lending?, startDirection: Direction, data: AppData, onDismiss: () -> Unit) {
    var direction by remember { mutableStateOf(initial?.direction ?: startDirection) }
    var person by remember { mutableStateOf(initial?.person ?: "") }
    var contact by remember { mutableStateOf(initial?.contact ?: "") }
    var amount by remember { mutableStateOf(initial?.let { num(it.principal) } ?: "") }
    var currency by remember { mutableStateOf(initial?.currency ?: "INR") }
    var given by remember { mutableStateOf(initial?.dateGiven ?: LocalDate.now().toEpochDay()) }
    var due by remember { mutableStateOf(initial?.dueDate) }
    var rate by remember { mutableStateOf(initial?.let { num(it.ratePct) } ?: "") }
    var basis by remember { mutableStateOf(initial?.rateBasis ?: RateBasis.PER_MONTH) }
    var instal by remember { mutableStateOf(initial?.isInstalments ?: false) }
    var count by remember { mutableStateOf(initial?.instalments?.takeIf { it > 1 }?.toString() ?: "") }
    var freq by remember { mutableStateOf(initial?.frequency ?: Frequency.MONTHLY) }
    var first by remember { mutableStateOf(initial?.firstDue) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var remind by remember { mutableStateOf(initial?.reminders ?: true) }
    var error by remember { mutableStateOf("") }

    val p = Money.parse(amount)
    val r = if (rate.isBlank()) 0.0 else Money.parse(rate)
    val n = if (instal) count.toIntOrNull() else 1
    val firstDay = first ?: LoanMath.defaultFirstDue(given, freq)
    fun build(): Lending? {
        if (p == null || p <= 0 || r == null || r < 0 || n == null || n < 1) return null
        return Lending(initial?.id ?: Store.newId(), direction, person.trim(), contact.trim(), p, currency, given,
            if (instal) null else due, r, basis, n, freq, if (instal) firstDay else null, initial?.repayments ?: emptyList(),
            notes.trim(), remind, initial?.settledOn, initial?.createdAt ?: System.currentTimeMillis())
    }
    fun save(): Boolean {
        val l = build()
        error = when {
            person.isBlank() -> "Add the person's name"
            p == null || p <= 0 -> "Enter an amount above zero"
            r == null || r < 0 -> "Check the interest rate"
            instal && (n == null || n < 2) -> "Enter 2 or more instalments"
            !instal && due != null && due!! < given -> "The due date is before the date given"
            instal && firstDay < given -> "The first instalment is before the date given"
            else -> ""
        }
        if (error.isNotEmpty() || l == null) return false
        Store.saveLending(l); Actions.reschedule()
        if (l.reminders && !Actions.notificationsAllowed()) Actions.askNotifications()
        return true
    }

    FullDialog(if (initial == null) "Record a loan" else "Edit loan", onDismiss, action = { TextButton(onClick = { if (save()) onDismiss() }) { Text("Save", fontWeight = FontWeight.Bold) } }) {
        Segmented(listOf("I lent", "I borrowed"), if (direction == Direction.LENT) 0 else 1, { direction = if (it == 0) Direction.LENT else Direction.BORROWED })
        OutlinedTextField(person, { person = it; error = "" }, Modifier.fillMaxWidth(), label = { Text(if (direction == Direction.LENT) "Borrower's name" else "Lender's name") }, singleLine = true)
        OutlinedTextField(contact, { contact = it }, Modifier.fillMaxWidth(), label = { Text("Phone or email (for reminders)") }, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone))
        NumberField("Amount (${Money.symbol(currency)})", amount, { amount = it; error = "" })
        Label("Currency")
        ChipRow(data.settings.rates.keys.toList(), currency, { "${Money.symbol(it)} $it".let { s -> if (Money.symbol(it) == it) it else s } }) { currency = it }
        DateField(if (direction == Direction.LENT) "Date given" else "Date taken", given, { given = it })

        Label("Interest")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberField("Rate %", rate, { rate = it; error = "" }, Modifier.weight(1f))
        }
        ChipRow(RateBasis.entries, basis, { when (it) { RateBasis.PER_MONTH -> "% a month"; RateBasis.PER_YEAR -> "% a year"; RateBasis.FLAT -> "Flat % once" } }) { basis = it }
        Text(when (basis) {
            RateBasis.PER_MONTH -> "Simple interest each month on the full amount, e.g. 2% a month on ₹10,000 is ₹200 a month."
            RateBasis.PER_YEAR -> "Simple interest for the year on the full amount, counted by days."
            RateBasis.FLAT -> "A one-off percentage of the amount, however long it takes."
        }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Label("Repayment")
        Segmented(listOf("One-time", "Instalments"), if (instal) 1 else 0, { instal = it == 1; error = "" })
        if (!instal) {
            DateField("Due date", due, { due = it })
            if (due != null) TextButton(onClick = { due = null }) { Text("No fixed due date") }
            else Text("With no due date, monthly or yearly interest keeps adding up until it's repaid.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            NumberField("Number of instalments", count, { count = it; error = "" }, decimal = false)
            ChipRow(Frequency.entries, freq, { if (it == Frequency.MONTHLY) "Monthly" else "Weekly" }) { freq = it; first = null }
            DateField("First instalment", firstDay, { first = it })
        }
        build()?.let { l ->
            val today = LocalDate.now()
            AppCard {
                Row { Figure("Interest", Money.fmt(currency, LoanMath.interest(l, today)), Amber, Modifier.weight(1f))
                      Figure("Total due", Money.fmt(currency, LoanMath.totalDue(l, today)), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f), Alignment.End) }
                if (l.isInstalments) {
                    val s = LoanMath.schedule(l, today)
                    Text("${s.size} × ${Money.fmt(currency, s.first().amount)}, ${s.first().date.format(DayFmt)} to ${s.last().date.format(DayFmt)}",
                        Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
                } else if (l.dueDate == null && l.ratePct > 0 && l.rateBasis != RateBasis.FLAT)
                    Text("Interest so far. It grows each day until repaid.", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Remind me", fontWeight = FontWeight.SemiBold)
                Text("A notification before and on each due date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(remind, { remind = it })
        }
        TextInput("Notes", notes, { notes = it }, singleLine = false)
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(onClick = { if (save()) onDismiss() }, Modifier.fillMaxWidth()) { Text("Save loan") }
    }
}

@Composable
fun RepaymentDialog(l: Lending, onDismiss: () -> Unit) {
    val today = LocalDate.now()
    val left = LoanMath.remaining(l, today)
    val suggested = LoanMath.nextDue(l, today)?.second ?: left
    var amount by remember { mutableStateOf(num(suggested)) }
    var date by remember { mutableStateOf(today.toEpochDay()) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    EditorDialog(
        title = if (l.direction == Direction.LENT) "Payment from ${l.person}" else "Payment to ${l.person}",
        onDismiss = onDismiss,
        onSave = {
            val a = Money.parse(amount)
            if (a == null || a <= 0) { error = true; false }
            else { Store.addRepayment(l.id, Repayment(Store.newId(), date, a, note.trim())); Actions.reschedule(); true }
        },
    ) {
        Text("Remaining: ${Money.fmt(l.currency, left)}", fontWeight = FontWeight.SemiBold)
        NumberField("Amount (${Money.symbol(l.currency)})", amount, { amount = it; error = false }, isError = error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!LoanMath.close(suggested, left)) AssistChip(onClick = { amount = num(suggested) }, label = { Text("Instalment") })
            AssistChip(onClick = { amount = num(left) }, label = { Text("Full ${Money.fmt(l.currency, left, false)}") })
        }
        DateField("Date", date, { date = it })
        TextInput("Note (cash, UPI...)", note, { note = it })
        if (error) Text("Enter an amount above zero", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Money.parse(amount)?.let { a -> if (a > left + 0.005) Text("That's more than what's left; the extra still counts as received.", style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
fun LoanDetail(l: Lending, data: AppData, onDismiss: () -> Unit) {
    val today = LocalDate.now()
    val ctx = LocalContext.current
    val st = LoanMath.status(l, today)
    val c = l.currency
    var editing by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var removeRep by remember { mutableStateOf<Repayment?>(null) }
    FullDialog(l.person, onDismiss, action = { TextButton(onClick = { editing = true }) { Text("Edit") } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(l.person, 56); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (l.direction == Direction.LENT) "You lent" else "You borrowed", style = MaterialTheme.typography.labelMedium)
                Text(Money.fmt(c, l.principal), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (l.contact.isNotBlank()) Text(l.contact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { Contact.phone(l.contact)?.let { Actions.dial(ctx, it) } })
            }
            Pill(statusText(st), statusColor(st))
        }
        AppCard {
            Row {
                Figure("Interest", Money.fmt(c, LoanMath.interest(l, today)), Amber, Modifier.weight(1f))
                Figure("Total due", Money.fmt(c, LoanMath.totalDue(l, today)), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f), Alignment.End)
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Figure(if (l.direction == Direction.LENT) "Received" else "Paid back", Money.fmt(c, LoanMath.repaidSum(l)), IncomeColor, Modifier.weight(1f))
                Figure("Remaining", Money.fmt(c, LoanMath.remaining(l, today)), if (st == LoanStatus.REPAID) IncomeColor else statusColor(st), Modifier.weight(1f), Alignment.End)
            }
            Bar(LoanMath.fractionRepaid(l, today), IncomeColor, Modifier.padding(vertical = 10.dp), 10)
            Text(dueLine(l, today), color = if (st == LoanStatus.OVERDUE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Text("${LoanMath.rateText(l)} · given ${dayText(l.dateGiven)}" + (LoanMath.endDate(l)?.let { " · ends ${it.format(DayFmt)}" } ?: " · no end date"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (st != LoanStatus.REPAID) Button(onClick = { paying = true }) { Text(if (l.direction == Direction.LENT) "Record payment received" else "Record payment made") }
            if (l.direction == Direction.LENT && st != LoanStatus.REPAID) RemindButton(l, today, "Remind ${l.person.split(' ').first()}")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Reminders on my phone", Modifier.weight(1f))
            Switch(l.reminders, { Store.saveLending(l.copy(reminders = it)); Actions.reschedule() })
        }
        if (l.isInstalments) {
            SectionTitle("Instalments")
            AppCard {
                LoanMath.schedule(l, today).forEach { i ->
                    val late = !i.isPaid && i.date.isBefore(today)
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i.number}", Modifier.width(28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(i.date.format(DayFmt), Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.fmt(c, i.amount), fontWeight = FontWeight.SemiBold)
                            Text(when { i.isPaid -> "Paid"; i.paid > 0 -> "${Money.fmt(c, i.left)} left"; late -> "Overdue"; else -> "Due" },
                                style = MaterialTheme.typography.labelSmall,
                                color = when { i.isPaid -> IncomeColor; late -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurfaceVariant })
                        }
                    }
                }
            }
        }
        SectionTitle("Payments")
        AppCard {
            if (l.repayments.isEmpty()) EmptyNote("No payments yet.")
            l.repayments.sortedByDescending { it.date }.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(dayText(r.date)); if (r.note.isNotBlank()) Text(r.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Money.fmt(c, r.amount), color = IncomeColor, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { removeRep = r }) { Icon(Icons.Filled.Delete, "Remove payment") }
                }
            }
        }
        if (l.notes.isNotBlank()) { SectionTitle("Notes"); AppCard { Text(l.notes) } }
        Spacer(Modifier.height(8.dp))
        if (l.settledOn == null && st != LoanStatus.REPAID)
            OutlinedButton(onClick = { Store.saveLending(l.copy(settledOn = today.toEpochDay())); Actions.reschedule() }, Modifier.fillMaxWidth()) { Text("Mark as settled (waive what's left)") }
        if (l.settledOn != null) OutlinedButton(onClick = { Store.saveLending(l.copy(settledOn = null)); Actions.reschedule() }, Modifier.fillMaxWidth()) { Text("Reopen this loan") }
        TextButton(onClick = { confirmDelete = true }, Modifier.fillMaxWidth()) { Text("Delete loan", color = MaterialTheme.colorScheme.error) }
    }
    if (editing) LoanEditor(l, l.direction, data) { editing = false }
    if (paying) RepaymentDialog(l) { paying = false }
    if (confirmDelete) ConfirmDialog("Delete this loan?", "It removes the loan to ${l.person} and all ${l.repayments.size} payments. This can't be undone.", "Delete",
        { Store.deleteLending(l.id); Actions.reschedule(); onDismiss() }, { confirmDelete = false })
    removeRep?.let { r -> ConfirmDialog("Remove this payment?", "${Money.fmt(c, r.amount)} on ${dayText(r.date)} will be taken off.", "Remove",
        { Store.deleteRepayment(l.id, r.id) }, { removeRep = null }) }
}

@Composable
private fun PersonDialog(loans: List<Lending>, data: AppData, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    if (loans.isEmpty()) { onDismiss(); return }
    val today = LocalDate.now()
    val name = loans.first().person.trim()
    val sum = summarize(loans, data.settings.rates, today)
    var paying by remember { mutableStateOf<Lending?>(null) }
    FullDialog(name, onDismiss) {
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(name, 56); Spacer(Modifier.width(12.dp))
                Column {
                    Text("${loans.size} ${if (loans.size == 1) "loan" else "loans"}", style = MaterialTheme.typography.labelMedium)
                    Text(Money.inr(sum.outstanding) + " left", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        color = if (sum.outstanding > 0) Amber else IncomeColor)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Figure("Given", Money.inr(sum.given, false), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                Figure("Interest", Money.inr(sum.interest, false), Amber, Modifier.weight(1f), Alignment.CenterHorizontally)
                Figure("Received", Money.inr(sum.repaid, false), IncomeColor, Modifier.weight(1f), Alignment.End)
            }
        }
        loans.sortedByDescending { it.dateGiven }.forEach { l -> LendingCard(l, today, { onOpen(l.id) }, { paying = l }) }
    }
    paying?.let { l -> RepaymentDialog(l) { paying = null } }
}
