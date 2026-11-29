package dev.realitech.hashcloud.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.Hashtag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class HashtagActions(
    val onBack: () -> Unit,
    val onRefresh: () -> Unit,
    val onAddFiles: () -> Unit,
    val onOpenFile: (CloudFile) -> Unit,
    val onShareFile: (CloudFile) -> Unit,
    val onDeleteFile: (CloudFile) -> Unit,
    val onSetPassword: (String?) -> Unit,
    val onShareHashtag: () -> Unit,
    /** Deletes the hashtag for its owner, leaves it for anyone else. */
    val onRemoveHashtag: () -> Unit,
    /** Local copy of a file for its thumbnail, or null when unavailable. */
    val thumbnail: suspend (CloudFile) -> File?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HashtagScreen(hashtag: Hashtag, userId: String, busy: Boolean, actions: HashtagActions) {
    val owner = hashtag.ownerId == userId
    var menuOpen by remember { mutableStateOf(false) }
    var passwordDialog by rememberSaveable { mutableStateOf(false) }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val title = if (hashtag.personal) stringResource(R.string.personal_storage) else "#${hashtag.name}"

    Column(Modifier.fillMaxSize()) {
        YellowTopBar(title, actions.onBack) {
            if (!hashtag.personal) {
                IconButton({ menuOpen = true }) { Icon(Icons.Filled.Menu, stringResource(R.string.menu), tint = Ink) }
                DropdownMenu(menuOpen, { menuOpen = false }) {
                    @Composable
                    fun item(label: Int, onClick: () -> Unit) = DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        onClick = { menuOpen = false; onClick() },
                    )
                    if (owner) {
                        item(if (hashtag.hasPassword) R.string.change_password else R.string.set_password) {
                            passwordDialog = true
                        }
                        if (hashtag.hasPassword) item(R.string.remove_password) { actions.onSetPassword(null) }
                    }
                    item(R.string.share_hashtag, actions.onShareHashtag)
                    item(if (owner) R.string.delete_hashtag else R.string.leave_hashtag) { confirmRemove = true }
                }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Ink, trackColor = Yellow)

        val files = remember(hashtag.files) { hashtag.files.sortedByDescending { it.addedAt } }
        val zone = remember { ZoneId.systemDefault() }
        val days = remember(files) { files.map { Instant.ofEpochMilli(it.addedAt).atZone(zone).toLocalDate() } }
        PullToRefreshBox(isRefreshing = false, onRefresh = actions.onRefresh, Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                GridCells.Adaptive(80.dp),
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "add") {
                    Column {
                        DateLabel(null)
                        AddTile(actions.onAddFiles)
                    }
                }
                itemsIndexed(files, key = { _, file -> file.id }) { index, file ->
                    // The date sits above the first file of each day, like a running header.
                    val day = days[index].takeIf { index == 0 || days[index - 1] != it }
                    FileTile(file, day, actions.thumbnail, { actions.onOpenFile(file) }, { selectedId = file.id })
                }
            }
        }
    }

    if (passwordDialog) {
        PasswordDialog(
            onDismiss = { passwordDialog = false },
            onSave = { passwordDialog = false; actions.onSetPassword(it) },
        )
    }
    if (confirmRemove) {
        ConfirmDialog(
            title = stringResource(
                if (owner) R.string.delete_hashtag_title else R.string.leave_hashtag_title,
                hashtag.name,
            ),
            body = stringResource(if (owner) R.string.delete_hashtag_body else R.string.leave_hashtag_body),
            confirm = stringResource(if (owner) R.string.delete else R.string.leave),
            onDismiss = { confirmRemove = false },
            onConfirm = { confirmRemove = false; actions.onRemoveHashtag() },
        )
    }
    hashtag.files.firstOrNull { it.id == selectedId }?.let { file ->
        AlertDialog(
            onDismissRequest = { selectedId = null },
            title = { Text(file.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { Text("${formatSize(file.size)} · ${file.uploader}") },
            confirmButton = {
                DialogButton(stringResource(R.string.open), { selectedId = null; actions.onOpenFile(file) })
            },
            dismissButton = {
                if (owner || file.uploaderId == userId) {
                    DialogButton(
                        stringResource(R.string.delete),
                        { selectedId = null; actions.onDeleteFile(file) },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                DialogButton(stringResource(R.string.share), { selectedId = null; actions.onShareFile(file) })
            },
        )
    }
}

@Composable
private fun DateLabel(day: LocalDate?) {
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    Text(
        day?.format(formatter).orEmpty(),
        Modifier.fillMaxWidth().height(22.dp),
        fontSize = 11.sp,
        maxLines = 1,
        softWrap = false,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    val label = stringResource(R.string.add_files)
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        val stroke = 4.dp.toPx()
        val radius = 22.dp.toPx()
        val arm = size.width * 0.28f
        val inset = stroke / 2
        val corner = Path().apply {
            moveTo(inset, arm)
            lineTo(inset, inset + radius)
            arcTo(Rect(inset, inset, inset + 2 * radius, inset + 2 * radius), 180f, 90f, false)
            lineTo(arm, inset)
        }
        repeat(4) { rotate(90f * it) { drawPath(corner, Yellow, style = Stroke(stroke, cap = StrokeCap.Round)) } }
        val plus = size.width * 0.2f
        drawLine(Ink, Offset(center.x - plus, center.y), Offset(center.x + plus, center.y), 1.5.dp.toPx())
        drawLine(Ink, Offset(center.x, center.y - plus), Offset(center.x, center.y + plus), 1.5.dp.toPx())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileTile(
    file: CloudFile,
    day: LocalDate?,
    thumbnail: suspend (CloudFile) -> File?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        Modifier.clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DateLabel(day)
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(Yellow)) {
            val image = if (file.isImage) rememberThumbnail(file, thumbnail) else null
            if (image != null) {
                Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            if (file.extension.isNotEmpty()) {
                Text(
                    file.extension,
                    Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        .background(if (image != null) Yellow else Color.Transparent, RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            file.baseName,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            file.uploader,
            color = Muted,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun rememberThumbnail(cloudFile: CloudFile, load: suspend (CloudFile) -> File?): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(null, cloudFile.id) {
        val file = load(cloudFile) ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 256 && bounds.outHeight / (sample * 2) >= 256) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bitmap
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    OutlinedTextField(
        value,
        onChange,
        singleLine = true,
        label = { Text(stringResource(R.string.enter_password)) },
        colors = fieldColors(),
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (value.isNotEmpty()) onDone() }),
    )
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_password)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.password_hint))
                PasswordField(password, { password = it }) { onSave(password) }
            }
        },
        confirmButton = { DialogButton(stringResource(R.string.save), { onSave(password) }, enabled = password.isNotEmpty()) },
        dismissButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}
