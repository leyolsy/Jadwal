package com.example.jadwal.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.jadwal.widget.WidgetRefreshScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * A timezone or clock change moves every wall-clock reminder, so recompute the week.
 * The source app had no receiver here (sketch §4.5-9).
 */
class TimeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val forceRearm = intent.action != Intent.ACTION_DATE_CHANGED
        CoroutineScope(Dispatchers.Default).launch {
            try {
                try {
                    NotificationScheduler.get(context).reconcile(
                        trigger = TimeCheckTrigger.TIME_CHANGE,
                        forceRearm = forceRearm,
                    )
                } finally {
                    WidgetRefreshScheduler.refresh(context)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Time-change reconcile failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "TimeChangeReceiver"
    }
}
