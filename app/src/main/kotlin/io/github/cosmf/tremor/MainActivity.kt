package io.github.cosmf.tremor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import io.github.cosmf.tremor.ui.TremorNavHost
import io.github.cosmf.tremor.ui.theme.TremorTheme

/** @AndroidEntryPoint lets the composables it hosts get Hilt ViewModels (hiltViewModel()). */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TremorTheme {
                TremorNavHost()
            }
        }
    }
}
