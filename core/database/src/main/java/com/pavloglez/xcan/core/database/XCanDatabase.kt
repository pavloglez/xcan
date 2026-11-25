package com.pavloglez.xcan.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pavloglez.xcan.core.database.dao.CanBusDao
import com.pavloglez.xcan.core.database.dao.CarProfileDao
import com.pavloglez.xcan.core.database.dao.LogEntryDao
import com.pavloglez.xcan.core.database.dao.LogSessionDao
import com.pavloglez.xcan.core.database.dao.MaintenanceDao
import com.pavloglez.xcan.core.database.dao.ServiceScheduleDao
import com.pavloglez.xcan.core.database.dao.TelemetryDao
import com.pavloglez.xcan.core.database.entity.CanFrameEntity
import com.pavloglez.xcan.core.database.entity.CanSessionEntity
import com.pavloglez.xcan.core.database.entity.CarProfileEntity
import com.pavloglez.xcan.core.database.entity.EcuNodeEntity
import com.pavloglez.xcan.core.database.entity.LogEntryEntity
import com.pavloglez.xcan.core.database.entity.LogSessionEntity
import com.pavloglez.xcan.core.database.entity.MaintenanceLogEntity
import com.pavloglez.xcan.core.database.entity.ServiceScheduleEntity
import com.pavloglez.xcan.core.database.entity.TelemetryFrameEntity
import com.pavloglez.xcan.core.database.entity.TxAuditEntity

@Database(
    entities = [
        MaintenanceLogEntity::class,
        TelemetryFrameEntity::class,
        CarProfileEntity::class,
        LogSessionEntity::class,
        LogEntryEntity::class,
        ServiceScheduleEntity::class,
        CanSessionEntity::class,
        CanFrameEntity::class,
        EcuNodeEntity::class,
        TxAuditEntity::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class XCanDatabase : RoomDatabase() {
    abstract fun carProfileDao(): CarProfileDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun serviceScheduleDao(): ServiceScheduleDao
    abstract fun telemetryDao(): TelemetryDao
    abstract fun logSessionDao(): LogSessionDao
    abstract fun logEntryDao(): LogEntryDao
    abstract fun canBusDao(): CanBusDao

    companion object {
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `can_sessions` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `busProfile` TEXT NOT NULL,
                        `startedAtMs` INTEGER NOT NULL,
                        `endedAtMs` INTEGER,
                        `frameCount` INTEGER NOT NULL,
                        `uniqueIdCount` INTEGER NOT NULL,
                        `gatewayStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `can_frames` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `timestampUs` INTEGER NOT NULL,
                        `canId` INTEGER NOT NULL,
                        `isExtended` INTEGER NOT NULL,
                        `data` BLOB NOT NULL,
                        FOREIGN KEY(`sessionId`) REFERENCES `can_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_can_frames_sessionId_timestampUs` ON `can_frames` (`sessionId`, `timestampUs`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ecu_nodes` (
                        `busProfile` TEXT NOT NULL,
                        `requestId` INTEGER NOT NULL,
                        `responseId` INTEGER NOT NULL,
                        `isExtended` INTEGER NOT NULL,
                        `name` TEXT,
                        `vin` TEXT,
                        `partNumber` TEXT,
                        `softwareVersion` TEXT,
                        `dtcCount` INTEGER NOT NULL,
                        `lastSeenAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`busProfile`, `responseId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tx_audit_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        `targetId` INTEGER NOT NULL,
                        `isExtended` INTEGER NOT NULL,
                        `serviceId` INTEGER,
                        `payloadHex` TEXT NOT NULL,
                        `allowed` INTEGER NOT NULL,
                        `denialReason` TEXT,
                        `responseSummary` TEXT
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
