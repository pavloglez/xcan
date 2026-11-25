package com.pavloglez.xcan.core.database.entity

import androidx.room.Entity

@Entity(
    tableName = "ecu_nodes",
    primaryKeys = ["busProfile", "responseId"]
)
data class EcuNodeEntity(
    val busProfile: String,
    val requestId: Int,
    val responseId: Int,
    val isExtended: Boolean,
    val name: String?,
    val vin: String?,
    val partNumber: String?,
    val softwareVersion: String?,
    val dtcCount: Int,
    val lastSeenAtMs: Long
)
