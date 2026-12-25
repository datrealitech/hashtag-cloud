package dev.realitech.hashcloud.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.FileKind
import dev.realitech.hashcloud.data.FileSort
import dev.realitech.hashcloud.data.Hashtag
import dev.realitech.hashcloud.data.ReportReason
import dev.realitech.hashcloud.data.sampleSize
import dev.realitech.hashcloud.data.filterFiles
import dev.realitech.hashcloud.data.kindsIn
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
    val onReportFile: (CloudFile, ReportReason) -> Unit,
    val onBlockUploader: (CloudFile) -> Unit,
    val onSetPassword: (String?) -> Unit,
    val onShareHashtag: () -> Unit,
    val onMembers: () -> Unit,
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
    var qrDialog by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var reportingId by rememberSaveable { mutableStateOf<String?>(null) }
    var blockingId by rememberSaveable { mutableStateOf<String?>(null) }
    val title = if (hashtag.personal) stringResource(R.string.personal_storage) else "#${hashtag.name}"

    Column(Modifier.fillMaxSize().background(Color.White)) {
        TopBar(title, actions.onBack) {
            if (!hashtag.personal) {
                RoundIconButton(Icons.Filled.Menu, stringResource(R.string.menu), { menuOpen = true })
                DropdownMenu(
                    menuOpen,
                    { menuOpen = false },
                    shape = CardShape,
                    containerColor = Color.White,
                    border = BorderStroke(2.dp, Ink),
                ) {
                    @Composable
                    fun item(label: Int, danger: Boolean = false, onClick: () -> Unit) = DropdownMenuItem(
                        text = {
                            Text(stringResource(label), fontWeight = FontWeight.Bold, color = if (danger) Danger else Ink)
                        },
                        onClick = { menuOpen = false; onClick() },
                    )
                    if (owner) {
                        item(if (hashtag.hasPassword) R.string.change_password else R.string.set_password) {
                            passwordDialog = true
                        }
                        if (hashtag.hasPassword) item(R.string.remove_password) { actions.onSetPassword(null) }
                    }
                    item(R.string.members, onClick = actions.onMembers)
                    item(R.string.share_hashtag, onClick = actions.onShareHashtag)
                    item(R.string.show_qr) { qrDialog = true }
                    item(if (owner) R.string.delete_hashtag else R.string.leave_hashtag, danger = true) {
                        confirmRemove = true
                    }
                }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint, trackColor = Wash)

        var query by rememberSaveable(hashtag.id) { mutableStateOf("") }
        var pickedKind by rememberSaveable(hashtag.id) { mutableStateOf<FileKind?>(null) }
        var sort by rememberSaveable(hashtag.id) { mutableStateOf(FileSort.NEWEST) }
        val kinds = remember(hashtag.files) { kindsIn(hashtag.files) }
        // A kind whose last file was just deleted has no chip left to turn it off.
        val kind = pickedKind?.takeIf { it in kinds }
        val filtering = query.isNotBlank() || kind != null
        // Small hashtags stay clean, but controls in use never vanish under the user.
        val showControls = hashtag.files.size >= FILTER_THRESHOLD || filtering || sort != FileSort.NEWEST
        val files = remember(hashtag.files, query, kind, sort) { filterFiles(hashtag.files, query, kind, sort) }
        val zone = remember { ZoneId.systemDefault() }
        val days = remember(files) { files.map { Instant.ofEpochMilli(it.addedAt).atZone(zone).toLocalDate() } }
        PullToRefreshBox(isRefreshing = false, onRefresh = actions.onRefresh, Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                GridCells.Adaptive(80.dp),
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 19.dp, top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (showControls) {
                    item(key = "controls", span = { GridItemSpan(maxLineSpan) }) {
                        FileControls(query, { query = it }, kinds, kind, { pickedKind = it }, sort, { sort = it })
                    }
                }
                item(key = "add") {
                    Column {
                        DateLabel(null)
                        AddTile(actions.onAddFiles)
                    }
                }
                itemsIndexed(files, key = { _, file -> file.id }) { index, file ->
                    // The date sits above the first file of each day, like a running header.
                    val day = days[index].takeIf { sort.byDate && (index == 0 || days[index - 1] != it) }
                    FileTile(file, day, actions.thumbnail, { actions.onOpenFile(file) }, { selectedId = file.id })
                }
                if (files.isEmpty() && filtering) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.no_matching_files), color = Muted, fontWeight = FontWeight.Medium)
                            DialogButton(stringResource(R.string.clear_filters), { query = ""; pickedKind = null })
                        }
                    }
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
    if (qrDialog) InviteQrDialog(hashtag.name) { qrDialog = false }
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
        val mine = file.uploaderId == userId
        fun pick(action: () -> Unit) { selectedId = null; action() }
        StickerDialog(
            onDismiss = { selectedId = null },
            title = file.name,
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${formatSize(file.size)} · ${file.uploader}", color = Muted)
                    OptionRow(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.open)) { pick { actions.onOpenFile(file) } }
                    OptionRow(Icons.Filled.Share, stringResource(R.string.share)) { pick { actions.onShareFile(file) } }
                    if (!mine) {
                        OptionRow(Icons.Filled.Flag, stringResource(R.string.report), Danger, Pink) { pick { reportingId = file.id } }
                        OptionRow(Icons.Filled.Block, stringResource(R.string.block_uploader, file.uploader), Danger, Pink) {
                            pick { blockingId = file.id }
                        }
                    }
                    if (owner || mine) {
                        OptionRow(Icons.Filled.Delete, stringResource(R.string.delete), Danger, Pink) { pick { actions.onDeleteFile(file) } }
                    }
                }
            },
            confirmButton = { DialogButton(stringResource(R.string.cancel), { selectedId = null }) },
        )
    }
    hashtag.files.firstOrNull { it.id == reportingId }?.let { file ->
        StickerDialog(
            onDismiss = { reportingId = null },
            title = stringResource(R.string.report_title),
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.report_body), color = Muted)
                    for ((reason, label) in reportReasons) {
                        OptionRow(Icons.Filled.Flag, stringResource(label), Danger, Pink) {
                            reportingId = null
                            actions.onReportFile(file, reason)
                        }
                    }
                }
            },
            confirmButton = { DialogButton(stringResource(R.string.cancel), { reportingId = null }) },
        )
    }
    hashtag.files.firstOrNull { it.id == blockingId }?.let { file ->
        ConfirmDialog(
            title = stringResource(R.string.block_title, file.uploader),
            body = stringResource(R.string.block_body),
            confirm = stringResource(R.string.block),
            onDismiss = { blockingId = null },
            onConfirm = { blockingId = null; actions.onBlockUploader(file) },
        )
    }
}

private val reportReasons = listOf(
    ReportReason.ILLEGAL to R.string.report_illegal,
    ReportReason.SEXUAL to R.string.report_sexual,
    ReportReason.HATE to R.string.report_hate,
    ReportReason.MALWARE to R.string.report_malware,
    ReportReason.OTHER to R.string.report_other,
)

/** Below this many files a hashtag fits on one screen and needs no search. */
private const val FILTER_THRESHOLD = 6

private val kindLabels = listOf(
    FileKind.IMAGE to R.string.kind_images,
    FileKind.VIDEO to R.string.kind_videos,
    FileKind.AUDIO to R.string.kind_audio,
    FileKind.DOCUMENT to R.string.kind_documents,
    FileKind.OTHER to R.string.kind_other,
)

private val sortLabels = listOf(
    FileSort.NEWEST to R.string.sort_newest,
    FileSort.OLDEST to R.string.sort_oldest,
    FileSort.NAME to R.string.sort_name,
    FileSort.LARGEST to R.string.sort_largest,
)

/** Search field with the sort menu beside it, and a chip per file kind when there is a choice. */
@Composable
private fun FileControls(
    query: String,
    onQuery: (String) -> Unit,
    kinds: List<FileKind>,
    kind: FileKind?,
    onKind: (FileKind?) -> Unit,
    sort: FileSort,
    onSort: (FileSort) -> Unit,
) {
    // Hide the keyboard but keep focus in the field: clearing focus lets a hardware Enter key-up
    // land on the top bar's back button and leave the screen.
    val keyboard = LocalSoftwareKeyboardController.current
    var sortOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            StickerField(
                query,
                onQuery,
                stringResource(R.string.search_files),
                Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            )
            // The field reserves 5dp under itself for its shadow; match it to stay level.
            Box(Modifier.padding(bottom = 5.dp)) {
                RoundIconButton(Icons.AutoMirrored.Filled.Sort, stringResource(R.string.sort), { sortOpen = true })
                DropdownMenu(
                    sortOpen,
                    { sortOpen = false },
                    shape = CardShape,
                    containerColor = Color.White,
                    border = BorderStroke(2.dp, Ink),
                ) {
                    for ((option, label) in sortLabels) {
                        val picked = option == sort
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(label), fontWeight = FontWeight.Bold, color = if (picked) Cobalt else Ink)
                            },
                            onClick = { sortOpen = false; onSort(option) },
                            trailingIcon = if (picked) ({ Icon(Icons.Filled.Check, null, tint = Cobalt) }) else null,
                        )
                    }
                }
            }
        }
        if (kinds.size > 1) {
            // Chips carry their own shadow padding, so the scroll container does not clip it.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StickerChip(stringResource(R.string.kind_all), kind == null) { onKind(null) }
                for ((index, entry) in kindLabels.filter { it.first in kinds }.withIndex()) {
                    val (option, label) = entry
                    StickerChip(stringResource(label), kind == option, StickerShadows[index % StickerShadows.size]) {
                        onKind(option)
                    }
                }
            }
        }
    }
}

@Composable
private fun DateLabel(day: LocalDate?) {
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    Text(
        day?.format(formatter).orEmpty(),
        Modifier.fillMaxWidth().height(22.dp),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = Muted,
        maxLines = 1,
        softWrap = false,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    val label = stringResource(R.string.add_files)
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(CardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        val stroke = 2.dp.toPx()
        drawRoundRect(
            Muted,
            Offset(stroke / 2, stroke / 2),
            Size(size.width - stroke, size.height - stroke),
            CornerRadius(12.dp.toPx()),
            style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))),
        )
        val plus = size.width * 0.17f
        drawLine(Ink, Offset(center.x - plus, center.y), Offset(center.x + plus, center.y), 3.dp.toPx(), StrokeCap.Round)
        drawLine(Ink, Offset(center.x, center.y - plus), Offset(center.x, center.y + plus), 3.dp.toPx(), StrokeCap.Round)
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
    // The whole cell is the touch target; the press ripple shows on the tile only.
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.combinedClickable(interaction, indication = null, onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DateLabel(day)
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .sticker(CardShape, fill = Wash, shadow = stickerColor(file.extension)).clip(CardShape)
                .indication(interaction, ripple()),
        ) {
            val image = if (file.isImage) rememberThumbnail(file, thumbnail) else null
            if (image != null) {
                Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                // The thumbnail covers the tile's own outline, so draw it again on top.
                Box(Modifier.fillMaxSize().border(2.dp, Ink, CardShape))
            }
            if (file.extension.isNotEmpty()) {
                Text(
                    file.extension,
                    Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        .background(Mango, CircleShape).border(1.5.dp, Ink, CircleShape)
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Ink,
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            file.baseName,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 15.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            file.uploader,
            color = Muted,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun rememberThumbnail(cloudFile: CloudFile, load: suspend (CloudFile) -> File?): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(null, cloudFile.id) {
        val file = load(cloudFile)
        value = if (file == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                // Start from the safe size: a very long, thin picture never gets there by its short side.
                var sample = sampleSize(bounds.outWidth, bounds.outHeight)
                while (bounds.outWidth / (sample * 2) >= 256 && bounds.outHeight / (sample * 2) >= 256) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bitmap
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    StickerDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.set_password),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(stringResource(R.string.password_hint), color = Muted)
                StickerField(
                    password,
                    { password = it },
                    stringResource(R.string.enter_password),
                    password = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (password.isNotEmpty()) onSave(password) }),
                )
            }
        },
        confirmButton = { DialogButton(stringResource(R.string.save), { onSave(password) }, enabled = password.isNotEmpty()) },
        dismissButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}
