package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MonitorDao {
    @Query("SELECT * FROM monitors ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MonitorEntity>>

    @Query("SELECT * FROM monitors WHERE isEnabled = 1 ORDER BY nextScheduledAt ASC")
    fun observeActive(): Flow<List<MonitorEntity>>

    @Query("SELECT * FROM monitors WHERE id = :id")
    suspend fun getById(id: Long): MonitorEntity?

    @Query("SELECT * FROM monitors ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<MonitorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(monitor: MonitorEntity): Long

    @Update
    suspend fun update(monitor: MonitorEntity)

    @Delete
    suspend fun delete(monitor: MonitorEntity)

    @Query("DELETE FROM monitors")
    suspend fun deleteAll()
}

@Dao
interface CheckResultDao {
    @Query("SELECT * FROM check_results ORDER BY checkedAt DESC LIMIT 200")
    fun observeRecentAll(): Flow<List<CheckResultEntity>>

    @Query("SELECT * FROM check_results WHERE monitorId = :monitorId ORDER BY checkedAt DESC LIMIT 100")
    fun observeForMonitor(monitorId: Long): Flow<List<CheckResultEntity>>

    @Query("SELECT * FROM check_results WHERE monitorId = :monitorId ORDER BY checkedAt DESC LIMIT 1")
    suspend fun getLatestForMonitor(monitorId: Long): CheckResultEntity?

    @Query("SELECT * FROM check_results WHERE checkedAt >= :sinceMillis ORDER BY checkedAt DESC")
    suspend fun getSince(sinceMillis: Long): List<CheckResultEntity>

    @Query("SELECT * FROM check_results ORDER BY checkedAt DESC")
    suspend fun getAllOnce(): List<CheckResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(result: CheckResultEntity): Long

    @Query("DELETE FROM check_results")
    suspend fun deleteAll()
}

@Dao
interface ReportDao {
    @Query("SELECT * FROM reports ORDER BY generatedAt DESC")
    fun observeAll(): Flow<List<ReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: ReportEntity): Long

    @Query("DELETE FROM reports")
    suspend fun deleteAll()
}

@Dao
interface NetworkConnectionDao {
    @Query("SELECT * FROM network_connections ORDER BY isBuiltIn DESC, id ASC")
    fun observeAll(): Flow<List<NetworkConnectionEntity>>

    @Query("SELECT * FROM network_connections WHERE isSelected = 1 LIMIT 1")
    suspend fun getSelected(): NetworkConnectionEntity?

    @Query("SELECT * FROM network_connections WHERE id = :id")
    suspend fun getById(id: Long): NetworkConnectionEntity?

    @Query("SELECT COUNT(*) FROM network_connections")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(connection: NetworkConnectionEntity): Long

    @Update
    suspend fun update(connection: NetworkConnectionEntity)

    @Delete
    suspend fun delete(connection: NetworkConnectionEntity)

    @Query("UPDATE network_connections SET isSelected = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun selectOnly(id: Long)

    @Query("UPDATE network_connections SET isSelected = CASE WHEN isBuiltIn = 1 THEN 1 ELSE 0 END")
    suspend fun selectBuiltIn()

    @Query("DELETE FROM network_connections WHERE isBuiltIn = 0")
    suspend fun deleteNonBuiltIn()
}
