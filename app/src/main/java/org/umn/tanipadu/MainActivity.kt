package org.umn.tanipadu

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.ThemeMode
import org.umn.tanipadu.ui.navigation.TaniPaduApp
import org.umn.tanipadu.ui.theme.TaniPaduTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mode by AppGraph.themeMode.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.SISTEM -> isSystemInDarkTheme()
                ThemeMode.TERANG -> false
                ThemeMode.GELAP -> true
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose {}
            }
            TaniPaduTheme(darkTheme = dark) {
                TaniPaduApp()
            }
        }
    }
}
