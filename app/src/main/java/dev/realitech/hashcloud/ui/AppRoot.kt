package dev.realitech.hashcloud.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.realitech.hashcloud.AppViewModel
import dev.realitech.hashcloud.BuildConfig
import dev.realitech.hashcloud.Invite
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.AppState
import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.Member
import dev.realitech.hashcloud.data.preview
import kotlinx.coroutines.launch

// The pages live in docs/ and are served from LEGAL_BASE_URL (see gradle.properties).
private val TERMS_URL = BuildConfig.LEGAL_BASE_URL.trimEnd('/') + "/terms.html"
private val PRIVACY_URL = BuildConfig.LEGAL_BASE_URL.trimEnd('/') + "/privacy.html"

// TODO: read the localized price from Play Billing once the subscription product exists.
private const val PLUS_PRICE = "₫30,000"

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val hasSession by vm.hasSession.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(context.getString(it.res, *it.args)) }
    }
    // Pick up other members' changes whenever the app comes back to the foreground.
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose {}
    }

    Scaffold(snackbarHost = {
            SnackbarHost(snackbar, Modifier.navigationBarsPadding().imePadding()) {
                Snackbar(it, shape = CardShape, containerColor = Ink, contentColor = Color.White)
            }
        }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().background(Wash)) {
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Wash))
            Box(Modifier.weight(1f).navigationBarsPadding().imePadding()) {
                val user = state.user
                when {
                    user != null -> SignedIn(vm, state, user.id, busy, rememberNavController())
                    hasSession -> Restoring(busy, vm::refresh, vm::signOut)
                    else -> SignedOut(vm, busy)
                }
            }
        }
    }
}

/** A saved session exists but the profile hasn't loaded, e.g. the app started offline. */
@Composable
private fun Restoring(busy: Boolean, onRetry: () -> Unit, onSignOut: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        CloudLogo(Modifier.size(140.dp))
        if (busy) {
            CircularProgressIndicator(color = Cobalt)
        } else {
            PillButton(stringResource(R.string.retry), onRetry)
            DialogButton(stringResource(R.string.logout), onSignOut)
        }
    }
}

@Composable
private fun SignedOut(vm: AppViewModel, busy: Boolean) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var guestDialog by rememberSaveable { mutableStateOf(false) }

    Box {
        LoginScreen(
            google = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank(),
            onSignIn = {
                val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
                if (clientId.isBlank()) {
                    guestDialog = true
                } else scope.launch {
                    try {
                        val google = googleSignIn(context, clientId)
                        vm.signInWithGoogle(google.idToken, google.nonce, google.name)
                    } catch (e: GetCredentialCancellationException) {
                        // User closed the sheet.
                    } catch (e: Exception) {
                        vm.notify(R.string.sign_in_failed)
                    }
                }
            },
            onNeedConsent = { vm.notify(R.string.accept_terms_first) },
            // openUri throws when the device has no browser.
            onOpenTerms = { runCatching { uriHandler.openUri(TERMS_URL) } },
            onOpenPrivacy = { runCatching { uriHandler.openUri(PRIVACY_URL) } },
        )
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint, trackColor = Wash)
    }
    if (guestDialog) {
        LocalProfileDialog({ guestDialog = false }) { name ->
            guestDialog = false
            vm.signInAsGuest(name)
        }
    }
}

@Composable
private fun SignedIn(vm: AppViewModel, state: AppState, userId: String, busy: Boolean, nav: NavHostController) {
    val context = LocalContext.current
    val back: () -> Unit = { nav.popBackStack() }
    // The paid plan stays out of reach until it can actually be bought.
    val openPlus: (() -> Unit)? = if (BuildConfig.PLUS_ENABLED) ({ nav.navigate("plus") }) else null
    val invite by vm.pendingJoin.collectAsStateWithLifecycle()
    val shared by vm.pendingShare.collectAsStateWithLifecycle()
    val opened by vm.pendingOpen.collectAsStateWithLifecycle()
    val joined = invite?.let { name -> state.sharedHashtags.firstOrNull { it.name == name } }

    val openExternally: (CloudFile) -> Unit = { file ->
        vm.withBlob(file) { if (!context.openFile(file, it)) vm.notify(R.string.no_app_to_open) }
    }
    val shareFile: (CloudFile) -> Unit = { file -> vm.withBlob(file) { context.shareFile(file, it) } }

    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                state = state,
                onProfile = { nav.navigate("profile") },
                refreshing = busy,
                onRefresh = vm::refresh,
                onOpen = { nav.navigate("hashtag/$it") },
                onSubmit = vm::submitHashtag,
                onRemove = vm::removeHashtag,
                onPlus = openPlus,
                invite = invite.takeIf { joined == null },
                onInviteShown = vm::consumePendingJoin,
            )
        }
        composable("hashtag/{id}") { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val hashtag = state.hashtag(id)
            if (hashtag == null) {
                // Deleted here or by its owner while this screen was open.
                LaunchedEffect(Unit) { nav.popBackStack("home", inclusive = false) }
                return@composable
            }
            LifecycleResumeEffect(id) {
                vm.newFiles.dismiss(id)
                onPauseOrDispose {}
            }
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
                vm.addFiles(id, it)
            }
            HashtagScreen(
                hashtag = hashtag,
                userId = userId,
                busy = busy,
                actions = HashtagActions(
                    onBack = back,
                    onRefresh = vm::refresh,
                    onAddFiles = {
                        try {
                            picker.launch(arrayOf("*/*"))
                        } catch (e: ActivityNotFoundException) {
                            vm.notify(R.string.no_file_picker)
                        }
                    },
                    onOpenFile = { file ->
                        if (file.preview == null) openExternally(file)
                        // Single top: a quick double tap must not open it twice.
                        else nav.navigate("hashtag/$id/files/${file.id}") { launchSingleTop = true }
                    },
                    onShareFile = shareFile,
                    onDeleteFile = vm::deleteFile,
                    onReportFile = vm::reportFile,
                    onBlockUploader = vm::blockUploader,
                    onSetPassword = { vm.setPassword(id, it) },
                    onShareHashtag = {
                        val link = Invite.url(BuildConfig.LEGAL_BASE_URL, hashtag.name)
                        context.shareText(context.getString(R.string.invite_message, hashtag.name, link))
                    },
                    onMembers = { nav.navigate("hashtag/$id/members") },
                    onRemoveHashtag = { vm.removeHashtag(id) },
                    thumbnail = vm::thumbnailBlob,
                ),
            )
        }
        composable("hashtag/{id}/files/{file}") { entry ->
            val hashtag = state.hashtag(entry.arguments?.getString("id").orEmpty())
            // Looked up in the live state, which leaves out files of blocked uploaders.
            val file = hashtag?.files?.firstOrNull { it.id == entry.arguments?.getString("file") }
            val type = file?.preview
            if (file == null || type == null) {
                // Deleted or hidden while open. By route, so a pop already under way is not doubled.
                LaunchedEffect(Unit) { nav.popBackStack("hashtag/{id}/files/{file}", inclusive = true) }
                return@composable
            }
            PreviewScreen(
                file = file,
                type = type,
                download = { onProgress -> vm.previewBlob(file, onProgress) },
                onBack = back,
                onShare = { shareFile(file) },
                onOpenExternally = { openExternally(file) },
            )
        }
        composable("hashtag/{id}/members") { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val hashtag = state.hashtag(id)
            if (hashtag == null) {
                // Deleted by its owner, or this user was removed, while the list was open.
                LaunchedEffect(Unit) { nav.popBackStack("home", inclusive = false) }
                return@composable
            }
            var members by remember { mutableStateOf<List<Member>?>(null) }
            var loadFailed by remember { mutableStateOf(false) }
            // Bumped to fetch the list again.
            var reload by remember { mutableIntStateOf(0) }
            LaunchedEffect(id, reload) {
                val loaded = vm.members(id)
                loadFailed = loaded == null
                if (loaded != null) members = loaded
            }
            MembersScreen(
                hashtag = hashtag,
                userId = userId,
                members = members,
                loadFailed = loadFailed,
                busy = busy,
                onBack = back,
                onRetry = { loadFailed = false; reload++ },
                onRemove = { member -> vm.removeMember(id, member) { reload++ } },
            )
        }
        composable("profile") {
            ProfileScreen(
                state = state,
                onBack = back,
                onSaveName = vm::rename,
                onPlus = openPlus,
                onUnblock = vm::unblock,
                notifications = { NotificationSwitch(vm.newFiles) },
                onLogout = vm::signOut,
                onDeleteAccount = vm::deleteAccount,
            )
        }
        composable("plus") {
            PlusScreen(state.user?.plus == true, PLUS_PRICE, back) { vm.notify(R.string.plus_unavailable) }
        }
    }

    // An invite link was opened: go to the hashtag if already a member, else to the Join dialog on home.
    LaunchedEffect(invite) {
        if (invite == null) return@LaunchedEffect
        if (joined != null) {
            vm.consumePendingJoin()
            nav.navigate("hashtag/${joined.id}") { popUpTo("home") }
        } else {
            nav.popBackStack("home", inclusive = false)
        }
    }
    // A notification was tapped. The hashtag may be gone by now; then home is good enough.
    LaunchedEffect(opened) {
        val id = opened ?: return@LaunchedEffect
        vm.consumePendingOpen()
        if (state.hashtag(id) != null) nav.navigate("hashtag/$id") { popUpTo("home") }
        else nav.popBackStack("home", inclusive = false)
    }
    AskToNotifyOnce(vm.newFiles, state.sharedHashtags.isNotEmpty())
    if (shared.isNotEmpty()) {
        ShareTargetDialog(shared.size, state, vm::discardPendingShare) { id ->
            vm.addPendingShare(id)
            nav.navigate("hashtag/$id") { popUpTo("home") }
        }
    }
}
