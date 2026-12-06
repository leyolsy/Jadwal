package com.example.jadwal.data

import android.content.Context
import com.example.jadwal.widget.WidgetRefreshScheduler

/** Narrow seam over the Glance/`AlarmManager` helpers so repositories stay testable. */
class WidgetRefresher(private val context: Context) {

    suspend fun refresh() {
        WidgetRefreshScheduler.refresh(context)
    }
}
