package com.pavloglez.xcan.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "can_sessions")
data class CanSessionEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val busProfile: String,
    val startedAtMs: Long,
    val endedAtMs: Long?,
    val frameCount: Long,
    val uniqueIdCount: Int,
    val gatewayStatus: String
)
