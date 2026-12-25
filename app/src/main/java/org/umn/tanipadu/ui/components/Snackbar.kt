package org.umn.tanipadu.ui.components

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf

val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

@Composable
fun MessageEffect(message: String?, onShown: () -> Unit) {
    val host = LocalSnackbar.current
    LaunchedEffect(message) {
        if (message != null) {
            try {
                host.showSnackbar(message)
            } finally {
                onShown()
            }
        }
    }
}
