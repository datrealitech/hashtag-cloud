package dev.realitech.hashcloud

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import androidx.core.os.bundleOf
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.realitech.hashcloud.data.AppState
import dev.realitech.hashcloud.data.CloudRepository
import dev.realitech.hashcloud.data.NewFiles
import dev.realitech.hashcloud.data.SeenFiles
import dev.realitech.hashcloud.data.newFilesSince
import dev.realitech.hashcloud.data.seenFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Polls for files other people added to shared hashtags and posts one notification per hashtag. */
class NewFilesNotifier(private val context: Context, private val repo: CloudRepository) {
    private val settings = context.getSharedPreferences("notifications", Context.MODE_PRIVATE)
    private val seenStore = context.getSharedPreferences("seen_files", Context.MODE_PRIVATE)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val lock = Any()

    /** Started activities; there can briefly be two. */
    private val watchers = AtomicInteger()

    /** The user's own switch; the system may still block notifications, see [allowed]. */
    val enabled: Boolean get() = settings.getBoolean(ENABLED, true)

    /** False when the permission is missing or the app or its channel is turned off in system settings. */
    val allowed: Boolean
        get() = manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    /** Whether the permission prompt was already shown, by us or by the switch in the profile. */
    var asked: Boolean
        get() = settings.getBoolean(ASKED, false)
        set(value) = settings.edit { putBoolean(ASKED, value) }

    fun setEnabled(on: Boolean) {
        settings.edit { putBoolean(ENABLED, on) }
        sync()
    }

    /** Schedules or cancels the job to match the session and the switch; forgets everything once signed out. */
    fun sync() {
        val work = WorkManager.getInstance(context)
        if (repo.hasSession && enabled) {
            val request = PeriodicWorkRequestBuilder<NewFilesWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        } else {
            work.cancelUniqueWork(WORK)
        }
        synchronized(lock) {
            if (repo.hasSession) return
            seenStore.edit(commit = true) { clear() }
            manager.cancelAll()
        }
    }

    /** Runs while the app is on screen: whatever it loads, the user gets to see there. */
    suspend fun watch() {
        watchers.incrementAndGet()
        try {
            withContext(Dispatchers.IO) { repo.state.collect(::remember) }
        } finally {
            watchers.decrementAndGet()
        }
    }

    private fun remember(state: AppState) = synchronized(lock) {
        val seen = state.seenFiles()
        // A state still in flight during sign-out must not bring the old baseline back.
        if (seen != null && repo.hasSession && seen != load()) save(seen)
    }

    /** One background check. Throws what [CloudRepository.refresh] throws. */
    fun check() {
        // An open app refreshes by itself, and the next check picks up whatever it missed.
        if (!repo.hasSession || !enabled || !allowed || watchers.get() > 0) return
        repo.refresh()
        synchronized(lock) {
            if (!repo.hasSession || !enabled || watchers.get() > 0) return
            val state = repo.state.value
            val fresh = state.newFilesSince(load())
            // Saved first: a crash while posting should lose a notification, not repeat it.
            state.seenFiles()?.let(::save)
            fresh.forEach(::post)
        }
    }

    fun dismiss(hashtagId: String) = manager.cancel(hashtagId, 0)

    private fun post(new: NewFiles) {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.new_files), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val hashtag = new.hashtag
        // This replaces the hashtag's earlier notification, so carry over the count still on display.
        val shown = manager.activeNotifications.firstOrNull { it.tag == hashtag.id }?.notification?.extras?.getInt(COUNT) ?: 0
        val count = shown + new.files.size
        val open = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN)
            // In the data rather than an extra, so that each hashtag gets its own PendingIntent.
            .setData(Uri.fromParts("hashtag", hashtag.id, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.notification))
            .setContentTitle(context.resources.getQuantityString(R.plurals.new_files_in, count, hashtag.name, count))
            .setContentText(new.files.singleOrNull()?.name?.takeIf { count == 1 })
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .addExtras(bundleOf(COUNT to count))
            .build()
        manager.notify(hashtag.id, 0, notification)
    }

    private fun load(): SeenFiles? {
        val userId = seenStore.getString(USER, null) ?: return null
        val files = seenStore.all.filterKeys { it.startsWith(HASHTAG) }.map { (key, ids) ->
            key.removePrefix(HASHTAG) to (ids as Set<*>).mapTo(HashSet()) { it as String }
        }
        return SeenFiles(userId, files.toMap(), seenStore.getStringSet(BLOCKED, null).orEmpty().toSet())
    }

    private fun save(seen: SeenFiles) = seenStore.edit(commit = true) {
        clear()
        putString(USER, seen.userId)
        putStringSet(BLOCKED, seen.blocked)
        seen.files.forEach { (id, files) -> putStringSet(HASHTAG + id, files) }
    }

    companion object {
        private const val ACTION_OPEN = "dev.realitech.hashcloud.OPEN_HASHTAG"
        private const val WORK = "new-files"
        private const val CHANNEL = "new_files"
        private const val COUNT = "dev.realitech.hashcloud.COUNT"
        private const val ENABLED = "enabled"
        private const val ASKED = "asked"
        private const val USER = "user"
        private const val BLOCKED = "blocked"
        private const val HASHTAG = "hashtag:"

        /** Before Android 13 there is no permission to ask for. */
        val canAsk: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        /** The hashtag id in a tapped notification's intent, or null for any other intent. */
        fun hashtagIdFrom(intent: Intent): String? =
            if (intent.action == ACTION_OPEN) intent.data?.schemeSpecificPart else null
    }
}

class NewFilesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        // The app's one repository: a second client would spend the rotating refresh token twice.
        val notifier = (applicationContext as HashCloudApp).newFiles
        try {
            notifier.check()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline, a captive portal's reply or an expired session: the next period tries again.
        }
        // Stops the job if the session turned out to be gone.
        notifier.sync()
        Result.success()
    }
}
