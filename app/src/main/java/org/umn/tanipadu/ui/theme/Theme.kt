package org.umn.tanipadu.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalTaniColors = staticCompositionLocalOf { LightExtraColors }

object TaniTheme {
    val colors: TaniExtraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTaniColors.current
}

@Composable
fun TaniPaduTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalTaniColors provides if (darkTheme) DarkExtraColors else LightExtraColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = TaniTypography,
            shapes = TaniShapes,
            content = content,
        )
    }
}
