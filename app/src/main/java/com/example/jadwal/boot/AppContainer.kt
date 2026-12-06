package com.example.jadwal.boot

import android.content.Context
import android.util.Log
import com.example.jadwal.BuildConfig
import com.example.jadwal.data.LibraryRepository
import com.example.jadwal.data.LibraryStore
import com.example.jadwal.data.OverrideStore
import com.example.jadwal.data.ProfileRepository
import com.example.jadwal.data.ProfileStore
import com.example.jadwal.data.SettingsRepository
import com.example.jadwal.data.SettingsStore
import com.example.jadwal.data.ShareService
import com.example.jadwal.data.TimetableRepository
import com.example.jadwal.data.TimetableStore
import com.example.jadwal.data.WidgetRefresher
import com.example.jadwal.data.jadwalDataStore
import com.example.jadwal.data.legacy.LegacyMigration
import com.example.jadwal.data.legacy.LegacyPrefsReader
import com.example.jadwal.deeplink.DeeplinkBus
import com.example.jadwal.notifications.NotificationChannels
import com.example.jadwal.notifications.NotificationScheduler
import com.example.jadwal.update.ApkDownloader
import com.example.jadwal.update.ApkInstaller
import com.example.jadwal.update.UpdateChecker
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manual constructor injection; no DI framework and no work in [JadwalApplication]. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.jadwalDataStore
    private val postReadyStarted = AtomicBoolean(false)

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val deeplinkBus = DeeplinkBus()
    val shareService = ShareService(appContext)

    private val settingsStore = SettingsStore(dataStore)
    val updateChecker = UpdateChecker(settingsStore, currentVersion = { BuildConfig.VERSION_NAME })
    val apkDownloader = ApkDownloader(appContext, settingsStore)
    val apkInstaller = ApkInstaller(appContext)

    private val timetableStore = TimetableStore(dataStore)
    private val overrideStore = OverrideStore(dataStore)
    private val libraryStore = LibraryStore(dataStore)
    private val profileStore = ProfileStore(dataStore)
    val scheduler = NotificationScheduler.get(appContext)
    private val widgetRefresher = WidgetRefresher(appContext)
    private val legacyMigration = LegacyMigration(LegacyPrefsReader(appContext), dataStore)

    val settingsRepository = SettingsRepository(settingsStore, appScope, scheduler, widgetRefresher)
    val timetableRepository = TimetableRepository(
        timetableStore = timetableStore,
        overrideStore = overrideStore,
        settingsRepository = settingsRepository,
        scheduler = scheduler,
        widgetRefresher = widgetRefresher,
        scope = appScope,
    )
    val libraryRepository = LibraryRepository(libraryStore, timetableRepository, appScope)
    val profileRepository = ProfileRepository(profileStore, timetableRepository, appScope)

    /**
     * Runs the one-shot legacy migration before the first read, then loads the
     * timetable and settings in parallel. Called from [BootViewModel] on IO.
     */
    suspend fun loadBoot(): BootSnapshot = withContext(Dispatchers.IO) {
        runCatching { legacyMigration.run() }
            .onFailure {
                if (it is CancellationException) throw it
                Log.w(TAG, "Legacy migration failed; continuing on DataStore", it)
            }

        coroutineScope {
            val settings = async { settingsRepository.load() }
            val timetable = async { timetableRepository.load() }
            settings.await()
            timetable.await()
        }

        settingsRepository.startObserving()
        timetableRepository.startObserving()

        val settings = settingsRepository.snapshot()
        BootSnapshot(
            settings = BootSettings(settings.themeMode, settings.accentName, settings.periodCount),
            startOnHome = timetableRepository.timetable.value != null,
        )
    }

    /**
     * Effects that may run after the first frame. Each failure is isolated so one
     * dead subsystem cannot stop the others; the scheduler persists its own result.
     */
    fun onReady(startOnHome: Boolean) {
        if (!postReadyStarted.compareAndSet(false, true)) return
        appScope.launch {
            runCatching { NotificationChannels.ensureCreated(appContext) }
                .onFailure { Log.w(TAG, "Notification channel creation failed", it) }
            if (startOnHome) {
                runCatching { scheduler.reconcile() }
                    .onFailure { Log.w(TAG, "Startup alarm reconcile failed", it) }
            }
            runCatching { widgetRefresher.refresh() }
                .onFailure { Log.w(TAG, "Startup widget refresh failed", it) }
        }
    }

    private companion object {
        const val TAG = "AppContainer"
    }
}
