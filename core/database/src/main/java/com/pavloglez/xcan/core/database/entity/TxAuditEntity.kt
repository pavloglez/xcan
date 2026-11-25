package com.pavloglez.xcan.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tx_audit_logs")
data class TxAuditEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestampMs: Long,
    val targetId: Int,
    val isExtended: Boolean,
    val serviceId: Int?,
    val payloadHex: String,
    val allowed: Boolean,
    val denialReason: String?,
    val responseSummary: String?
)
