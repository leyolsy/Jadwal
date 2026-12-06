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
 * Exact-alarm permission can flip while the app is closed (plan §4.5-6); re-run the
 * diff so the armed mode and the persisted [ScheduleResult] match the new state.
 */
class ExactAlarmStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                try {
                    NotificationScheduler.get(context).reconcile(
                        trigger = TimeCheckTrigger.RECONCILE,
                        forceRearm = true,
                    )
                } finally {
                    WidgetRefreshScheduler.refresh(context)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Exact-alarm reconcile failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "ExactAlarmReceiver"
    }
}
