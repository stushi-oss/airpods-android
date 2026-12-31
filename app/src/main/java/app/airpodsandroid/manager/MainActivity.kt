package app.airpodsandroid.manager

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.airpodsandroid.manager.model.LayoutOverride
import app.airpodsandroid.manager.ui.LiltRoute
import app.airpodsandroid.manager.ui.theme.LiltTheme

class MainActivity : ComponentActivity() {
    private val liltViewModel: LiltViewModel by viewModels {
        LiltViewModel.Factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyLayoutExtra(intent)
        setContent {
            LiltTheme {
                LiltRoute(activity = this, viewModel = liltViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyLayoutExtra(intent)
    }

    override fun onStart() {
        super.onStart()
        liltViewModel.onStart()
    }

    override fun onResume() {
        super.onResume()
        liltViewModel.onResume(this)
    }

    override fun onStop() {
        liltViewModel.onStop()
        super.onStop()
    }

    private fun applyLayoutExtra(intent: Intent?) {
        val value = intent?.getStringExtra(EXTRA_LAYOUT) ?: return
        liltViewModel.setLayoutOverride(LayoutOverride.fromKey(value))
    }

    companion object {
        // Debug automation support for deterministic screenshots. The product
        // interface does not expose a layout override control.
        const val EXTRA_LAYOUT = "layout"
    }
}
