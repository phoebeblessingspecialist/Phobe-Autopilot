package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.data.db.PhobeAutopilotDatabase
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.repo.PhobeRepository
import com.example.work.MonitorCheckRunner
import com.example.work.MonitorScheduler
import com.example.work.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Application) {
    private val database = PhobeAutopilotDatabase.getInstance(context)
    val preferences = AppPreferencesRepository(context)
    val repository = PhobeRepository(
        monitorDao = database.monitorDao(),
        checkResultDao = database.checkResultDao(),
        reportDao = database.reportDao(),
        networkDao = database.networkConnectionDao(),
    )
    val checkRunner = MonitorCheckRunner(
        context = context,
        repository = repository,
        preferences = preferences,
    )
}

class PhobeAutopilotApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannel(this)
        appScope.launch {
            container.repository.ensureDefaultConnections()
        }
        try {
            MonitorScheduler.scheduleWeeklyReport(this)
        } catch (_: IllegalStateException) {
            // Safe fallback if WorkManager provider is not yet initialized in isolated test hosts
        }
    }
}
