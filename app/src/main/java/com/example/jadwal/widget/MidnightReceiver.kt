package com.example.jadwal.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Refresh at a class boundary or local midnight and arm the next transition. */
class MidnightReceiver(
    private val refresh: suspend (Context) -> Unit = WidgetRefreshScheduler::refresh,
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                refresh(context)
            } catch (t: Throwable) {
                Log.w(TAG, "Midnight widget refresh failed", t)
            } finally {
                pending?.finish()
            }
        }
    }

    private companion object {
        const val TAG = "MidnightReceiver"
    }
}
