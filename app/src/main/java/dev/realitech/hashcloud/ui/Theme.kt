package dev.realitech.hashcloud.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Yellow = Color(0xFFFFD60A)
/** Yellow dark enough to read as text on white. */
val YellowText = Color(0xFF8A6D00)
val Green = Color(0xFF3FA548)
val Ink = Color(0xFF111111)
val Muted = Color(0xFF757575)
val Track = Color(0xFF6E6E6E)

private val Scheme = lightColorScheme(
    primary = Yellow,
    onPrimary = Ink,
    primaryContainer = Yellow,
    onPrimaryContainer = Ink,
    secondary = Green,
    onSecondary = Color.White,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF3F3F3),
    onSurfaceVariant = Muted,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF3F3F3),
    error = Color(0xFFB3261E),
)

@Composable
fun HashCloudTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
