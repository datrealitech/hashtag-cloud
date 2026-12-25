package dev.realitech.hashcloud

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

/**
 * Runs the new-files check at once, since WorkManager refuses to run a periodic job early:
 * adb shell am broadcast -n dev.realitech.hashcloud/.CheckNowReceiver
 */
class CheckNowReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<NewFilesWorker>().build())
    }
}
