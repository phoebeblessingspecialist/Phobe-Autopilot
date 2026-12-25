package com.example.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.PhobeAutopilotApp
import com.example.core.CheckFrequency
import com.example.data.ReportExporter
import com.example.data.db.MonitorEntity
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class MonitorCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val monitorId = inputData.getLong(KEY_MONITOR_ID, -1L)
        if (monitorId <= 0L) return Result.failure()

        val container = (applicationContext as PhobeAutopilotApp).container
        val prefs = container.preferences.preferences.first()
        if (!prefs.monitoringEnabled) return Result.success()

        val monitor = container.repository.getMonitorById(monitorId) ?: return Result.success()
        if (!monitor.isEnabled) return Result.success()

        container.checkRunner.executeMonitorCheck(monitor)
        return Result.success()
    }

    companion object {
        const val KEY_MONITOR_ID = "monitor_id"
    }
}

class WeeklyReportWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as PhobeAutopilotApp).container
        val monitors = container.repository.getAllMonitorsOnce()
        val results = container.repository.getAllResultsOnce()
        val report = ReportExporter.generateWeeklyReport(applicationContext, monitors, results)
        container.repository.insertReport(report)

        val prefs = container.preferences.preferences.first()
        if (prefs.notificationsEnabled && monitors.any { it.notifyWeeklyReport }) {
            NotificationHelper.sendWeeklyReportReady(
                context = applicationContext,
                totalChecks = report.totalChecks,
                avgUptime = report.uptimePercent,
            )
        }
        return Result.success()
    }
}

object MonitorScheduler {
    private const val WEEKLY_REPORT_WORK_NAME = "phobe_weekly_report"

    private fun uniqueName(monitorId: Long) = "phobe_monitor_$monitorId"

    fun scheduleMonitor(context: Context, monitor: MonitorEntity) {
        val wm = WorkManager.getInstance(context)
        if (!monitor.isEnabled) {
            wm.cancelUniqueWork(uniqueName(monitor.id))
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val data = workDataOf(MonitorCheckWorker.KEY_MONITOR_ID to monitor.id)
        val freq = CheckFrequency.entries.firstOrNull { it.name == monitor.frequency } ?: CheckFrequency.HOURLY

        if (freq == CheckFrequency.ONCE) {
            val req = OneTimeWorkRequestBuilder<MonitorCheckWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .addTag("monitor_${monitor.id}")
                .build()
            wm.enqueueUniqueWork(uniqueName(monitor.id), ExistingWorkPolicy.REPLACE, req)
        } else {
            val intervalMinutes = freq.intervalMinutes.coerceAtLeast(15L)
            val req = PeriodicWorkRequestBuilder<MonitorCheckWorker>(intervalMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(data)
                .addTag("monitor_${monitor.id}")
                .build()
            wm.enqueueUniquePeriodicWork(
                uniqueName(monitor.id),
                ExistingPeriodicWorkPolicy.UPDATE,
                req,
            )
        }
    }

    fun runNow(context: Context, monitorId: Long) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = OneTimeWorkRequestBuilder<MonitorCheckWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(MonitorCheckWorker.KEY_MONITOR_ID to monitorId))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "phobe_monitor_once_$monitorId",
            ExistingWorkPolicy.REPLACE,
            req,
        )
    }

    fun cancelMonitor(context: Context, monitorId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(monitorId))
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelAllWork()
    }

    fun scheduleWeeklyReport(context: Context) {
        val req = PeriodicWorkRequestBuilder<WeeklyReportWorker>(7L, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WEEKLY_REPORT_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            req,
        )
    }
}
