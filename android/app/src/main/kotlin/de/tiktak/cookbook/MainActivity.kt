package de.tiktak.cookbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import de.tiktak.cookbook.ui.CookbookNavHost
import de.tiktak.cookbook.ui.theme.CookbookTheme
import kotlinx.coroutines.flow.first

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsRepository = (application as CookbookApplication).container.settingsRepository
        setContent {
            CookbookTheme {
                // Decide the start screen once, from the stored settings.
                val configured by produceState<Boolean?>(initialValue = null) {
                    value = settingsRepository.settings.first().isConfigured
                }
                configured?.let { CookbookNavHost(configured = it) }
            }
        }
    }
}
