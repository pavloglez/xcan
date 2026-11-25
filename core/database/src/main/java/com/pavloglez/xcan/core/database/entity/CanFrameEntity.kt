package com.pavloglez.xcan.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "can_frames",
    foreignKeys = [
        ForeignKey(
            entity = CanSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sessionId", "timestampUs"])
    ]
)
data class CanFrameEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sessionId: String,
    val timestampUs: Long,
    val canId: Int,
    val isExtended: Boolean,
    val data: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CanFrameEntity) return false
        return id == other.id &&
            sessionId == other.sessionId &&
            timestampUs == other.timestampUs &&
            canId == other.canId &&
            isExtended == other.isExtended &&
            data.contentEquals(other.data)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + sessionId.hashCode()
        result = 31 * result + timestampUs.hashCode()
        result = 31 * result + canId
        result = 31 * result + isExtended.hashCode()
        result = 31 * result + data.contentHashCode()
        return result
    }
}
