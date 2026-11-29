package dev.realitech.hashcloud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.realitech.hashcloud.R
import java.util.Locale

/** The brand mark: a cloud with a hash sign cut into it. */
@Composable
fun CloudLogo(modifier: Modifier = Modifier, color: Color = Yellow, hash: Color = Color.White) {
    Canvas(modifier) {
        val w = size.minDimension
        val left = (size.width - w) / 2
        val top = (size.height - w) / 2
        fun at(x: Float, y: Float) = Offset(left + x * w, top + y * w)
        drawRoundRect(color, at(0.1f, 0.5f), Size(0.8f * w, 0.32f * w), CornerRadius(0.16f * w))
        drawCircle(color, 0.2f * w, at(0.36f, 0.5f))
        drawCircle(color, 0.26f * w, at(0.58f, 0.42f))
        val stroke = 0.05f * w
        drawLine(hash, at(0.46f, 0.42f), at(0.425f, 0.70f), stroke, StrokeCap.Round)
        drawLine(hash, at(0.59f, 0.42f), at(0.555f, 0.70f), stroke, StrokeCap.Round)
        drawLine(hash, at(0.36f, 0.51f), at(0.66f, 0.51f), stroke, StrokeCap.Round)
        drawLine(hash, at(0.34f, 0.62f), at(0.64f, 0.62f), stroke, StrokeCap.Round)
    }
}

@Composable
fun StorageBar(used: Long, total: Long, modifier: Modifier = Modifier) {
    val fraction = if (total <= 0) 0f else (used.toFloat() / total).coerceIn(0f, 1f)
    Box(modifier.height(20.dp).clip(RoundedCornerShape(6.dp)).background(Track)) {
        // Any usage at all gets a visible sliver.
        val shown = if (used > 0) fraction.coerceAtLeast(0.02f) else 0f
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown).background(Yellow))
    }
}

@Composable
fun YellowTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().background(Yellow).height(64.dp).padding(horizontal = 4.dp)) {
        IconButton(onBack, Modifier.align(Alignment.CenterStart)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Ink)
        }
        Text(
            title,
            Modifier.align(Alignment.Center).padding(horizontal = 56.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.align(Alignment.CenterEnd)) { actions() }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = Yellow,
    content: Color = Ink,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    Button(
        onClick,
        modifier.height(52.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(Modifier.padding(end = 10.dp).size(24.dp), contentAlignment = Alignment.Center) { icon() }
            }
            Text(text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
fun DialogButton(text: String, onClick: () -> Unit, enabled: Boolean = true, color: Color = YellowText) {
    TextButton(onClick, enabled = enabled, colors = ButtonDefaults.textButtonColors(contentColor = color)) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

/** Outlined field colours: the brand yellow is too pale for labels and cursors on white. */
@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedLabelColor = YellowText,
    cursorColor = Ink,
)

fun formatSize(bytes: Long): String {
    val mb = 1L shl 20
    val gb = 1L shl 30
    return when {
        bytes >= gb -> {
            val value = bytes.toDouble() / gb
            if (value >= 100 || value % 1.0 < 0.05) String.format(Locale.getDefault(), "%,.0f GB", value)
            else String.format(Locale.getDefault(), "%.1f GB", value)
        }
        bytes in 1 until mb -> "${(bytes / 1024).coerceAtLeast(1)} KB"
        else -> "${bytes / mb} MB"
    }
}
