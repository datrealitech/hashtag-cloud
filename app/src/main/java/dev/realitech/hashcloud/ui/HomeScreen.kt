package dev.realitech.hashcloud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.AppState
import dev.realitech.hashcloud.data.CreateResult
import dev.realitech.hashcloud.data.Hashtag

private enum class HomeDialog { Options, Create, Join }

@Composable
fun HomeScreen(
    state: AppState,
    onProfile: () -> Unit,
    onOpen: (String) -> Unit,
    onCreate: (String) -> CreateResult,
    onDelete: (String) -> Unit,
    onPlus: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<HomeDialog?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val hashtags = state.sharedHashtags

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f, fill = false).clip(CircleShape).clickable(onClick = onProfile)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Person, null)
                Spacer(Modifier.width(8.dp))
                Text(
                    state.user?.name.orEmpty(),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.weight(1f))
            if (hashtags.isNotEmpty() || editing) {
                TextButton({ editing = !editing }) {
                    Text(
                        stringResource(if (editing) R.string.done else R.string.edit),
                        color = Ink,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Text(
            stringResource(R.string.my_hashtags),
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (hashtags.isEmpty()) {
                Text(
                    stringResource(R.string.no_hashtags),
                    Modifier.align(Alignment.Center),
                    color = Muted,
                    fontSize = 18.sp,
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(hashtags, key = { it.id }) { hashtag ->
                        HashtagRow(hashtag, editing, { onOpen(hashtag.id) }, { deleting = hashtag.id })
                    }
                }
            }
            FloatingActionButton(
                onClick = { dialog = HomeDialog.Options },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                containerColor = Yellow,
                contentColor = Ink,
                shape = RoundedCornerShape(16.dp),
            ) { Icon(Icons.Filled.Add, stringResource(R.string.add)) }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(formatSize(state.usedBytes), style = MaterialTheme.typography.bodyMedium)
            StorageBar(state.usedBytes, state.quotaBytes, Modifier.weight(1f))
            Text(formatSize(state.quotaBytes), style = MaterialTheme.typography.bodyMedium)
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(
                stringResource(R.string.personal_storage),
                { onOpen(Hashtag.PERSONAL_ID) },
                Modifier.weight(1f),
                icon = { Icon(Icons.Outlined.Lock, null) },
            )
            if (state.user?.plus != true) {
                PillButton(
                    stringResource(R.string.limited_offer),
                    onPlus,
                    Modifier.weight(1f),
                    container = Green,
                    content = Color.White,
                    icon = { Icon(Icons.Outlined.Storage, null) },
                )
            }
        }
    }

    when (dialog) {
        HomeDialog.Options -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.select_option)) },
            text = {
                Column {
                    OptionRow(Icons.Filled.Add, stringResource(R.string.create_hashtag)) { dialog = HomeDialog.Create }
                    OptionRow(Icons.Filled.Link, stringResource(R.string.join_hashtag)) { dialog = HomeDialog.Join }
                }
            },
            confirmButton = {},
        )
        HomeDialog.Create -> HashtagNameDialog(
            title = stringResource(R.string.create_hashtag),
            confirm = stringResource(R.string.create),
            onDismiss = { dialog = null },
            onSubmit = { name ->
                when (val result = onCreate(name)) {
                    is CreateResult.Created -> { dialog = null; onOpen(result.id); null }
                    CreateResult.Invalid -> R.string.hashtag_invalid
                    CreateResult.Duplicate -> R.string.hashtag_duplicate
                }
            },
        )
        HomeDialog.Join -> HashtagNameDialog(
            title = stringResource(R.string.join_hashtag),
            confirm = stringResource(R.string.join),
            onDismiss = { dialog = null },
            onSubmit = { R.string.join_unavailable },
        )
        null -> {}
    }

    hashtags.firstOrNull { it.id == deleting }?.let { hashtag ->
        ConfirmDialog(
            title = stringResource(R.string.delete_hashtag_title, hashtag.name),
            body = stringResource(R.string.delete_hashtag_body),
            confirm = stringResource(R.string.delete),
            onDismiss = { deleting = null },
            onConfirm = { deleting = null; onDelete(hashtag.id) },
        )
    }
}

@Composable
private fun HashtagRow(hashtag: Hashtag, editing: Boolean, onOpen: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Yellow), Alignment.Center) {
            Text("#", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "#${hashtag.name}",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val count = pluralStringResource(R.plurals.file_count, hashtag.files.size, hashtag.files.size)
            Text("$count · ${formatSize(hashtag.size)}", color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
        if (hashtag.hasPassword) Icon(Icons.Filled.Lock, null, Modifier.padding(8.dp).size(18.dp), tint = Muted)
        if (editing) {
            IconButton(onDelete) {
                Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun OptionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Yellow)
        Spacer(Modifier.width(20.dp))
        Text(label, fontSize = 18.sp, color = Ink)
    }
}

/** [onSubmit] returns an error string resource to show under the field, or null on success. */
@Composable
private fun HashtagNameDialog(
    title: String,
    confirm: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Int?,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                name,
                { name = it.removePrefix("#").take(30); error = null },
                singleLine = true,
                prefix = { Text("#") },
                label = { Text(stringResource(R.string.hashtag_name_hint)) },
                isError = error != null,
                supportingText = error?.let { { Text(stringResource(it)) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
            )
        },
        confirmButton = { DialogButton(confirm, { error = onSubmit(name) }, enabled = name.isNotBlank()) },
        dismissButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String?, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = body?.let { { Text(it) } },
        confirmButton = { DialogButton(confirm, onConfirm, color = MaterialTheme.colorScheme.error) },
        dismissButton = { DialogButton(stringResource(R.string.cancel), onDismiss) },
    )
}
