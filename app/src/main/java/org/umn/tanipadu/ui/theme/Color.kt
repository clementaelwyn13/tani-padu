package org.umn.tanipadu.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val LightColors = lightColorScheme(
    primary = Color(0xFF15803D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAF3EC),
    onPrimaryContainer = Color(0xFF245A35),
    inversePrimary = Color(0xFF93D7A5),
    secondary = Color(0xFF237347),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAF3EC),
    onSecondaryContainer = Color(0xFF245A35),
    tertiary = Color(0xFF8A5C12),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFAF1DB),
    onTertiaryContainer = Color(0xFF714C11),
    background = Color(0xFFF7F8F5),
    onBackground = Color(0xFF17231B),
    surface = Color.White,
    onSurface = Color(0xFF17231B),
    surfaceVariant = Color(0xFFEEF2ED),
    onSurfaceVariant = Color(0xFF5B685E),
    surfaceTint = Color(0xFF15803D),
    inverseSurface = Color(0xFF243027),
    inverseOnSurface = Color(0xFFEEF2ED),
    error = Color(0xFFB63E3A),
    onError = Color.White,
    errorContainer = Color(0xFFFBEDEA),
    onErrorContainer = Color(0xFF91332F),
    outline = Color(0xFF7A877D),
    outlineVariant = Color(0xFFDEE4DD),
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDDE4DC),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F6F1),
    surfaceContainer = Color(0xFFEEF2ED),
    surfaceContainerHigh = Color(0xFFE8EDE6),
    surfaceContainerHighest = Color(0xFFE2E8E0),
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF93D7A5),
    onPrimary = Color(0xFF103920),
    primaryContainer = Color(0xFF223C2A),
    onPrimaryContainer = Color(0xFFC7ECCD),
    inversePrimary = Color(0xFF15803D),
    secondary = Color(0xFF93D7A5),
    onSecondary = Color(0xFF103920),
    secondaryContainer = Color(0xFF223C2A),
    onSecondaryContainer = Color(0xFFC7ECCD),
    tertiary = Color(0xFFDEC27F),
    onTertiary = Color(0xFF392B0D),
    tertiaryContainer = Color(0xFF51401A),
    onTertiaryContainer = Color(0xFFF5E6BA),
    background = Color(0xFF111713),
    onBackground = Color(0xFFE2EBE1),
    surface = Color(0xFF19211B),
    onSurface = Color(0xFFE2EBE1),
    surfaceVariant = Color(0xFF243027),
    onSurfaceVariant = Color(0xFFA7B4A8),
    surfaceTint = Color(0xFF93D7A5),
    inverseSurface = Color(0xFFE2EBE1),
    inverseOnSurface = Color(0xFF17231B),
    error = Color(0xFFF2B8AD),
    onError = Color(0xFF522B28),
    errorContainer = Color(0xFF522B28),
    onErrorContainer = Color(0xFFFFDAD4),
    outline = Color(0xFF78877C),
    outlineVariant = Color(0xFF354039),
    scrim = Color.Black,
    surfaceBright = Color(0xFF354138),
    surfaceDim = Color(0xFF111713),
    surfaceContainerLowest = Color(0xFF0C120E),
    surfaceContainerLow = Color(0xFF151D17),
    surfaceContainer = Color(0xFF1D271F),
    surfaceContainerHigh = Color(0xFF27332A),
    surfaceContainerHighest = Color(0xFF313E34),
)

@Immutable
data class Tone(val main: Color, val container: Color, val onContainer: Color) {
    val onMain: Color
        get() = if (main.luminance() > 0.179f) Color.Black else Color.White
}

@Immutable
data class TaniExtraColors(
    val success: Tone,
    val warning: Tone,
    val danger: Tone,
    val info: Tone,
    val logistik: Tone,
    val admin: Tone,
    val neutral: Tone,
    val heroOverlay: Color,
    val onHero: Color,
    val brand: Color,
    val harvest: Tone,
    val pinMitra: Color = Color(0xFF2F6FA8),
    val pinPenjual: Color = Color(0xFF1E7A43),
    val pinTujuan: Color = Color(0xFFC0392B),
)

val LightExtraColors = TaniExtraColors(
    success = Tone(Color(0xFF237347), Color(0xFFEAF3EC), Color(0xFF245A35)),
    warning = Tone(Color(0xFF8A5C12), Color(0xFFFAF1DB), Color(0xFF714C11)),
    danger = Tone(Color(0xFFB63E3A), Color(0xFFFBEDEA), Color(0xFF91332F)),
    info = Tone(Color(0xFF466C8C), Color(0xFFEDF3F8), Color(0xFF315570)),
    logistik = Tone(Color(0xFF92512C), Color(0xFFF8EEE5), Color(0xFF743D20)),
    admin = Tone(Color(0xFF6F5892), Color(0xFFF2EDF7), Color(0xFF584273)),
    neutral = Tone(Color(0xFF5B685E), Color(0xFFEEF2ED), Color(0xFF3F4D43)),
    heroOverlay = Color(0x99051C0D),
    onHero = Color.White,
    brand = Color(0xFF15803D),
    harvest = Tone(Color(0xFFD99A1E), Color(0xFFFBF0D6), Color(0xFF6B470C)),
)

val DarkExtraColors = TaniExtraColors(
    success = Tone(Color(0xFF93D7A5), Color(0xFF223C2A), Color(0xFFC7ECCD)),
    warning = Tone(Color(0xFFDEC27F), Color(0xFF51401A), Color(0xFFF5E6BA)),
    danger = Tone(Color(0xFFF2B8AD), Color(0xFF522B28), Color(0xFFFFDAD4)),
    info = Tone(Color(0xFFA5CBE7), Color(0xFF223B4B), Color(0xFFD5E9F8)),
    logistik = Tone(Color(0xFFE5B38F), Color(0xFF493223), Color(0xFFF8DDC8)),
    admin = Tone(Color(0xFFC4BAE6), Color(0xFF39304D), Color(0xFFE9DFF8)),
    neutral = Tone(Color(0xFFA7B4A8), Color(0xFF243027), Color(0xFFE2EBE1)),
    heroOverlay = Color(0x99051C0D),
    onHero = Color.White,
    brand = Color(0xFF1F6B3A),
    harvest = Tone(Color(0xFFF2C14E), Color(0xFF3D3115), Color(0xFFF7DFA3)),
)
