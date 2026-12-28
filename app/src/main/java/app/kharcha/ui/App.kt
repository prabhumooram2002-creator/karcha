@file:OptIn(ExperimentalMaterial3Api::class)

package app.kharcha.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.kharcha.core.Txn
import app.kharcha.data.Store
import java.time.YearMonth

private data class Dest(val label: String, val title: String, val icon: ImageVector)

private val DESTS = listOf(
    Dest("Home", "Kharcha", Icons.Filled.Home),
    Dest("History", "All entries", Icons.AutoMirrored.Filled.List),
    Dest("Plan", "Plan", Icons.Filled.DateRange),
    Dest("Insights", "Insights", Icons.Filled.Star),
    Dest("More", "More", Icons.Filled.Settings),
)

@Composable
fun KharchaApp() {
    val data by Store.data.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthText)
    var editing by remember { mutableStateOf<Txn?>(null) }
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(DESTS[tab].title) }) },
        bottomBar = {
            NavigationBar {
                DESTS.forEachIndexed { i, d ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(d.icon, contentDescription = null) }, label = { Text(d.label) })
                }
            }
        },
        floatingActionButton = {
            if (tab <= 1) FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Add entry") }
        },
    ) { pad ->
        androidx.compose.foundation.layout.Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> HomeScreen(data, month, { monthText = it.toString() }, { editing = it }, { tab = 1 })
                1 -> HistoryScreen(data) { editing = it }
                2 -> PlanScreen(data, month) { monthText = it.toString() }
                3 -> InsightsScreen(data, month) { monthText = it.toString() }
                else -> MoreScreen(data)
            }
        }
    }
    if (adding) TxnEditor(null, data) { adding = false }
    editing?.let { t -> TxnEditor(t, data) { editing = null } }
}
