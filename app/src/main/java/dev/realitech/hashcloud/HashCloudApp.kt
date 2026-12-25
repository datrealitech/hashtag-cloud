package dev.realitech.hashcloud

import android.app.Application
import dev.realitech.hashcloud.data.CloudRepository
import dev.realitech.hashcloud.data.FileSessionStore
import dev.realitech.hashcloud.data.SupabaseApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

class HashCloudApp : Application() {
    /** For uploads, which must finish and report even after the screen is closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val repository: CloudRepository by lazy {
        val api = SupabaseApi(
            BuildConfig.SUPABASE_URL,
            BuildConfig.SUPABASE_KEY,
            FileSessionStore(File(filesDir, "session.json")),
        )
        CloudRepository(api, cacheDir)
    }

    val newFiles: NewFilesNotifier by lazy { NewFilesNotifier(this, repository) }
}
