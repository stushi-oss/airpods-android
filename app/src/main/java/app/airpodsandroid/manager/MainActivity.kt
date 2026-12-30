package app.airpodsandroid.manager

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.airpodsandroid.manager.model.PreviewOverride
import app.airpodsandroid.manager.ui.PrototypeRoute
import app.airpodsandroid.manager.ui.theme.AirpodsPrototypeTheme

class MainActivity : ComponentActivity() {
    internal val prototypeViewModel: PrototypeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyPreviewIntent(intent)
        setContent {
            AirpodsPrototypeTheme {
                PrototypeRoute(activity = this, viewModel = prototypeViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyPreviewIntent(intent)
    }

    private fun applyPreviewIntent(intent: Intent?) {
        val value = intent?.getStringExtra(EXTRA_PREVIEW) ?: return
        if (PreviewOverride.entries.any { it.key == value }) {
            prototypeViewModel.setPreview(PreviewOverride.fromKey(value))
        }
    }

    companion object {
        const val EXTRA_PREVIEW = "preview"
    }
}
