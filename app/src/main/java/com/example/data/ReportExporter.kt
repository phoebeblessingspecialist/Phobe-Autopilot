package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.core.MonitorStatus
import com.example.data.db.CheckResultEntity
import com.example.data.db.MonitorEntity
import com.example.data.db.ReportEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {
    private val fileTimestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
    private val displayDate = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    private val shortDate = SimpleDateFormat("MMM d", Locale.US)

    fun exportRunsToCsv(
        context: Context,
        monitorsById: Map<Long, MonitorEntity>,
        results: List<CheckResultEntity>,
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "phobe_runs_${fileTimestamp.format(Date())}.csv")
        val sb = StringBuilder()
        sb.appendLine("Timestamp,Monitor,URL,Status,StatusCode,ResponseTimeMs,Viewport,Title,LinksChecked,ContentChanged,Error")
        results.forEach { r ->
            val monitor = monitorsById[r.monitorId]
            val fields = listOf(
                displayDate.format(Date(r.checkedAt)),
                monitor?.name ?: "Monitor #${r.monitorId}",
                monitor?.url ?: "",
                r.status,
                r.statusCode.toString(),
                r.responseTimeMs.toString(),
                r.viewportUsed,
                r.title,
                r.linksChecked.toString(),
                if (r.contentChanged) "Yes" else "No",
                r.errorMessage.orEmpty(),
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun generateWeeklyReport(
        context: Context,
        monitors: List<MonitorEntity>,
        results: List<CheckResultEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): ReportEntity {
        val weekAgo = nowMillis - 7L * 24L * 60L * 60L * 1000L
        val windowResults = results.filter { it.checkedAt >= weekAgo }
        val total = windowResults.size
        val failures = windowResults.count { it.status == MonitorStatus.FAILED.name }
        val changes = windowResults.count { it.contentChanged }
        val avgLoad = if (total > 0) windowResults.map { it.responseTimeMs }.average().toLong() else 0L
        val uptime = if (total > 0) ((total - failures) * 100.0) / total else 100.0

        val monitorsById = monitors.associateBy { it.id }
        val summarySb = StringBuilder()
        summarySb.appendLine("Phobe Autopilot Weekly Summary (${shortDate.format(Date(weekAgo))} – ${shortDate.format(Date(nowMillis))})")
        summarySb.appendLine("Total checks: $total | Uptime: ${"%.1f".format(Locale.US, uptime)}% | Avg load: ${avgLoad} ms | Failures: $failures | Content changes: $changes")
        summarySb.appendLine()
        if (monitors.isEmpty()) {
            summarySb.appendLine("No monitors configured during this period.")
        } else {
            monitors.forEach { m ->
                val mRuns = windowResults.filter { it.monitorId == m.id }
                val mFails = mRuns.count { it.status == MonitorStatus.FAILED.name }
                val mChanges = mRuns.count { it.contentChanged }
                val mAvg = if (mRuns.isNotEmpty()) mRuns.map { it.responseTimeMs }.average().toLong() else 0L
                val mUp = if (mRuns.isNotEmpty()) ((mRuns.size - mFails) * 100.0) / mRuns.size else 100.0
                summarySb.appendLine("• ${m.name} (${m.host}): ${"%.1f".format(Locale.US, mUp)}% uptime, ${mAvg} ms avg, $mFails failures, $mChanges changes (${mRuns.size} runs)")
            }
        }

        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val reportFile = File(dir, "weekly_report_${fileTimestamp.format(Date(nowMillis))}.txt")
        reportFile.writeText(summarySb.toString(), Charsets.UTF_8)

        val title = "Weekly Report (${shortDate.format(Date(weekAgo))} – ${shortDate.format(Date(nowMillis))})"
        return ReportEntity(
            title = title,
            periodStart = weekAgo,
            periodEnd = nowMillis,
            generatedAt = nowMillis,
            uptimePercent = uptime,
            avgLoadTimeMs = avgLoad,
            totalChecks = total,
            totalFailures = failures,
            totalContentChanges = changes,
            summaryText = summarySb.toString().trim(),
            filePath = reportFile.absolutePath,
        )
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /** Escapes CSV values and neutralizes spreadsheet formula injection. */
    private fun escapeCsv(raw: String): String {
        val neutralized = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
