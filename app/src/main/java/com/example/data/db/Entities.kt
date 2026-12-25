package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "monitors")
data class MonitorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val host: String,
    val checkType: String,
    val viewport: String,
    val maxRunMinutes: Int,
    val frequency: String,
    val notifyOnFailure: Boolean,
    val notifyOnContentChange: Boolean,
    val notifyWeeklyReport: Boolean,
    val verificationToken: String,
    val verificationMethod: String,
    val isVerified: Boolean,
    val isEnabled: Boolean,
    val lastStatus: String,
    val lastCheckedAt: Long?,
    val lastResponseTimeMs: Long?,
    val lastStatusCode: Int?,
    val runCount: Int,
    val nextScheduledAt: Long?,
    val createdAt: Long,
    val notes: String = "",
)

@Entity(
    tableName = "check_results",
    foreignKeys = [
        ForeignKey(
            entity = MonitorEntity::class,
            parentColumns = ["id"],
            childColumns = ["monitorId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["monitorId"]),
        Index(value = ["monitorId", "checkedAt"], name = "idx_check_results_monitor_checked"),
    ],
)
data class CheckResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monitorId: Long,
    val checkedAt: Long,
    val status: String,
    val statusCode: Int,
    val responseTimeMs: Long,
    val title: String,
    val metaDescription: String,
    val headingsJson: String,
    val linksChecked: Int,
    val brokenLinksJson: String,
    val contentHash: String,
    val contentChanged: Boolean,
    val contentSummary: String,
    val contentTextSnippet: String,
    val screenshotPath: String?,
    val viewportUsed: String,
    val errorMessage: String?,
)

@Entity(tableName = "reports")
data class ReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val periodStart: Long,
    val periodEnd: Long,
    val generatedAt: Long,
    val uptimePercent: Double,
    val avgLoadTimeMs: Long,
    val totalChecks: Int,
    val totalFailures: Int,
    val totalContentChanges: Int,
    val summaryText: String,
    val filePath: String?,
)

@Entity(tableName = "network_connections")
data class NetworkConnectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val host: String,
    val port: Int,
    val username: String,
    val password: String,
    val isSelected: Boolean,
    val isBuiltIn: Boolean,
    val lastTestSuccess: Boolean?,
    val lastTestMessage: String?,
    val lastTestedAt: Long?,
)
