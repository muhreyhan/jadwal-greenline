package id.krl.serpong

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import id.krl.serpong.data.TripMode
import id.krl.serpong.ui.MainScreen
import id.krl.serpong.ui.MainViewModel
import id.krl.serpong.ui.theme.KrlSerpongTheme
import id.krl.serpong.widget.EXTRA_OPEN_MODE
import id.krl.serpong.widget.EXTRA_OPEN_PICKER
import id.krl.serpong.worker.SyncScheduler

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        viewModel.reloadStationPreferences()
    }

    private fun handleWidgetIntent(intent: Intent?) {
        intent ?: return
        val mode = intent.getStringExtra(EXTRA_OPEN_MODE)
            ?.let { runCatching { TripMode.valueOf(it) }.getOrNull() }
        val openPicker = intent.getStringExtra(EXTRA_OPEN_PICKER) != null
        if (mode != null || openPicker) {
            viewModel.handleWidgetLaunch(mode, openPicker)
            intent.removeExtra(EXTRA_OPEN_MODE)
            intent.removeExtra(EXTRA_OPEN_PICKER)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        SyncScheduler.setWidgetRefreshEnabled(this, true)
        if (savedInstanceState == null) handleWidgetIntent(intent)
        setContent {
            val state by viewModel.uiState.collectAsState()
            KrlSerpongTheme(glass = state.glassTheme) {
                MainScreen(viewModel = viewModel)
            }
        }
    }
}
