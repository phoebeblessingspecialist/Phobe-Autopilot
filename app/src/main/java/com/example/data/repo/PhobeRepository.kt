package com.example.data.repo

import com.example.core.ProxyType
import com.example.data.db.CheckResultDao
import com.example.data.db.CheckResultEntity
import com.example.data.db.MonitorDao
import com.example.data.db.MonitorEntity
import com.example.data.db.NetworkConnectionDao
import com.example.data.db.NetworkConnectionEntity
import com.example.data.db.ReportDao
import com.example.data.db.ReportEntity
import kotlinx.coroutines.flow.Flow

class PhobeRepository(
    private val monitorDao: MonitorDao,
    private val checkResultDao: CheckResultDao,
    private val reportDao: ReportDao,
    private val networkDao: NetworkConnectionDao,
) {
    val monitors: Flow<List<MonitorEntity>> = monitorDao.observeAll()
    val activeMonitors: Flow<List<MonitorEntity>> = monitorDao.observeActive()
    val recentResults: Flow<List<CheckResultEntity>> = checkResultDao.observeRecentAll()
    val reports: Flow<List<ReportEntity>> = reportDao.observeAll()
    val networkConnections: Flow<List<NetworkConnectionEntity>> = networkDao.observeAll()

    fun resultsForMonitor(monitorId: Long): Flow<List<CheckResultEntity>> =
        checkResultDao.observeForMonitor(monitorId)

    suspend fun getMonitorById(id: Long): MonitorEntity? = monitorDao.getById(id)
    suspend fun getAllMonitorsOnce(): List<MonitorEntity> = monitorDao.getAllOnce()
    suspend fun saveMonitor(monitor: MonitorEntity): Long = monitorDao.insert(monitor)
    suspend fun updateMonitor(monitor: MonitorEntity) = monitorDao.update(monitor)
    suspend fun deleteMonitor(monitor: MonitorEntity) = monitorDao.delete(monitor)

    suspend fun insertResult(result: CheckResultEntity): Long = checkResultDao.insert(result)
    suspend fun getLatestResultForMonitor(monitorId: Long): CheckResultEntity? =
        checkResultDao.getLatestForMonitor(monitorId)
    suspend fun getResultsSince(sinceMillis: Long): List<CheckResultEntity> =
        checkResultDao.getSince(sinceMillis)
    suspend fun getAllResultsOnce(): List<CheckResultEntity> = checkResultDao.getAllOnce()

    suspend fun insertReport(report: ReportEntity): Long = reportDao.insert(report)

    suspend fun getSelectedConnection(): NetworkConnectionEntity? = networkDao.getSelected()
    suspend fun saveConnection(connection: NetworkConnectionEntity): Long = networkDao.insert(connection)
    suspend fun updateConnection(connection: NetworkConnectionEntity) = networkDao.update(connection)
    suspend fun deleteConnection(connection: NetworkConnectionEntity) = networkDao.delete(connection)
    suspend fun selectConnection(id: Long) = networkDao.selectOnly(id)

    suspend fun ensureDefaultConnections() {
        if (networkDao.count() > 0) return
        networkDao.insert(
            NetworkConnectionEntity(
                name = "Direct (no proxy)",
                type = ProxyType.NONE.name,
                host = "",
                port = 0,
                username = "",
                password = "",
                isSelected = true,
                isBuiltIn = true,
                lastTestSuccess = null,
                lastTestMessage = null,
                lastTestedAt = null,
            ),
        )
        networkDao.insert(
            NetworkConnectionEntity(
                name = "Company Proxy",
                type = ProxyType.HTTP.name,
                host = "",
                port = 8080,
                username = "",
                password = "",
                isSelected = false,
                isBuiltIn = false,
                lastTestSuccess = null,
                lastTestMessage = null,
                lastTestedAt = null,
            ),
        )
        networkDao.insert(
            NetworkConnectionEntity(
                name = "Custom Proxy",
                type = ProxyType.SOCKS5.name,
                host = "",
                port = 1080,
                username = "",
                password = "",
                isSelected = false,
                isBuiltIn = false,
                lastTestSuccess = null,
                lastTestMessage = null,
                lastTestedAt = null,
            ),
        )
    }

    suspend fun clearAllUserData() {
        checkResultDao.deleteAll()
        monitorDao.deleteAll()
        reportDao.deleteAll()
        networkDao.deleteNonBuiltIn()
        ensureDefaultConnections()
        networkDao.selectBuiltIn()
    }
}
