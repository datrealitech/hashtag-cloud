package dev.realitech.hashcloud.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import dev.realitech.hashcloud.R
import dev.realitech.hashcloud.data.AppState
import kotlinx.coroutines.launch

// TODO: point these at the real legal pages before release.
private const val TERMS_URL = "https://example.com/terms"
private const val PRIVACY_URL = "https://example.com/privacy"

// TODO: read the localized price from Play Billing once the subscription product exists.
private const val PLUS_PRICE = "₫30,000"

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(context.getString(it.res, *it.args)) }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().background(Color.White)) {
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Yellow))
            Box(Modifier.weight(1f).navigationBarsPadding()) {
                if (state.user == null) SignedOut(vm) else SignedIn(vm, state, rememberNavController())
            }
        }
    }
}

@Composable
private fun SignedOut(vm: AppViewModel) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var localDialog by rememberSaveable { mutableStateOf(false) }

    LoginScreen(
        onSignIn = {
            val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
            if (clientId.isBlank()) {
                localDialog = true
            } else scope.launch {
                try {
                    val profile = googleSignIn(context, clientId)
                    vm.signIn(profile.name, profile.email)
                } catch (e: GetCredentialCancellationException) {
                    // User closed the sheet.
                } catch (e: Exception) {
                    vm.notify(R.string.sign_in_failed)
                }
            }
        },
        onNeedConsent = { vm.notify(R.string.accept_terms_first) },
        onOpenTerms = { uriHandler.openUri(TERMS_URL) },
        onOpenPrivacy = { uriHandler.openUri(PRIVACY_URL) },
    )
    if (localDialog) {
        LocalProfileDialog({ localDialog = false }) { name ->
            localDialog = false
            vm.signIn(name, null)
        }
    }
}

@Composable
private fun SignedIn(vm: AppViewModel, state: AppState, nav: NavHostController) {
    val context = LocalContext.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    val unlocked by vm.unlocked.collectAsStateWithLifecycle()
    val back: () -> Unit = { nav.popBackStack() }

    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                state = state,
                onProfile = { nav.navigate("profile") },
                onOpen = { nav.navigate("hashtag/$it") },
                onCreate = vm::createHashtag,
                onDelete = vm::deleteHashtag,
                onPlus = { nav.navigate("plus") },
            )
        }
        composable("hashtag/{id}") { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val hashtag = state.hashtag(id) ?: return@composable
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
                vm.addFiles(id, it)
            }
            HashtagScreen(
                hashtag = hashtag,
                locked = hashtag.hasPassword && id !in unlocked,
                busy = busy,
                actions = HashtagActions(
                    onBack = back,
                    onUnlock = { vm.unlock(id, it) },
                    onAddFiles = { picker.launch(arrayOf("*/*")) },
                    onOpenFile = {
                        if (!context.openFile(it, vm.blob(id, it))) vm.notify(R.string.no_app_to_open)
                    },
                    onShareFile = { context.shareFile(it, vm.blob(id, it)) },
                    onDeleteFile = { vm.deleteFile(id, it.id) },
                    onSetPassword = { vm.setPassword(id, it) },
                    onShareHashtag = { context.shareText("#${hashtag.name}") },
                    onDeleteHashtag = { nav.popBackStack(); vm.deleteHashtag(id) },
                    blob = { vm.blob(id, it) },
                ),
            )
        }
        composable("profile") {
            ProfileScreen(
                state = state,
                onBack = back,
                onSaveName = vm::rename,
                onPlus = { nav.navigate("plus") },
                onLogout = vm::signOut,
                onDeleteAccount = vm::deleteAccount,
            )
        }
        composable("plus") {
            PlusScreen(state.user?.plus == true, PLUS_PRICE, back, vm::setPlus)
        }
    }
}
