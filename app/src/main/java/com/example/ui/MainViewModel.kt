package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.PhobeAutopilotApp
import com.example.core.CheckFrequency
import com.example.core.CheckType
import com.example.core.ContentComparator
import com.example.core.MonitorStatus
import com.example.core.OverallState
import com.example.core.ProxyType
import com.example.core.UrlValidationResult
import com.example.core.UrlValidator
import com.example.core.VerificationMethod
import com.example.core.ViewportMode
import com.example.data.ReportExporter
import com.example.data.db.CheckResultEntity
import com.example.data.db.MonitorEntity
import com.example.data.db.NetworkConnectionEntity
import com.example.data.db.ReportEntity
import com.example.data.prefs.UserPreferences
import com.example.network.DomainVerifier
import com.example.network.OkHttpClientFactory
import com.example.work.MonitorScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream

data class MonitorFormState(
    val name: String = "",
    val urlInput: String = "",
    val urlValidation: UrlValidationResult = UrlValidationResult.Invalid(com.example.core.UrlError.EMPTY),
    val checkType: CheckType = CheckType.WEBSITE_CHECK,
    val viewport: ViewportMode = ViewportMode.MOBILE,
    val maxRunMinutes: Int = 3,
    val frequency: CheckFrequency = CheckFrequency.HOURLY,
    val notifyOnFailure: Boolean = true,
    val notifyOnContentChange: Boolean = true,
    val notifyWeeklyReport: Boolean = true,
    val verificationMethod: VerificationMethod = VerificationMethod.FILE,
    val verificationToken: String = DomainVerifier.generateToken(),
    val isVerifying: Boolean = false,
    val isVerified: Boolean = false,
    val verifiedHost: String? = null,
    val verificationMessage: String? = null,
)

data class LiveInspectionSnapshot(
    val title: String,
    val metaDescription: String,
    val headings: List<String>,
    val linksCount: Int,
    val loadTimeMs: Long,
    val statusCode: Int,
    val viewportLabel: String,
    val contentText: String,
    val screenshotPath: String? = null,
)

data class UpcomingCheckItem(
    val monitorId: Long,
    val monitorName: String,
    val host: String,
    val frequencyLabel: String,
    val nextRunMillis: Long,
    val workState: String,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PhobeAutopilotApp
    private val repository = app.container.repository
    private val preferencesRepo = app.container.preferences
    private val checkRunner = app.container.checkRunner

    val preferences: StateFlow<UserPreferences> = preferencesRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val monitors: StateFlow<List<MonitorEntity>> = repository.monitors
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentResults: StateFlow<List<CheckResultEntity>> = repository.recentResults
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reports: StateFlow<List<ReportEntity>> = repository.reports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val networkConnections: StateFlow<List<NetworkConnectionEntity>> = repository.networkConnections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedMonitorId = MutableStateFlow<Long?>(null)
    val selectedMonitorId: StateFlow<Long?> = _selectedMonitorId.asStateFlow()

    private val _isRunningManualCheck = MutableStateFlow(false)
    val isRunningManualCheck: StateFlow<Boolean> = _isRunningManualCheck.asStateFlow()

    private val _testingConnectionId = MutableStateFlow<Long?>(null)
    val testingConnectionId: StateFlow<Long?> = _testingConnectionId.asStateFlow()

    private val _formState = MutableStateFlow(MonitorFormState())
    val formState: StateFlow<MonitorFormState> = _formState.asStateFlow()

    private val _upcomingChecks = MutableStateFlow<List<UpcomingCheckItem>>(emptyList())
    val upcomingChecks: StateFlow<List<UpcomingCheckItem>> = _upcomingChecks.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _openLiveViewRequest = MutableStateFlow(false)
    val openLiveViewRequest: StateFlow<Boolean> = _openLiveViewRequest.asStateFlow()

    init {
        viewModelScope.launch {
            monitors.collect { list ->
                if (_selectedMonitorId.value == null && list.isNotEmpty()) {
                    _selectedMonitorId.value = list.first().id
                } else if (list.none { it.id == _selectedMonitorId.value }) {
                    _selectedMonitorId.value = list.firstOrNull()?.id
                }
                refreshUpcomingChecks(list)
            }
        }
        viewModelScope.launch {
            preferences.collect { prefs ->
                refreshUpcomingChecks(monitors.value)
                if (_formState.value.urlInput.isBlank()) {
                    _formState.update { it.copy(frequency = prefs.defaultFrequency) }
                }
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun postToast(message: String) {
        _toastMessage.value = message
    }

    fun consumeLiveViewRequest() {
        _openLiveViewRequest.value = false
    }

    fun selectMonitor(monitorId: Long, requestLiveView: Boolean = false) {
        _selectedMonitorId.value = monitorId
        if (requestLiveView) {
            _openLiveViewRequest.value = true
        }
    }

    fun computeOverallState(monitors: List<MonitorEntity>, monitoringEnabled: Boolean): OverallState {
        return when {
            !monitoringEnabled -> OverallState.PAUSED
            _isRunningManualCheck.value -> OverallState.RUNNING
            else -> OverallState.READY
        }
    }

    fun toggleAllMonitoring(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setMonitoringEnabled(enabled)
            val currentMonitors = monitors.value
            if (enabled) {
                currentMonitors.filter { it.isEnabled }.forEach {
                    MonitorScheduler.scheduleMonitor(app, it)
                }
                _toastMessage.value = "Scheduled monitoring resumed."
            } else {
                currentMonitors.forEach {
                    MonitorScheduler.cancelMonitor(app, it.id)
                }
                _toastMessage.value = "All scheduled checks paused."
            }
            refreshUpcomingChecks(currentMonitors)
        }
    }

    // ---- Monitor form ----

    fun updateFormName(name: String) {
        _formState.update { it.copy(name = name) }
    }

    fun updateFormUrl(url: String) {
        val result = UrlValidator.validate(url)
        _formState.update { current ->
            val hostChanged = result !is UrlValidationResult.Valid || result.host != current.verifiedHost
            val autoName = if (current.name.isBlank() && result is UrlValidationResult.Valid) {
                result.host.removePrefix("www.").replaceFirstChar { it.uppercase() }
            } else {
                current.name
            }
            current.copy(
                urlInput = url,
                urlValidation = result,
                name = autoName,
                isVerified = if (hostChanged) false else current.isVerified,
                verifiedHost = if (hostChanged) null else current.verifiedHost,
                verificationMessage = if (hostChanged) null else current.verificationMessage,
            )
        }
    }

    fun updateFormCheckType(type: CheckType) {
        _formState.update { it.copy(checkType = type) }
    }

    fun updateFormViewport(viewport: ViewportMode) {
        _formState.update { it.copy(viewport = viewport) }
    }

    fun updateFormDuration(minutes: Int) {
        _formState.update { it.copy(maxRunMinutes = minutes.coerceIn(1, 10)) }
    }

    fun updateFormFrequency(frequency: CheckFrequency) {
        _formState.update { it.copy(frequency = frequency) }
    }

    fun updateFormNotifyFailure(enabled: Boolean) {
        _formState.update { it.copy(notifyOnFailure = enabled) }
    }

    fun updateFormNotifyChange(enabled: Boolean) {
        _formState.update { it.copy(notifyOnContentChange = enabled) }
    }

    fun updateFormNotifyWeekly(enabled: Boolean) {
        _formState.update { it.copy(notifyWeeklyReport = enabled) }
    }

    fun updateVerificationMethod(method: VerificationMethod) {
        _formState.update { it.copy(verificationMethod = method, verificationMessage = null) }
    }

    fun regenerateVerificationToken() {
        _formState.update {
            it.copy(
                verificationToken = DomainVerifier.generateToken(),
                isVerified = false,
                verifiedHost = null,
                verificationMessage = null,
            )
        }
    }

    fun verifyDomainOwnership() {
        val state = _formState.value
        val valid = state.urlValidation as? UrlValidationResult.Valid ?: return
        viewModelScope.launch {
            _formState.update { it.copy(isVerifying = true, verificationMessage = null) }
            val connection = repository.getSelectedConnection()
            val outcome = DomainVerifier.verify(
                origin = valid.origin,
                verifiedHost = valid.host,
                token = state.verificationToken,
                method = state.verificationMethod,
                connection = connection,
            )
            _formState.update {
                it.copy(
                    isVerifying = false,
                    isVerified = outcome.verified,
                    verifiedHost = if (outcome.verified) valid.host else null,
                    verificationMessage = outcome.message,
                )
            }
        }
    }

    fun saveAndStartMonitor(onSaved: (Long) -> Unit) {
        val state = _formState.value
        val valid = state.urlValidation as? UrlValidationResult.Valid ?: return

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nextAt = if (state.frequency == CheckFrequency.ONCE) {
                now + 5_000L
            } else {
                now + state.frequency.intervalMinutes * 60_000L
            }
            val siteName = state.name.trim().ifEmpty { valid.host.removePrefix("www.") }
            val entity = MonitorEntity(
                name = siteName,
                url = valid.normalizedUrl,
                host = valid.host,
                checkType = state.checkType.name,
                viewport = state.viewport.name,
                maxRunMinutes = state.maxRunMinutes,
                frequency = state.frequency.name,
                notifyOnFailure = state.notifyOnFailure,
                notifyOnContentChange = state.notifyOnContentChange,
                notifyWeeklyReport = state.notifyWeeklyReport,
                verificationToken = state.verificationToken,
                verificationMethod = state.verificationMethod.name,
                isVerified = state.isVerified && state.verifiedHost == valid.host,
                isEnabled = true,
                lastStatus = MonitorStatus.PENDING.name,
                lastCheckedAt = null,
                lastResponseTimeMs = null,
                lastStatusCode = null,
                runCount = 0,
                nextScheduledAt = nextAt,
                createdAt = now,
            )
            val newId = repository.saveMonitor(entity)
            val savedEntity = entity.copy(id = newId)
            if (preferences.value.monitoringEnabled) {
                MonitorScheduler.scheduleMonitor(app, savedEntity)
            }
            _selectedMonitorId.value = newId
            _formState.value = MonitorFormState(frequency = preferences.value.defaultFrequency)
            _toastMessage.value = "Monitor saved and started."
            onSaved(newId)
        }
    }

    // ---- Runs & Live WebView ----

    fun runCheckNow(monitor: MonitorEntity) {
        viewModelScope.launch {
            _isRunningManualCheck.value = true
            try {
                val result = checkRunner.executeMonitorCheck(monitor)
                _toastMessage.value = "${monitor.name}: ${result.status} (${result.responseTimeMs} ms)"
            } finally {
                _isRunningManualCheck.value = false
            }
        }
    }

    fun recordLiveInspectionResult(monitor: MonitorEntity, snapshot: LiveInspectionSnapshot) {
        viewModelScope.launch(Dispatchers.IO) {
            val previous = repository.getLatestResultForMonitor(monitor.id)
            val diff = ContentComparator.compare(
                previousHash = previous?.contentHash?.takeIf { it.isNotBlank() },
                previousText = previous?.contentTextSnippet?.takeIf { it.isNotBlank() },
                currentHtmlOrText = snapshot.contentText,
                isRawHtml = false,
            )
            val status = ContentComparator.classifyStatus(
                statusCode = if (snapshot.statusCode > 0) snapshot.statusCode else 200,
                responseTimeMs = snapshot.loadTimeMs,
            )
            val headingsArr = JSONArray().apply { snapshot.headings.forEach { put(it) } }
            val now = System.currentTimeMillis()
            val entity = CheckResultEntity(
                monitorId = monitor.id,
                checkedAt = now,
                status = status.name,
                statusCode = if (snapshot.statusCode > 0) snapshot.statusCode else 200,
                responseTimeMs = snapshot.loadTimeMs,
                title = snapshot.title,
                metaDescription = snapshot.metaDescription,
                headingsJson = headingsArr.toString(),
                linksChecked = snapshot.linksCount,
                brokenLinksJson = "[]",
                contentHash = diff.currentHash,
                contentChanged = diff.changed,
                contentSummary = diff.summary,
                contentTextSnippet = snapshot.contentText.take(12_000),
                screenshotPath = snapshot.screenshotPath,
                viewportUsed = snapshot.viewportLabel,
                errorMessage = null,
            )
            repository.insertResult(entity)
            repository.updateMonitor(
                monitor.copy(
                    lastStatus = status.name,
                    lastCheckedAt = now,
                    lastResponseTimeMs = snapshot.loadTimeMs,
                    lastStatusCode = entity.statusCode,
                    runCount = monitor.runCount + 1,
                ),
            )
        }
    }

    suspend fun saveScreenshotBitmap(monitorId: Long, bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(app.filesDir, "screenshots").apply { mkdirs() }
            val file = File(dir, "monitor_${monitorId}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun deleteMonitor(monitor: MonitorEntity) {
        viewModelScope.launch {
            MonitorScheduler.cancelMonitor(app, monitor.id)
            repository.deleteMonitor(monitor)
            _toastMessage.value = "Removed ${monitor.name}."
        }
    }

    fun exportCsv() {
        viewModelScope.launch {
            val results = repository.getAllResultsOnce()
            if (results.isEmpty()) {
                _toastMessage.value = "No check results to export yet."
                return@launch
            }
            try {
                val monitorsById = repository.getAllMonitorsOnce().associateBy { it.id }
                val file = withContext(Dispatchers.IO) {
                    ReportExporter.exportRunsToCsv(app, monitorsById, results)
                }
                ReportExporter.shareFile(app, file, "text/csv", "Export check history CSV")
            } catch (e: Exception) {
                _toastMessage.value = "Could not export CSV: ${e.message}"
            }
        }
    }

    // ---- Network / Proxy ----

    fun selectConnection(id: Long) {
        viewModelScope.launch {
            repository.selectConnection(id)
        }
    }

    fun saveConnection(
        existing: NetworkConnectionEntity?,
        name: String,
        type: ProxyType,
        host: String,
        port: Int,
        username: String,
        password: String,
    ) {
        viewModelScope.launch {
            val trimmedName = name.trim().ifEmpty { "${type.label} Connection" }
            if (existing != null) {
                repository.updateConnection(
                    existing.copy(
                        name = trimmedName,
                        type = type.name,
                        host = host.trim(),
                        port = port.coerceIn(0, 65535),
                        username = username.trim(),
                        password = password,
                        lastTestSuccess = null,
                        lastTestMessage = null,
                    ),
                )
            } else {
                repository.saveConnection(
                    NetworkConnectionEntity(
                        name = trimmedName,
                        type = type.name,
                        host = host.trim(),
                        port = port.coerceIn(0, 65535),
                        username = username.trim(),
                        password = password,
                        isSelected = false,
                        isBuiltIn = false,
                        lastTestSuccess = null,
                        lastTestMessage = null,
                        lastTestedAt = null,
                    ),
                )
            }
            _toastMessage.value = "Saved $trimmedName."
        }
    }

    fun deleteConnection(connection: NetworkConnectionEntity) {
        if (connection.isBuiltIn) return
        viewModelScope.launch {
            val wasSelected = connection.isSelected
            repository.deleteConnection(connection)
            if (wasSelected) {
                networkConnections.value.firstOrNull { it.isBuiltIn }?.let {
                    repository.selectConnection(it.id)
                }
            }
        }
    }

    fun testConnection(connection: NetworkConnectionEntity) {
        viewModelScope.launch {
            _testingConnectionId.value = connection.id
            try {
                val (success, message) = OkHttpClientFactory.testConnection(connection)
                repository.updateConnection(
                    connection.copy(
                        lastTestSuccess = success,
                        lastTestMessage = message,
                        lastTestedAt = System.currentTimeMillis(),
                    ),
                )
                _toastMessage.value = if (success) "${connection.name}: $message" else "${connection.name} failed: $message"
            } finally {
                _testingConnectionId.value = null
            }
        }
    }

    // ---- Account & Reports ----

    fun updateProfile(name: String, email: String) {
        viewModelScope.launch {
            preferencesRepo.updateProfile(name, email)
            _toastMessage.value = "Profile updated."
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setDarkMode(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setNotificationsEnabled(enabled) }
    }

    fun setDefaultFrequency(frequency: CheckFrequency) {
        viewModelScope.launch { preferencesRepo.setDefaultFrequency(frequency) }
    }

    fun generateWeeklyReportNow() {
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                val ms = repository.getAllMonitorsOnce()
                val rs = repository.getAllResultsOnce()
                ReportExporter.generateWeeklyReport(app, ms, rs)
            }
            repository.insertReport(report)
            _toastMessage.value = "Weekly report generated."
        }
    }

    fun shareReport(report: ReportEntity) {
        val path = report.filePath ?: return
        val file = File(path)
        if (!file.exists()) {
            _toastMessage.value = "Report file not found."
            return
        }
        try {
            ReportExporter.shareFile(app, file, "text/plain", "Share weekly report")
        } catch (e: Exception) {
            _toastMessage.value = "Unable to share report: ${e.message}"
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            MonitorScheduler.cancelAll(app)
            withContext(Dispatchers.IO) {
                File(app.filesDir, "screenshots").deleteRecursively()
                File(app.filesDir, "reports").deleteRecursively()
                File(app.cacheDir, "exports").deleteRecursively()
            }
            repository.clearAllUserData()
            preferencesRepo.clearAll()
            _formState.value = MonitorFormState()
            _selectedMonitorId.value = null
            MonitorScheduler.scheduleWeeklyReport(app)
            _toastMessage.value = "All local monitoring data has been deleted."
        }
    }

    private suspend fun refreshUpcomingChecks(monitorList: List<MonitorEntity>) = withContext(Dispatchers.IO) {
        val monitoringOn = preferences.value.monitoringEnabled
        if (!monitoringOn) {
            _upcomingChecks.value = emptyList()
            return@withContext
        }
        val wm = WorkManager.getInstance(app)
        val items = monitorList
            .filter { it.isEnabled }
            .map { monitor ->
                val stateLabel = try {
                    val infos = wm.getWorkInfosForUniqueWork("phobe_monitor_${monitor.id}").get()
                    val first = infos.firstOrNull()
                    when (first?.state) {
                        WorkInfo.State.RUNNING -> "Running"
                        WorkInfo.State.ENQUEUED -> "Scheduled"
                        WorkInfo.State.BLOCKED -> "Waiting"
                        else -> "Scheduled"
                    }
                } catch (_: Exception) {
                    "Scheduled"
                }
                val freq = CheckFrequency.entries.firstOrNull { it.name == monitor.frequency } ?: CheckFrequency.HOURLY
                val nextRun = monitor.nextScheduledAt ?: (System.currentTimeMillis() + freq.intervalMinutes.coerceAtLeast(15L) * 60_000L)
                UpcomingCheckItem(
                    monitorId = monitor.id,
                    monitorName = monitor.name,
                    host = monitor.host,
                    frequencyLabel = freq.label,
                    nextRunMillis = nextRun,
                    workState = stateLabel,
                )
            }
            .sortedBy { it.nextRunMillis }
        _upcomingChecks.value = items
    }
}
