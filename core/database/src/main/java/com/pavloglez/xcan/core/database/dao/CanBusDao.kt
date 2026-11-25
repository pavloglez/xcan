package com.pavloglez.xcan.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pavloglez.xcan.core.database.entity.CanFrameEntity
import com.pavloglez.xcan.core.database.entity.CanSessionEntity
import com.pavloglez.xcan.core.database.entity.EcuNodeEntity
import com.pavloglez.xcan.core.database.entity.TxAuditEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CanBusDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertSession(session: CanSessionEntity): Long

    @Query(
        "UPDATE can_sessions SET endedAtMs = :endedAtMs, frameCount = :frameCount, " +
            "uniqueIdCount = :uniqueIdCount, gatewayStatus = :gatewayStatus WHERE id = :sessionId"
    )
    fun updateSessionSummary(
        sessionId: String,
        endedAtMs: Long?,
        frameCount: Long,
        uniqueIdCount: Int,
        gatewayStatus: String
    ): Int

    @Query("SELECT * FROM can_sessions ORDER BY startedAtMs DESC")
    fun observeSessions(): Flow<List<CanSessionEntity>>

    @Query("SELECT * FROM can_sessions WHERE id = :sessionId LIMIT 1")
    fun getSessionById(sessionId: String): CanSessionEntity?

    @Query("DELETE FROM can_sessions WHERE id = :sessionId")
    fun deleteSession(sessionId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertFrames(frames: List<CanFrameEntity>): List<Long>

    @Query("SELECT * FROM can_frames WHERE sessionId = :sessionId ORDER BY timestampUs ASC LIMIT :limit OFFSET :offset")
    fun getFramesPage(sessionId: String, limit: Int, offset: Int): List<CanFrameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertEcuNodes(nodes: List<EcuNodeEntity>): List<Long>

    @Query("SELECT * FROM ecu_nodes ORDER BY responseId ASC")
    fun observeEcuNodes(): Flow<List<EcuNodeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertTxAudit(audit: TxAuditEntity): Long

    @Query("SELECT * FROM tx_audit_logs ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecentTxAudits(limit: Int = 100): Flow<List<TxAuditEntity>>
}
