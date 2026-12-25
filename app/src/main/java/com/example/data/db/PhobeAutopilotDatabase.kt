package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MonitorEntity::class,
        CheckResultEntity::class,
        ReportEntity::class,
        NetworkConnectionEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class PhobeAutopilotDatabase : RoomDatabase() {
    abstract fun monitorDao(): MonitorDao
    abstract fun checkResultDao(): CheckResultDao
    abstract fun reportDao(): ReportDao
    abstract fun networkConnectionDao(): NetworkConnectionDao

    companion object {
        const val DB_NAME = "phobe_autopilot.db"

        /**
         * Adds optional monitor notes column and composite index on check results
         * to speed up per-monitor history timelines.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE monitors ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS idx_check_results_monitor_checked " +
                        "ON check_results(monitorId, checkedAt)",
                )
            }
        }

        @Volatile
        private var instance: PhobeAutopilotDatabase? = null

        fun getInstance(context: Context): PhobeAutopilotDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PhobeAutopilotDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
