package dev.realitech.hashcloud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.AppState

@Composable
fun ProfileScreen(
    state: AppState,
    onBack: () -> Unit,
    onSaveName: (String) -> Unit,
    /** Null while the paid plan is not on sale. */
    onPlus: (() -> Unit)?,
    onUnblock: (String) -> Unit,
    notifications: @Composable () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val user = state.user ?: return
    var name by rememberSaveable(user.name) { mutableStateOf(user.name) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        TopBar(stringResource(R.string.my_profile), onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Headline(stringResource(R.string.username), large = false)
            StickerField(name, { name = it.take(40) }, stringResource(R.string.name_hint))
            PillButton(
                stringResource(R.string.save_username),
                { onSaveName(name) },
                enabled = name.isNotBlank() && name.trim() != user.name,
            )

            Spacer(Modifier.height(10.dp))
            Headline(stringResource(R.string.storage), large = false)
            StorageBar(state.usedBytes, state.quotaBytes, Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.storage_used, formatSize(state.usedBytes), formatSize(state.quotaBytes)),
                color = Muted,
            )
            if (onPlus != null) {
                PillButton(
                    stringResource(if (user.plus) R.string.plus_active else R.string.plus_badge),
                    onPlus,
                    container = Mango,
                    content = Ink,
                )
            }

            Spacer(Modifier.height(10.dp))
            Headline(stringResource(R.string.notifications), large = false)
            notifications()

            if (state.blocked.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Headline(stringResource(R.string.blocked_people), large = false)
                for (person in state.blocked) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(person.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        DialogButton(stringResource(R.string.unblock), { onUnblock(person.id) })
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Headline(stringResource(R.string.user), large = false)
            PillButton(stringResource(R.string.logout), onLogout, Modifier.fillMaxWidth(), container = Color.White, content = Ink)
            PillButton(stringResource(R.string.delete_account), { confirmDelete = true }, Modifier.fillMaxWidth(), container = Danger)
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_account),
            body = stringResource(R.string.delete_account_body),
            confirm = stringResource(R.string.delete),
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; onDeleteAccount() },
        )
    }
}
