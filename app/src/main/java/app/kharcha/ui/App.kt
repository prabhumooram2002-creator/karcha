@file:OptIn(ExperimentalMaterial3Api::class)

package app.kharcha.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.kharcha.core.Direction
import app.kharcha.core.Txn
import app.kharcha.data.Store
import java.time.YearMonth

private data class Dest(val label: String, val title: String, val icon: ImageVector)

private val DESTS = listOf(
    Dest("Home", "Kharcha", Icons.Filled.Home),
    Dest("Entries", "All entries", Icons.AutoMirrored.Filled.List),
    Dest("Loans", "Loans", Icons.Filled.Person),
    Dest("Plan", "Budgets and goals", Icons.Filled.DateRange),
    Dest("Insights", "Insights", Icons.Filled.Star),
)
private const val MORE = 5
private const val LOANS = 2

@Composable
fun KharchaApp() {
    val data by Store.data.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthText)
    var editing by remember { mutableStateOf<Txn?>(null) }
    var adding by remember { mutableStateOf(false) }
    var addingLoan by remember { mutableStateOf<Direction?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (tab == MORE) "More" else DESTS[tab].title) },
                navigationIcon = { if (tab == MORE) IconButton(onClick = { tab = 0 }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { if (tab != MORE) IconButton(onClick = { tab = MORE }) { Icon(Icons.Filled.Settings, "More and settings") } },
            )
        },
        bottomBar = {
            NavigationBar {
                DESTS.forEachIndexed { i, d ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(d.icon, contentDescription = null) }, label = { Text(d.label) })
                }
            }
        },
        floatingActionButton = {
            when (tab) {
                0, 1 -> FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Add entry") }
                LOANS -> FloatingActionButton(onClick = { addingLoan = Direction.LENT }) { Icon(Icons.Filled.Add, contentDescription = "Record a loan") }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> HomeScreen(data, month, { monthText = it.toString() }, { editing = it }, { tab = 1 }, { tab = LOANS })
                1 -> HistoryScreen(data) { editing = it }
                LOANS -> LoansScreen(data) { addingLoan = it }
                3 -> PlanScreen(data, month) { monthText = it.toString() }
                4 -> InsightsScreen(data, month) { monthText = it.toString() }
                else -> MoreScreen(data)
            }
        }
    }
    if (adding) TxnEditor(null, data) { adding = false }
    editing?.let { t -> TxnEditor(t, data) { editing = null } }
    addingLoan?.let { d -> LoanEditor(null, d, data) { addingLoan = null } }
}
