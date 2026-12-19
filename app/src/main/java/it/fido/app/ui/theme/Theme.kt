package it.fido.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LightColors = lightColorScheme(
    primary = Color(0xFF5B3DF5),
    secondary = Color(0xFF5F5A75),
    tertiary = Color(0xFF9A3F6B),
)

val DarkColors = darkColorScheme(
    primary = Color(0xFFC7BDFF),
    secondary = Color(0xFFC9C3DE),
    tertiary = Color(0xFFFFB0D0),
)

@Composable
fun FidoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
