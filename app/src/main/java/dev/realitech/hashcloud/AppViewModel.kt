package dev.realitech.hashcloud

import android.app.Application
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.realitech.hashcloud.data.CloudException
import dev.realitech.hashcloud.data.CloudException.Reason
import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.CloudRepository
import dev.realitech.hashcloud.data.IncomingFile
import dev.realitech.hashcloud.data.Member
import dev.realitech.hashcloud.data.ReportReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException

class UiMessage(@StringRes val res: Int, vararg val args: Any)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: CloudRepository = (app as HashCloudApp).repository
    val state = repo.state
    val newFiles: NewFilesNotifier = (app as HashCloudApp).newFiles

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Number of network operations in flight. */
    private val pending = MutableStateFlow(0)
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** A saved session exists; the profile may still be loading. */
    private val _hasSession = MutableStateFlow(repo.hasSession)
    val hasSession: StateFlow<Boolean> = _hasSession.asStateFlow()

    /** Hashtag name from an invite link, waiting for the Join dialog. */
    private val _pendingJoin = MutableStateFlow<String?>(null)
    val pendingJoin: StateFlow<String?> = _pendingJoin.asStateFlow()

    /** Files shared from another app, waiting for the user to pick a hashtag. */
    private val _pendingShare = MutableStateFlow<List<Uri>>(emptyList())
    val pendingShare: StateFlow<List<Uri>> = _pendingShare.asStateFlow()

    /** Hashtag id from a tapped notification, waiting to be opened. */
    private val _pendingOpen = MutableStateFlow<String?>(null)
    val pendingOpen: StateFlow<String?> = _pendingOpen.asStateFlow()

    init {
        // Every way in or out of an account ends up here, including an expired session.
        viewModelScope.launch(Dispatchers.IO) { _hasSession.collect { newFiles.sync() } }
        refresh()
    }

    /** Picks up an invite link, a tapped notification or shared files from the intent that opened the activity. */
    fun onIntent(intent: Intent) {
        NewFilesNotifier.hashtagIdFrom(intent)?.let { _pendingOpen.value = it }
        when (intent.action) {
            Intent.ACTION_VIEW -> Invite.nameFrom(intent.dataString)?.let { _pendingJoin.value = it }
            Intent.ACTION_SEND ->
                setPendingShare(listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)))
            Intent.ACTION_SEND_MULTIPLE -> setPendingShare(
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty().filterNotNull(),
            )
        }
    }

    private fun setPendingShare(uris: List<Uri>) {
        // Only content: URIs come with a read grant; a file: path could point into this app's own data.
        val readable = uris.filter { it.scheme == ContentResolver.SCHEME_CONTENT }
        if (readable.isNotEmpty()) _pendingShare.value = readable
    }

    fun consumePendingJoin() {
        _pendingJoin.value = null
    }

    fun consumePendingOpen() {
        _pendingOpen.value = null
    }

    fun discardPendingShare() {
        _pendingShare.value = emptyList()
    }

    /**
     * Uploads the shared files. The sender's read grant belongs to the activity that received the
     * intent and lasts until it is finished (it survives rotation), and it covers the whole app,
     * so [incoming] can read through the application's resolver for as long as this model lives.
     */
    fun addPendingShare(hashtagId: String) {
        val uris = _pendingShare.value
        discardPendingShare()
        addFiles(hashtagId, uris)
    }

    private var closed = false

    override fun onCleared() {
        closed = true
    }

    fun notify(@StringRes res: Int, vararg args: Any) {
        if (closed) {
            // An upload outlived the screen; nobody reads the channel any more.
            val app = getApplication<Application>()
            Toast.makeText(app, app.getString(res, *args), Toast.LENGTH_LONG).show()
            return
        }
        _messages.trySend(UiMessage(res, *args))
    }

    /** Runs [block] off the main thread, reports failures as a message and returns null for them. */
    private suspend fun <T> io(block: () -> T): T? {
        pending.update { it + 1 }
        _busy.value = true
        return try {
            withContext(Dispatchers.IO) { block() }
        } catch (e: CloudException) {
            notify(errorText(e.reason))
            null
        } finally {
            _busy.value = pending.updateAndGet { it - 1 } > 0
            _hasSession.value = repo.hasSession
        }
    }

    private fun run(block: () -> Unit) {
        viewModelScope.launch { io(block) }
    }

    fun refresh() {
        // The background check may have found the session expired in the meantime.
        if (repo.hasSession) run { repo.refresh() } else _hasSession.value = false
    }

    fun signInWithGoogle(idToken: String, nonce: String, name: String) = run { repo.signInWithGoogle(idToken, nonce, name) }

    fun signInAsGuest(name: String) = run { repo.signInAsGuest(name) }

    fun signOut() = run { repo.signOut() }

    fun deleteAccount() = run { repo.deleteAccount() }

    fun rename(name: String) {
        viewModelScope.launch { if (io { repo.rename(name) } != null) notify(R.string.username_saved) }
    }

    /** Creates or joins a hashtag; [onDone] gets its id, or an error to show under the name field. */
    fun submitHashtag(join: Boolean, name: String, password: String, onDone: (id: String?, error: Int?) -> Unit) {
        viewModelScope.launch {
            pending.update { it + 1 }
            _busy.value = true
            try {
                val id = withContext(Dispatchers.IO) {
                    if (join) repo.joinHashtag(name, password) else repo.createHashtag(name)
                }
                onDone(id, null)
            } catch (e: CloudException) {
                onDone(null, errorText(e.reason))
            } finally {
                _busy.value = pending.updateAndGet { it - 1 } > 0
                _hasSession.value = repo.hasSession
            }
        }
    }

    fun removeHashtag(id: String) = run { repo.removeHashtag(id) }

    fun setPassword(id: String, password: String?) {
        viewModelScope.launch {
            if (io { repo.setPassword(id, password) } != null) {
                notify(if (password.isNullOrEmpty()) R.string.password_removed else R.string.password_saved)
            }
        }
    }

    fun addFiles(hashtagId: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        getApplication<HashCloudApp>().scope.launch {
            val result = io { repo.addFiles(hashtagId, uris.map(::incoming)) } ?: return@launch
            if (result.added > 0) notify(R.string.files_added, result.added)
            if (result.tooLarge > 0) notify(R.string.files_too_large, result.tooLarge)
            if (result.failed > 0) notify(R.string.files_failed, result.failed)
        }
    }

    fun deleteFile(file: CloudFile) = run { repo.deleteFile(file) }

    fun reportFile(file: CloudFile, reason: ReportReason) {
        viewModelScope.launch { if (io { repo.reportFile(file, reason) } != null) notify(R.string.report_sent) }
    }

    fun blockUploader(file: CloudFile) {
        viewModelScope.launch { if (io { repo.blockUploader(file) } != null) notify(R.string.user_blocked, file.uploader) }
    }

    fun unblock(userId: String) = run { repo.unblock(userId) }

    /** A hashtag's members, or null when they can't be loaded (already reported as a message). */
    suspend fun members(hashtagId: String): List<Member>? = io { repo.members(hashtagId) }

    /** [onDone] runs after a successful removal, so the caller can reload its list. */
    fun removeMember(hashtagId: String, member: Member, onDone: () -> Unit) {
        viewModelScope.launch {
            if (io { repo.removeMember(hashtagId, member.id) } != null) {
                notify(R.string.member_removed, member.name)
                onDone()
            }
        }
    }

    /** Downloads [file] if needed, then hands the local copy to [use] on the main thread. */
    fun withBlob(file: CloudFile, use: (File) -> Unit) {
        viewModelScope.launch { io { repo.blob(file) }?.let(use) }
    }

    /** Local copy for a thumbnail, or null when it can't be fetched. Never reports errors. */
    suspend fun thumbnailBlob(file: CloudFile): File? =
        if (file.size > MAX_THUMBNAIL_SOURCE) null
        else withContext(Dispatchers.IO) { runCatching { repo.blob(file) }.getOrNull() }

    /** Local copy for the preview screen, or null when the download fails; that screen shows the error itself. */
    suspend fun previewBlob(file: CloudFile, onProgress: (Long) -> Unit): File? = withContext(Dispatchers.IO) {
        runCatching { repo.blob(file, onProgress) }.getOrNull()
            // The failure may have been an expired session.
            .also { _hasSession.value = repo.hasSession }
    }

    private fun incoming(uri: Uri): IncomingFile {
        val resolver = getApplication<Application>().contentResolver
        val name = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment ?: "file"
        return IncomingFile(name, resolver.getType(uri) ?: "application/octet-stream") {
            resolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
        }
    }

    private fun errorText(reason: Reason): Int = when (reason) {
        Reason.INVALID_NAME -> R.string.hashtag_invalid
        Reason.DUPLICATE -> R.string.hashtag_duplicate
        Reason.NOT_FOUND -> R.string.hashtag_not_found
        Reason.PASSWORD_REQUIRED -> R.string.password_required
        Reason.WRONG_PASSWORD -> R.string.wrong_password
        Reason.TOO_MANY_ATTEMPTS -> R.string.too_many_attempts
        Reason.GUEST_DISABLED -> R.string.guest_disabled
        Reason.SIGN_IN_FAILED -> R.string.sign_in_failed
        Reason.SESSION_EXPIRED -> R.string.session_expired
        Reason.NETWORK -> R.string.network_error
        Reason.UNKNOWN -> R.string.unknown_error
    }

    private companion object {
        const val MAX_THUMBNAIL_SOURCE = 8L * 1024 * 1024
    }
}
