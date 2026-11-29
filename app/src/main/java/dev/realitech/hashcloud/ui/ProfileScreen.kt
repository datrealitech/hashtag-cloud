package dev.realitech.hashcloud.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.AppState

@Composable
fun ProfileScreen(
    state: AppState,
    onBack: () -> Unit,
    onSaveName: (String) -> Unit,
    onPlus: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val user = state.user ?: return
    var name by rememberSaveable(user.name) { mutableStateOf(user.name) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        YellowTopBar(stringResource(R.string.my_profile), onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(stringResource(R.string.username))
            TextField(
                name,
                { name = it.take(40) },
                Modifier.fillMaxWidth(),
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Ink,
                    cursorColor = Ink,
                ),
            )
            PillButton(
                stringResource(R.string.save_username),
                { onSaveName(name) },
                enabled = name.isNotBlank() && name.trim() != user.name,
            )

            Spacer(Modifier.height(16.dp))
            SectionTitle(stringResource(R.string.storage))
            StorageBar(state.usedBytes, state.quotaBytes, Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.storage_used, formatSize(state.usedBytes), formatSize(state.quotaBytes)),
                color = Muted,
            )
            PillButton(
                stringResource(if (user.plus) R.string.plus_active else R.string.plus_badge),
                onPlus,
            )

            Spacer(Modifier.height(16.dp))
            SectionTitle(stringResource(R.string.user))
            PillButton(stringResource(R.string.logout), onLogout, Modifier.fillMaxWidth())
            PillButton(
                stringResource(R.string.delete_account),
                { confirmDelete = true },
                Modifier.fillMaxWidth(),
                container = MaterialTheme.colorScheme.error,
                content = Color.White,
            )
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

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color(0xFF3A3A44))
}
