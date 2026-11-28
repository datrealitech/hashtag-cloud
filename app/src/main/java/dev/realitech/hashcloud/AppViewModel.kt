package dev.realitech.hashcloud

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.realitech.hashcloud.data.CloudFile
import dev.realitech.hashcloud.data.CloudRepository
import dev.realitech.hashcloud.data.CreateResult
import dev.realitech.hashcloud.data.IncomingFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException

class UiMessage(@StringRes val res: Int, vararg val args: Any)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: CloudRepository = (app as HashCloudApp).repository
    val state = repo.state

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** Password-protected hashtags opened in this app session. */
    private val _unlocked = MutableStateFlow(emptySet<String>())
    val unlocked: StateFlow<Set<String>> = _unlocked.asStateFlow()

    fun notify(@StringRes res: Int, vararg args: Any) {
        _messages.trySend(UiMessage(res, *args))
    }

    fun signIn(name: String, email: String?) = repo.signIn(name, email)

    fun signOut() {
        _unlocked.value = emptySet()
        repo.signOut()
    }

    fun deleteAccount() = repo.deleteAccount()

    fun rename(name: String) {
        if (name.isBlank()) return
        repo.rename(name)
        notify(R.string.username_saved)
    }

    fun setPlus(plus: Boolean) {
        repo.setPlus(plus)
        notify(if (plus) R.string.plus_demo_on else R.string.plus_demo_off)
    }

    fun createHashtag(name: String): CreateResult = repo.createHashtag(name)

    fun deleteHashtag(id: String) = repo.deleteHashtag(id)

    fun setPassword(id: String, password: String?) {
        viewModelScope.launch {
            withContext(Dispatchers.Default) { repo.setPassword(id, password) }
            _unlocked.update { it + id }
            notify(if (password.isNullOrEmpty()) R.string.password_removed else R.string.password_saved)
        }
    }

    fun unlock(id: String, password: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.Default) { repo.checkPassword(id, password) }
            if (ok) _unlocked.update { it + id } else notify(R.string.wrong_password)
        }
    }

    fun addFiles(hashtagId: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            val result = withContext(Dispatchers.IO) { repo.addFiles(hashtagId, uris.map(::incoming)) }
            _busy.value = false
            if (result.added > 0) notify(R.string.files_added, result.added)
            if (result.overQuota > 0) notify(R.string.files_over_quota, result.overQuota)
            if (result.failed > 0) notify(R.string.files_failed, result.failed)
        }
    }

    fun deleteFile(hashtagId: String, fileId: String) = repo.deleteFile(hashtagId, fileId)

    fun blob(hashtagId: String, file: CloudFile): File = repo.blob(hashtagId, file)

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
}
