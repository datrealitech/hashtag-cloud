package dev.realitech.hashcloud.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

val CardShape = RoundedCornerShape(12.dp)
val FieldShape = RoundedCornerShape(16.dp)

/** A solid copy of [shape] drawn behind the content, shifted down and right. It is not clipped to the layout. */
fun Modifier.hardShadow(color: Color, shape: Shape, dx: Dp = 3.dp, dy: Dp = 3.dp) = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    translate(dx.toPx(), dy.toPx()) { drawOutline(outline, color) }
}

/** The basic sticker: flat fill, ink outline, hard shadow. */
fun Modifier.sticker(
    shape: Shape = CardShape,
    fill: Color = Color.White,
    shadow: Color = Ink,
    offset: Dp = 3.dp,
    border: Dp = 2.dp,
) = hardShadow(shadow, shape, offset, offset).background(fill, shape).border(border, Ink, shape)

/** Stable pick from [StickerShadows] for a name, so a hashtag or file type always gets the same colour. */
fun stickerColor(key: String): Color = StickerShadows[Math.floorMod(key.hashCode(), StickerShadows.size)]

/** The brand mark: an outlined cloud with a hash sign on it. */
@Composable
fun CloudLogo(modifier: Modifier = Modifier, color: Color = Mango, hash: Color = Ink) {
    Canvas(modifier) {
        val w = size.minDimension
        val left = (size.width - w) / 2
        val top = (size.height - w) / 2
        fun at(x: Float, y: Float) = Offset(left + x * w, top + y * w)
        fun circle(x: Float, y: Float, r: Float) = Path().apply { addOval(Rect(at(x, y), r * w)) }
        val base = Path().apply {
            addRoundRect(RoundRect(Rect(at(0.1f, 0.5f), at(0.9f, 0.82f)), CornerRadius(0.16f * w)))
        }
        val cloud = Path.combine(
            PathOperation.Union,
            Path.combine(PathOperation.Union, base, circle(0.36f, 0.5f, 0.2f)),
            circle(0.58f, 0.42f, 0.26f),
        )
        translate(0.035f * w, 0.035f * w) { drawPath(cloud, Ink) }
        drawPath(cloud, color)
        drawPath(cloud, Ink, style = Stroke(0.03f * w, join = StrokeJoin.Round))
        val stroke = 0.05f * w
        drawLine(hash, at(0.46f, 0.42f), at(0.425f, 0.70f), stroke, StrokeCap.Round)
        drawLine(hash, at(0.59f, 0.42f), at(0.555f, 0.70f), stroke, StrokeCap.Round)
        drawLine(hash, at(0.36f, 0.51f), at(0.66f, 0.51f), stroke, StrokeCap.Round)
        drawLine(hash, at(0.34f, 0.62f), at(0.64f, 0.62f), stroke, StrokeCap.Round)
    }
}

/** Big, tight headline with a hand-drawn squiggle under it. */
@Composable
fun Headline(text: String, modifier: Modifier = Modifier, large: Boolean = true) {
    Column(modifier) {
        Text(
            text,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (large) 40.sp else 26.sp,
            lineHeight = if (large) 42.sp else 31.sp,
            letterSpacing = if (large) (-0.04).em else (-0.02).em,
            color = Ink,
        )
        Canvas(Modifier.padding(top = 6.dp).size(width = 96.dp, height = 10.dp)) {
            val wave = Path()
            val steps = 48
            for (i in 0..steps) {
                val x = size.width * i / steps
                val y = size.height / 2 + sin(i / steps.toFloat() * 6 * PI).toFloat() * size.height * 0.3f
                if (i == 0) wave.moveTo(x, y) else wave.lineTo(x, y)
            }
            drawPath(wave, Mango, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun StorageBar(used: Long, total: Long, modifier: Modifier = Modifier) {
    val fraction = if (total <= 0) 0f else (used.toFloat() / total).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(10.dp)
    Box(modifier.height(22.dp).background(Wash, shape).border(2.dp, Ink, shape).clip(shape)) {
        // Any usage at all gets a visible sliver.
        val shown = if (used > 0) fraction.coerceAtLeast(0.03f) else 0f
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown).background(Mint))
    }
}

/** Round outlined button used in top bars. */
@Composable
fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(44.dp).sticker(CircleShape, offset = 2.dp).clip(CircleShape)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(22.dp), tint = Ink) }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, actionsWidth: Dp = 60.dp, actions: @Composable () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().background(Wash).height(68.dp).padding(horizontal = 16.dp)) {
        RoundIconButton(
            Icons.AutoMirrored.Filled.ArrowBack,
            stringResource(R.string.back),
            onBack,
            Modifier.align(Alignment.CenterStart),
        )
        Text(
            title,
            Modifier.align(Alignment.Center).padding(start = 60.dp, end = actionsWidth),
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.02).em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.align(Alignment.CenterEnd)) { actions() }
    }
}

/** The main button: it sits on a hard shadow and sinks onto it while pressed. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = Cobalt,
    content: Color = Color.White,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 4.dp
    val sink by animateDpAsState(
        if (pressed && enabled) depth - 1.dp else 0.dp,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "sink",
    )
    Row(
        modifier
            .padding(bottom = depth)
            .heightIn(min = 54.dp)
            .offset(y = sink)
            .hardShadow(if (enabled) Ink else Color.Transparent, FieldShape, 0.dp, depth - sink)
            .background(if (enabled) container else Hairline, FieldShape)
            .border(2.dp, if (enabled) Ink else Muted, FieldShape)
            .clip(FieldShape)
            .clickable(interaction, null, enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (enabled) content else Muted
        if (icon != null) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides tint,
                ) { icon() }
            }
            Box(Modifier.width(10.dp))
        }
        Text(text, color = tint, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
fun DialogButton(text: String, onClick: () -> Unit, enabled: Boolean = true, color: Color = Cobalt) {
    TextButton(onClick, enabled = enabled, colors = ButtonDefaults.textButtonColors(contentColor = color)) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** An alert dialog with the sticker outline. */
@Composable
fun StickerDialog(
    onDismiss: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(2.dp, Ink, FieldShape),
        shape = FieldShape,
        containerColor = Color.White,
        tonalElevation = 0.dp,
        title = {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 27.sp, letterSpacing = (-0.02).em)
        },
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
    )
}

/** Text field with a thick outline; the shadow turns mango on focus and red on error. */
@Composable
fun StickerField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    error: String? = null,
    password: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var focused by remember { mutableStateOf(false) }
    val style = TextStyle(color = Ink, fontSize = 17.sp, fontFamily = BeVietnamPro, fontWeight = FontWeight.Medium)
    Column(modifier.padding(end = 5.dp, bottom = 5.dp)) {
        BasicTextField(
            value,
            onValueChange,
            Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(Cobalt),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { inner ->
                Row(
                    Modifier.sticker(
                        FieldShape,
                        shadow = when {
                            error != null -> Danger
                            focused -> Mango
                            else -> Cobalt
                        },
                        offset = 4.dp,
                        border = 3.dp,
                    ).padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prefix != null) Text(prefix, style = style, color = Muted, modifier = Modifier.padding(end = 2.dp))
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, style = style, color = Muted, maxLines = 1)
                        inner()
                    }
                }
            },
        )
        if (error != null) {
            Text(error, Modifier.padding(top = 10.dp, start = 4.dp), color = Danger, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** A tappable outlined row for a list of choices inside a dialog. */
@Composable
fun OptionRow(icon: ImageVector, label: String, tint: Color = Cobalt, shadow: Color = Mango, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(end = 3.dp, bottom = 3.dp).sticker(CardShape, shadow = shadow).clip(CardShape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint)
        Box(Modifier.width(14.dp))
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
    }
}

@Composable
fun ConfirmDialog(title: String, body: String?, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    StickerDialog(
        onDismiss = onDismiss,
        title = title,
        text = body?.let { { Text(it, color = Muted) } },
        confirmButton = { DialogButton(confirm, onConfirm, color = Danger) },
        dismissButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}

/** Pill for a row of choices: outlined while idle, solid ink once picked. */
@Composable
fun StickerChip(label: String, selected: Boolean, shadow: Color = Mango, onClick: () -> Unit) {
    Text(
        label,
        Modifier.padding(end = 2.dp, bottom = 2.dp)
            .sticker(CircleShape, fill = if (selected) Ink else Color.White, shadow = shadow, offset = 2.dp)
            .clip(CircleShape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        color = if (selected) Color.White else Ink,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

/** A labelled on/off switch; the whole row toggles it. */
@Composable
fun StickerSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val slide by animateDpAsState(
        if (checked) 24.dp else 0.dp,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "slide",
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, remember { MutableInteractionSource() }, null, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 14.dp), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Box(
            Modifier.padding(end = 3.dp, bottom = 3.dp).size(width = 56.dp, height = 32.dp)
                .sticker(CircleShape, fill = if (checked) Mint else Hairline),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.offset(x = slide + 6.dp).size(20.dp).background(Color.White, CircleShape).border(2.dp, Ink, CircleShape))
        }
    }
}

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
