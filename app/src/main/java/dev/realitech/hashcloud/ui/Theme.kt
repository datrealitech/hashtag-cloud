package dev.realitech.hashcloud.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R

// A playful "sticker" look: flat colours, thick ink outlines and hard offset shadows.
val Ink = Color(0xFF1B1A3A)
val Wash = Color(0xFFEEF1FF)
val Cobalt = Color(0xFF2F3BD6)
val Mango = Color(0xFFFFC93C)
val Pink = Color(0xFFFF5C8A)
val Mint = Color(0xFF19B98A)
val Danger = Color(0xFFC42847)
val Muted = Color(0xFF57577A)
val Hairline = Color(0xFFDCDFF0)

/** Shadow colours handed out to hashtags and file types so each one keeps its own. */
val StickerShadows = listOf(Cobalt, Pink, Mint, Mango, Color(0xFF9147FF), Color(0xFF00B8C5))

val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
    Font(R.font.be_vietnam_pro_extrabold, FontWeight.ExtraBold),
)

private val Scheme = lightColorScheme(
    primary = Cobalt,
    onPrimary = Color.White,
    primaryContainer = Wash,
    onPrimaryContainer = Ink,
    secondary = Mango,
    onSecondary = Ink,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Wash,
    onSurfaceVariant = Muted,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Wash,
    outline = Ink,
    outlineVariant = Hairline,
    inverseSurface = Ink,
    inverseOnSurface = Color.White,
    error = Danger,
)

private val Type = Typography().run {
    // Material's default tracking is tuned for Roboto and reads too airy in this face.
    fun androidx.compose.ui.text.TextStyle.brand() = copy(fontFamily = BeVietnamPro, letterSpacing = 0.sp)
    Typography(
        displayLarge.brand(), displayMedium.brand(), displaySmall.brand(),
        headlineLarge.brand(), headlineMedium.brand(), headlineSmall.brand(),
        titleLarge.brand(), titleMedium.brand(), titleSmall.brand(),
        bodyLarge.brand(), bodyMedium.brand(), bodySmall.brand(),
        labelLarge.brand(), labelMedium.brand(), labelSmall.brand(),
    )
}

@Composable
fun HashCloudTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
}
