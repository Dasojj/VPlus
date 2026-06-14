package com.dasoj.vplus.app

import android.app.Application
import androidx.room.Room
import com.dasoj.vplus.data.local.VPlusDatabase
import com.dasoj.vplus.data.repository.FinanceRepository
import com.dasoj.vplus.data.repository.PlanningRepository
import com.dasoj.vplus.data.repository.RoomFinanceRepository
import com.dasoj.vplus.data.repository.SettingsRepository
import com.dasoj.vplus.backup.JsonBackupManager
import com.dasoj.vplus.notifications.NotificationScheduler
import com.dasoj.vplus.data.local.MIGRATION_1_2
import com.dasoj.vplus.data.local.MIGRATION_2_3
import com.dasoj.vplus.data.local.MIGRATION_3_4
import com.dasoj.vplus.data.local.MIGRATION_4_5
import com.dasoj.vplus.data.local.MIGRATION_5_6
import com.dasoj.vplus.data.local.MIGRATION_6_7

class VPlusApplication : Application() {
    val database by lazy {
        Room.databaseBuilder(this, VPlusDatabase::class.java, "vplus.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
            .build()
    }
    val financeRepository: FinanceRepository by lazy { RoomFinanceRepository(database.dao()) }
    val planningRepository by lazy { PlanningRepository(database.dao()) }
    val settingsRepository by lazy { SettingsRepository(this) }
    val backupManager by lazy { JsonBackupManager(database) }
    val notificationScheduler by lazy { NotificationScheduler(this) }
}
