package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.HistoryEntry

/**
 * Room database entity for a saved calculation history record.
 */
@Entity(tableName = "calculation_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val expression: String,
    val result: String,
    val timestampMillis: Long
) {
    fun toDomain(): HistoryEntry = HistoryEntry(
        id = id,
        expression = expression,
        result = result,
        timestampMillis = timestampMillis
    )

    companion object {
        fun fromDomain(entry: HistoryEntry): HistoryEntity = HistoryEntity(
            id = entry.id,
            expression = entry.expression,
            result = entry.result,
            timestampMillis = entry.timestampMillis
        )
    }
}
