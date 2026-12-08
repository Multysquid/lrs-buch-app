package de.lrs.buchapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import de.lrs.buchapp.ui.AppNavigation
import de.lrs.buchapp.ui.theme.LrsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LrsTheme {
                AppNavigation()
            }
        }
    }
}
