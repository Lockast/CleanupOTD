package com.jcmouren.cleanuponthisday.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jcmouren.cleanuponthisday.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        CoroutineScope(Dispatchers.IO).launch {
            val prefs = AppPreferences(context)
            if (prefs.reminderEnabled.first()) {
                ReminderWorker.schedule(
                    context,
                    prefs.reminderHour.first(),
                    prefs.reminderMinute.first()
                )
            }
        }
    }
}
