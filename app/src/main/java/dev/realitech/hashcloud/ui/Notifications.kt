package dev.realitech.hashcloud.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.realitech.hashcloud.NewFilesNotifier
import dev.realitech.hashcloud.R

/** Asks for the notification permission once, when there is first a shared hashtag to hear from. */
@SuppressLint("InlinedApi") // canAsk is false where the permission doesn't exist.
@Composable
fun AskToNotifyOnce(notifier: NewFilesNotifier, hasSharedHashtag: Boolean) {
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(hasSharedHashtag) {
        if (hasSharedHashtag && NewFilesNotifier.canAsk && notifier.enabled && !notifier.asked && !notifier.allowed) {
            notifier.asked = true
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** The on/off switch for new-file notifications. It shows off while the system blocks them. */
@SuppressLint("InlinedApi")
@Composable
fun NotificationSwitch(notifier: NewFilesNotifier) {
    val context = LocalContext.current
    // Not having been asked yet is no reason to show the switch as off.
    fun isOn() = notifier.enabled && (notifier.allowed || NewFilesNotifier.canAsk && !notifier.asked)
    var on by remember { mutableStateOf(isOn()) }
    var blockedDialog by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        on = isOn()
        blockedDialog = !notifier.allowed
    }
    // The user may come back from system settings.
    LifecycleResumeEffect(Unit) {
        on = isOn()
        onPauseOrDispose {}
    }

    StickerSwitch(stringResource(R.string.notify_new_files), on) { wanted ->
        notifier.setEnabled(wanted)
        if (wanted && !notifier.allowed) {
            if (NewFilesNotifier.canAsk) {
                notifier.asked = true
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                blockedDialog = true
            }
        }
        on = isOn()
    }
    if (blockedDialog) {
        StickerDialog(
            onDismiss = { blockedDialog = false },
            title = stringResource(R.string.notifications_blocked),
            text = { Text(stringResource(R.string.notifications_blocked_body), color = Muted) },
            confirmButton = {
                DialogButton(stringResource(R.string.open_settings), {
                    blockedDialog = false
                    val settings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    // Some devices ship without this screen.
                    runCatching { context.startActivity(settings) }
                })
            },
            dismissButton = { DialogButton(stringResource(R.string.cancel), { blockedDialog = false }) },
        )
    }
}
