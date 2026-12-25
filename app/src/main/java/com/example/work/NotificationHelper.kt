package com.example.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    const val CHANNEL_ID = "phobe_monitoring_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun sendCheckFailed(context: Context, monitorId: Long, siteName: String, statusCode: Int, detail: String) {
        val codeLabel = if (statusCode > 0) "HTTP $statusCode" else "Network error"
        val title = context.getString(R.string.notif_failed_title, siteName)
        val body = context.getString(R.string.notif_failed_body, codeLabel, detail)
        post(context, (1000L + monitorId).toInt(), title, body)
    }

    fun sendContentChanged(context: Context, monitorId: Long, siteName: String, responseTimeMs: Long) {
        val title = context.getString(R.string.notif_change_title, siteName)
        val body = context.getString(R.string.notif_change_body, responseTimeMs)
        post(context, (2000L + monitorId).toInt(), title, body)
    }

    fun sendWeeklyReportReady(context: Context, totalChecks: Int, avgUptime: Double) {
        val title = context.getString(R.string.notif_report_title)
        val body = context.getString(R.string.notif_report_body, totalChecks, avgUptime)
        post(context, 9001, title, body)
    }

    private fun post(context: Context, id: Int, title: String, body: String) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_autopilot)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
