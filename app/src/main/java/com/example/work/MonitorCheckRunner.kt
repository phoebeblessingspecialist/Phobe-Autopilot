package com.example.work

import android.content.Context
import com.example.core.CheckType
import com.example.core.ContentComparator
import com.example.core.DomainAllowlist
import com.example.core.MonitorStatus
import com.example.core.ViewportMode
import com.example.data.db.CheckResultEntity
import com.example.data.db.MonitorEntity
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.repo.PhobeRepository
import com.example.network.HtmlInspector
import com.example.network.OkHttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray

class MonitorCheckRunner(
    private val context: Context,
    private val repository: PhobeRepository,
    private val preferences: AppPreferencesRepository,
) {
    suspend fun executeMonitorCheck(
        monitor: MonitorEntity,
        viewportOverride: String? = null,
    ): CheckResultEntity = withContext(Dispatchers.IO) {
        val checkedAt = System.currentTimeMillis()
        val viewportUsed = viewportOverride ?: monitor.viewport
        val connection = repository.getSelectedConnection()
        val previous = repository.getLatestResultForMonitor(monitor.id)
        val timeoutSeconds = (monitor.maxRunMinutes.coerceIn(1, 10) * 15L).coerceAtMost(45L)
        val client = OkHttpClientFactory.create(connection, timeoutSeconds = timeoutSeconds)

        if (!DomainAllowlist.isAllowedUrl(monitor.url, monitor.host)) {
            val failed = CheckResultEntity(
                monitorId = monitor.id,
                checkedAt = checkedAt,
                status = MonitorStatus.FAILED.name,
                statusCode = 0,
                responseTimeMs = 0L,
                title = "",
                metaDescription = "",
                headingsJson = "[]",
                linksChecked = 0,
                brokenLinksJson = "[]",
                contentHash = "",
                contentChanged = false,
                contentSummary = "Blocked: target URL is outside the monitor domain.",
                contentTextSnippet = "",
                screenshotPath = null,
                viewportUsed = viewportUsed,
                errorMessage = "Invalid or disallowed target URL.",
            )
            persistAndNotify(monitor, failed)
            return@withContext failed
        }

        val start = System.currentTimeMillis()
        try {
            val request = Request.Builder().url(monitor.url).get().build()
            client.newCall(request).execute().use { response ->
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val finalHost = response.request.url.host
                if (!DomainAllowlist.isAllowedDomain(finalHost, monitor.host)) {
                    val blocked = CheckResultEntity(
                        monitorId = monitor.id,
                        checkedAt = checkedAt,
                        status = MonitorStatus.FAILED.name,
                        statusCode = response.code,
                        responseTimeMs = elapsed,
                        title = "",
                        metaDescription = "",
                        headingsJson = "[]",
                        linksChecked = 0,
                        brokenLinksJson = "[]",
                        contentHash = "",
                        contentChanged = false,
                        contentSummary = "Blocked redirect to external domain ($finalHost).",
                        contentTextSnippet = "",
                        screenshotPath = null,
                        viewportUsed = viewportUsed,
                        errorMessage = "Redirected outside verified domain: $finalHost",
                    )
                    persistAndNotify(monitor, blocked)
                    return@withContext blocked
                }

                val bodyHtml = response.body?.string().orEmpty()
                val parsed = HtmlInspector.parse(bodyHtml, monitor.url, monitor.host)
                val diff = ContentComparator.compare(
                    previousHash = previous?.contentHash?.takeIf { it.isNotBlank() },
                    previousText = previous?.contentTextSnippet?.takeIf { it.isNotBlank() },
                    currentHtmlOrText = bodyHtml,
                    isRawHtml = true,
                )
                val normalizedSnippet = ContentComparator.normalizeHtmlToText(bodyHtml).take(12_000)

                val brokenLinks = mutableListOf<String>()
                var linksChecked = 0
                if (monitor.checkType == CheckType.SITE_CRAWL.name) {
                    val toCrawl = parsed.internalLinks.take(10)
                    for (link in toCrawl) {
                        if (!DomainAllowlist.isAllowedUrl(link, monitor.host)) continue
                        linksChecked++
                        try {
                            val linkReq = Request.Builder().url(link).head().build()
                            client.newCall(linkReq).execute().use { lr ->
                                if (lr.code >= 400 || lr.code == 0) {
                                    brokenLinks.add("${lr.code} · $link")
                                }
                            }
                        } catch (e: Exception) {
                            brokenLinks.add("ERR · $link")
                        }
                    }
                } else {
                    linksChecked = parsed.internalLinks.size
                }

                var status = ContentComparator.classifyStatus(response.code, elapsed)
                if (brokenLinks.isNotEmpty() && status == MonitorStatus.HEALTHY) {
                    status = MonitorStatus.SLOW
                }

                val headingsArr = JSONArray().apply { parsed.headings.forEach { put(it) } }
                val brokenArr = JSONArray().apply { brokenLinks.forEach { put(it) } }

                val result = CheckResultEntity(
                    monitorId = monitor.id,
                    checkedAt = checkedAt,
                    status = status.name,
                    statusCode = response.code,
                    responseTimeMs = elapsed,
                    title = parsed.title,
                    metaDescription = parsed.metaDescription,
                    headingsJson = headingsArr.toString(),
                    linksChecked = linksChecked,
                    brokenLinksJson = brokenArr.toString(),
                    contentHash = diff.currentHash,
                    contentChanged = diff.changed,
                    contentSummary = diff.summary,
                    contentTextSnippet = normalizedSnippet,
                    screenshotPath = previous?.screenshotPath?.takeIf { monitor.checkType == CheckType.SCREENSHOT.name && it.isNotBlank() },
                    viewportUsed = ViewportMode.entries.firstOrNull { it.name == viewportUsed }?.label ?: viewportUsed,
                    errorMessage = if (response.isSuccessful) null else "HTTP ${response.code} ${response.message}",
                )
                persistAndNotify(monitor, result)
                result
            }
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val failed = CheckResultEntity(
                monitorId = monitor.id,
                checkedAt = checkedAt,
                status = MonitorStatus.FAILED.name,
                statusCode = 0,
                responseTimeMs = elapsed,
                title = "",
                metaDescription = "",
                headingsJson = "[]",
                linksChecked = 0,
                brokenLinksJson = "[]",
                contentHash = previous?.contentHash.orEmpty(),
                contentChanged = false,
                contentSummary = "Check failed before reading page content.",
                contentTextSnippet = previous?.contentTextSnippet.orEmpty(),
                screenshotPath = null,
                viewportUsed = viewportUsed,
                errorMessage = e.message ?: "Request failed",
            )
            persistAndNotify(monitor, failed)
            failed
        }
    }

    private suspend fun persistAndNotify(monitor: MonitorEntity, result: CheckResultEntity) {
        repository.insertResult(result)
        val intervalMs = com.example.core.CheckFrequency.entries
            .firstOrNull { it.name == monitor.frequency }
            ?.intervalMinutes?.times(60_000L) ?: 0L
        val nextAt = if (monitor.isEnabled && intervalMs > 0L) result.checkedAt + intervalMs else null

        repository.updateMonitor(
            monitor.copy(
                lastStatus = result.status,
                lastCheckedAt = result.checkedAt,
                lastResponseTimeMs = result.responseTimeMs,
                lastStatusCode = result.statusCode,
                runCount = monitor.runCount + 1,
                nextScheduledAt = nextAt,
            ),
        )

        val prefs = preferences.preferences.first()
        if (!prefs.notificationsEnabled) return

        if (result.status == MonitorStatus.FAILED.name && monitor.notifyOnFailure) {
            NotificationHelper.sendCheckFailed(
                context = context,
                monitorId = monitor.id,
                siteName = monitor.name,
                statusCode = result.statusCode,
                detail = result.errorMessage ?: "Site did not respond cleanly",
            )
        } else if (result.contentChanged && monitor.notifyOnContentChange) {
            NotificationHelper.sendContentChanged(
                context = context,
                monitorId = monitor.id,
                siteName = monitor.name,
                responseTimeMs = result.responseTimeMs,
            )
        }
    }
}
