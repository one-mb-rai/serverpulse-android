package dev.serverpulse.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.serverpulse.app.ui.main.MainScreen
import dev.serverpulse.app.ui.main.MainScreenViewModel
import dev.serverpulse.app.ui.theme.ServerPulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            ServerPulseTheme {
                val vm: MainScreenViewModel = viewModel()
                MainScreen(viewModel = vm)
            }
        }
    }
}
