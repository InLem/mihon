package eu.kanade.tachiyomi.data.library

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Receives external automation requests to update the library without launching an Activity.
 */
class LibraryUpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CHECK_LIBRARY_UPDATES) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                LibraryUpdateWorker.startNow(WorkManager.getInstance(appContext))
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CHECK_LIBRARY_UPDATES = "app.mihon.mod.action.CHECK_LIBRARY_UPDATES"
    }
}
