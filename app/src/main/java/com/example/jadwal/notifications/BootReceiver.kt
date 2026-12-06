package com.example.jadwal.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.jadwal.widget.WidgetRefreshScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** A reboot or an app update drops the AlarmManager queue, so re-arm the whole week. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                try {
                    NotificationScheduler.get(context).reconcile(
                        trigger = TimeCheckTrigger.BOOT,
                        forceRearm = true,
                    )
                } finally {
                    WidgetRefreshScheduler.refresh(context)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Boot reconcile failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
