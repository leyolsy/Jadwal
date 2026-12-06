package com.example.jadwal.boot

import android.app.Application

/**
 * Process owner. Nothing is read, scheduled or prompted here: the splash holds
 * until [BootViewModel] has loaded the stores off the main thread (sketch §4.5-1).
 */
class JadwalApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
