@file:OptIn(ExperimentalMaterial3Api::class)

package app.kharcha.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kharcha.core.*
import app.kharcha.data.Json
import app.kharcha.data.Store
import java.time.LocalDate
import java.util.Locale

@Composable
fun MoreScreen(data: AppData) {
    val ctx = LocalContext.current
    var editingCat by remember { mutableStateOf<Category?>(null) }
    var addingCat by remember { mutableStateOf(false) }
    var editingRate by remember { mutableStateOf<Pair<String, Double>?>(null) }
    var addingRate by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<AppData?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(Csv.transactions(data.txns, data.categories).toByteArray()) }
            toast("Saved ${data.txns.size} entries as CSV")
        } catch (e: Exception) { toast("Couldn't save the file: ${e.message}") }
    }
    val exportLoans = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(LoanCsv.loans(data.lendings).toByteArray()) }
            toast("Saved ${data.lendings.size} loans as CSV")
        } catch (e: Exception) { toast("Couldn't save the file: ${e.message}") }
    }
    val exportPayments = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(LoanCsv.repayments(data.lendings).toByteArray()) }
            toast("Saved ${data.lendings.sumOf { it.repayments.size }} loan payments as CSV")
        } catch (e: Exception) { toast("Couldn't save the file: ${e.message}") }
    }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(Json.encode(data).toByteArray()) }
            toast("Backup saved")
        } catch (e: Exception) { toast("Couldn't save the backup: ${e.message}") }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            pendingRestore = Json.decode(text)
        } catch (e: Exception) { toast("That file isn't a Kharcha backup") }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
        SectionTitle("Your data")
        AppCard {
            Text("Everything stays on this phone, in the app's private storage. The app has no internet access, and it never sends messages for you.",
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            val stamp = LocalDate.now().toString()
            OutlinedButton(onClick = { exportCsv.launch("kharcha-$stamp.csv") }, Modifier.fillMaxWidth()) { Text("Export all entries as CSV") }
            OutlinedButton(onClick = { exportLoans.launch("kharcha-loans-$stamp.csv") }, Modifier.fillMaxWidth()) { Text("Export loans as CSV") }
            OutlinedButton(onClick = { exportPayments.launch("kharcha-loan-payments-$stamp.csv") }, Modifier.fillMaxWidth()) { Text("Export loan payments as CSV") }
            OutlinedButton(onClick = { backup.launch("kharcha-backup-$stamp.json") }, Modifier.fillMaxWidth()) { Text("Back up everything") }
            OutlinedButton(onClick = { restore.launch(arrayOf("application/json", "text/plain", "*/*")) }, Modifier.fillMaxWidth()) { Text("Restore a backup") }
            TextButton(onClick = { confirmWipe = true }) { Text("Delete all data", color = MaterialTheme.colorScheme.error) }
        }

        SectionTitle("Loan reminders")
        AppCard {
            val st = data.settings
            Text("Once a day the app checks your loans and sends a notification for anything due soon, due today or overdue.",
                style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Picker("Time of day", (6..22).toList(), st.reminderHour, { h -> "%d:00 %s".format(if (h % 12 == 0) 12 else h % 12, if (h < 12) "AM" else "PM") },
                { Store.setSettings(st.copy(reminderHour = it)); Actions.reschedule() })
            Spacer(Modifier.height(8.dp))
            Picker("Remind me before a due date", listOf(0, 1, 2, 3, 5, 7), st.remindDaysBefore,
                { d -> when (d) { 0 -> "Only on the day"; 1 -> "1 day before"; else -> "$d days before" } },
                { Store.setSettings(st.copy(remindDaysBefore = it)); Actions.reschedule() })
            Spacer(Modifier.height(8.dp))
            if (!Actions.notificationsAllowed()) {
                Text("Notifications are off for Kharcha, so reminders can't show.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { Actions.askNotifications() }, Modifier.fillMaxWidth()) { Text("Allow notifications") }
            } else OutlinedButton(onClick = { Actions.testReminder() }, Modifier.fillMaxWidth()) { Text("Send a test reminder") }
        }

        SectionTitle("Categories", action = { IconButton(onClick = { addingCat = true }) { Icon(Icons.Filled.Add, "Add category") } })
        AppCard {
            listOf("expense" to "Expenses", "income" to "Income", "both" to "Both").forEach { (k, label) ->
                val list = data.categories.filter { it.kind == k }
                if (list.isNotEmpty()) {
                    Text(label, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    list.forEach { c ->
                        Row(Modifier.fillMaxWidth().clickable { editingCat = c }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Dot(paletteColor(c.color)); Spacer(Modifier.width(10.dp)); Text(c.name, Modifier.weight(1f))
                            Text("${data.txns.count { it.categoryId == c.id }}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        SectionTitle("Currencies", action = { IconButton(onClick = { addingRate = true }) { Icon(Icons.Filled.Add, "Add currency") } })
        AppCard {
            Text("Rates are set by you, since the app works offline. Entries in other currencies are saved in rupees at the rate you set.",
                style = MaterialTheme.typography.bodySmall)
            data.settings.rates.filterKeys { it != "INR" }.forEach { (code, rate) ->
                Row(Modifier.fillMaxWidth().clickable { editingRate = code to rate }.padding(vertical = 8.dp)) {
                    Text("1 $code", Modifier.weight(1f), fontWeight = FontWeight.SemiBold); Text("₹${"%.4f".format(Locale.ROOT, rate).trimEnd('0').trimEnd('.')}")
                }
            }
        }

        SectionTitle("About")
        AppCard {
            Text("Kharcha 1.1.0", fontWeight = FontWeight.SemiBold)
            Text("Free and open source under the MIT licence. No ads, no accounts, no tracking and no limits on entries, budgets, goals, loans, splits or categories.",
                style = MaterialTheme.typography.bodySmall)
        }
    }

    if (addingCat) CategoryEditor(null) { addingCat = false }
    editingCat?.let { CategoryEditor(it) { editingCat = null } }
    if (addingRate || editingRate != null) RateEditor(editingRate, data.settings) { addingRate = false; editingRate = null }
    pendingRestore?.let { d ->
        ConfirmDialog("Restore this backup?",
            "It has ${d.txns.size} entries, ${d.lendings.size} loans, ${d.budgets.size} budgets, ${d.goals.size} goals, ${d.loans.size} loans and ${d.splits.size} splits. It replaces everything in the app now.",
            "Restore", { Store.replaceAll(d); Actions.reschedule(); toast("Backup restored") }, { pendingRestore = null })
    }
    if (confirmWipe) ConfirmDialog("Delete all data?", "This removes every entry, loan, payment, budget, goal, split and custom category. Make a backup first if you may want them back.",
        "Delete everything", { Store.replaceAll(AppData()) }, { confirmWipe = false })
}

@Composable
private fun RateEditor(initial: Pair<String, Double>?, settings: Settings, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf(initial?.first ?: "") }
    var rate by remember { mutableStateOf(initial?.second?.let { "%.4f".format(Locale.ROOT, it).trimEnd('0').trimEnd('.') } ?: "") }
    var error by remember { mutableStateOf(false) }
    EditorDialog(
        title = if (initial == null) "Add currency" else "Rate for ${initial.first}",
        onDismiss = onDismiss,
        onSave = {
            val r = Money.parse(rate); val c = code.trim().uppercase()
            if (r == null || r <= 0 || !Regex("[A-Z]{3}").matches(c) || c == "INR") { error = true; false }
            else { Store.setSettings(settings.copy(rates = LinkedHashMap(settings.rates).apply { put(c, r) })); true }
        },
        onDelete = initial?.let { (c, _) -> { Store.setSettings(settings.copy(rates = settings.rates.filterKeys { it != c })) } },
    ) {
        if (initial == null) TextInput("Currency code (e.g. THB)", code, { code = it; error = false })
        NumberField("Rupees for 1 ${code.ifBlank { "unit" }.uppercase()}", rate, { rate = it; error = false }, isError = error)
        if (error) Text("Use a 3-letter code and a rate above zero", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}
