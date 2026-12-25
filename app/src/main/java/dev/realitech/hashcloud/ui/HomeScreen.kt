package dev.realitech.hashcloud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.AppState
import dev.realitech.hashcloud.data.Hashtag

private enum class HomeDialog { Options, Create, Join }

/** Creates or joins a hashtag, then calls back with its id or an error string resource. */
typealias SubmitHashtag = (join: Boolean, name: String, password: String, onDone: (String?, Int?) -> Unit) -> Unit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: AppState,
    onProfile: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    onSubmit: SubmitHashtag,
    onRemove: (String) -> Unit,
    /** Null while the paid plan is not on sale; the offer button is then hidden. */
    onPlus: (() -> Unit)?,
    /** Hashtag name from an invite link: opens the Join dialog with it, then [onInviteShown] is called. */
    invite: String? = null,
    onInviteShown: () -> Unit = {},
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<HomeDialog?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var joinName by rememberSaveable { mutableStateOf("") }
    val hashtags = state.sharedHashtags
    if (hashtags.isEmpty()) editing = false
    LaunchedEffect(invite) {
        if (invite != null) {
            joinName = invite
            dialog = HomeDialog.Join
            onInviteShown()
        }
    }

    Column(Modifier.fillMaxSize().background(Wash)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier.sticker(CircleShape, offset = 2.dp).clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onProfile)
                        .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Person, null, Modifier.size(20.dp), tint = Ink)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        state.user?.name.orEmpty(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (hashtags.isNotEmpty()) {
                DialogButton(stringResource(if (editing) R.string.done else R.string.edit), { editing = !editing })
            }
        }
        Headline(stringResource(R.string.my_hashtags), Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp))

        PullToRefreshBox(refreshing, onRefresh, Modifier.weight(1f).fillMaxWidth()) {
            if (hashtags.isEmpty()) {
                Text(
                    stringResource(R.string.no_hashtags),
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wrapContentSize(),
                    color = Muted,
                    fontSize = 17.sp,
                )
            } else {
                // The hashtag cloud: every hashtag is a tilted sticker.
                FlowRow(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 22.dp, top = 22.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    hashtags.forEach { hashtag ->
                        HashtagChip(hashtag, editing) { if (editing) deleting = hashtag.id else onOpen(hashtag.id) }
                    }
                }
            }
            Box(
                Modifier.align(Alignment.BottomEnd).padding(20.dp).size(60.dp).sticker(CircleShape, fill = Mango)
                    .clip(CircleShape).clickable(role = Role.Button) { dialog = HomeDialog.Options },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, stringResource(R.string.add), Modifier.size(30.dp), tint = Ink) }
        }

        Column(
            Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Color.White)
                .drawBehind { drawLine(Ink, Offset.Zero, Offset(size.width, 0f), 2.dp.toPx()) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(formatSize(state.usedBytes), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                StorageBar(state.usedBytes, state.quotaBytes, Modifier.weight(1f))
                Text(formatSize(state.quotaBytes), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            // Both buttons take the height of the taller one when a label wraps.
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    stringResource(R.string.personal_storage),
                    { state.personal?.let { onOpen(it.id) } },
                    Modifier.weight(1f).fillMaxHeight(),
                    container = Mango,
                    content = Ink,
                    icon = { Icon(Icons.Outlined.Lock, null) },
                )
                if (onPlus != null && state.user?.plus != true) {
                    PillButton(
                        stringResource(R.string.limited_offer),
                        onPlus,
                        Modifier.weight(1f).fillMaxHeight(),
                        icon = { Icon(Icons.Outlined.Storage, null) },
                    )
                }
            }
        }
    }

    when (dialog) {
        HomeDialog.Options -> StickerDialog(
            onDismiss = { dialog = null },
            title = stringResource(R.string.select_option),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OptionRow(Icons.Filled.Add, stringResource(R.string.create_hashtag)) { dialog = HomeDialog.Create }
                    OptionRow(Icons.Filled.Link, stringResource(R.string.join_hashtag)) { joinName = ""; dialog = HomeDialog.Join }
                }
            },
            confirmButton = {},
        )
        // Keyed so that a second invite link replaces the name in a dialog that is already open.
        HomeDialog.Create, HomeDialog.Join -> key(dialog, joinName) {
            HashtagNameDialog(
                join = dialog == HomeDialog.Join,
                onDismiss = { dialog = null },
                onSubmit = onSubmit,
                onDone = { id -> dialog = null; onOpen(id) },
                initialName = if (dialog == HomeDialog.Join) joinName else "",
            )
        }
        null -> {}
    }

    hashtags.firstOrNull { it.id == deleting }?.let { hashtag ->
        val owner = hashtag.ownerId == state.user?.id
        ConfirmDialog(
            title = stringResource(
                if (owner) R.string.delete_hashtag_title else R.string.leave_hashtag_title,
                hashtag.name,
            ),
            body = stringResource(if (owner) R.string.delete_hashtag_body else R.string.leave_hashtag_body),
            confirm = stringResource(if (owner) R.string.delete else R.string.leave),
            onDismiss = { deleting = null },
            onConfirm = { deleting = null; onRemove(hashtag.id) },
        )
    }
}

@Composable
private fun HashtagChip(hashtag: Hashtag, editing: Boolean, onClick: () -> Unit) {
    // Each hashtag keeps its own tilt and shadow colour; stickers straighten up while editing.
    val tilt = if (editing) 0f else (Math.floorMod(hashtag.name.hashCode(), 7) - 3).toFloat()
    val files = pluralStringResource(R.plurals.file_count, hashtag.files.size, hashtag.files.size)
    Row(
        Modifier.graphicsLayer { rotationZ = tilt }
            .sticker(CircleShape, shadow = if (editing) Danger else stickerColor(hashtag.name))
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = files, onClick = onClick)
            .padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "#${hashtag.name}",
            Modifier.weight(1f, fill = false),
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (hashtag.hasPassword) Icon(Icons.Filled.Lock, null, Modifier.size(15.dp), tint = Muted)
        if (editing) {
            Icon(Icons.Filled.Close, stringResource(R.string.delete), Modifier.size(18.dp), tint = Danger)
        } else {
            Text(
                hashtag.files.size.toString(),
                Modifier.background(Wash, CircleShape).padding(horizontal = 8.dp, vertical = 1.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Muted,
            )
        }
    }
}

@Composable
private fun HashtagNameDialog(
    join: Boolean,
    onDismiss: () -> Unit,
    onSubmit: SubmitHashtag,
    onDone: (String) -> Unit,
    initialName: String = "",
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var password by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var working by remember { mutableStateOf(false) }
    val passwordError = error == R.string.password_required || error == R.string.wrong_password ||
        error == R.string.too_many_attempts
    StickerDialog(
        onDismiss = onDismiss,
        title = stringResource(if (join) R.string.join_hashtag else R.string.create_hashtag),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StickerField(
                    name,
                    { name = it.removePrefix("#").take(30); error = null },
                    stringResource(R.string.hashtag_name_hint),
                    prefix = "#",
                    error = error?.takeIf { !passwordError }?.let { stringResource(it) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                    ),
                )
                if (join) {
                    StickerField(
                        password,
                        { password = it; error = null },
                        stringResource(R.string.password_optional),
                        password = true,
                        error = error?.takeIf { passwordError }?.let { stringResource(it) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                }
            }
        },
        confirmButton = {
            DialogButton(
                stringResource(if (join) R.string.join else R.string.create),
                {
                    working = true
                    onSubmit(join, name, password) { id, failure ->
                        working = false
                        error = failure
                        if (id != null) onDone(id)
                    }
                },
                enabled = name.isNotBlank() && !working,
            )
        },
        dismissButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}
