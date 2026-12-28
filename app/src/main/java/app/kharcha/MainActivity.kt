package app.kharcha

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import app.kharcha.data.Store
import app.kharcha.remind.Reminders
import app.kharcha.ui.Actions
import app.kharcha.ui.KharchaApp
import app.kharcha.ui.KharchaTheme

class MainActivity : ComponentActivity() {
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) Reminders.schedule(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Store.init(this)
        Actions.init(this)
        Actions.askNotifications = { if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
        Reminders.schedule(this)
        setContent { KharchaTheme { KharchaApp() } }
    }

    override fun onStop() {
        super.onStop()
        Reminders.schedule(this)
    }
}
