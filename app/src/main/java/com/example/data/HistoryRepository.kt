package com.example.data

import com.example.domain.HistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Repository abstracting calculation history persistence behind [HistoryDao].
 */
class HistoryRepository(private val historyDao: HistoryDao) {

    val historyFlow: Flow<List<HistoryEntry>> = historyDao.getAllHistory()
        .map { entities -> entities.map { it.toDomain() } }

    suspend fun addEntry(expression: String, result: String, timestampMillis: Long = System.currentTimeMillis()) {
        historyDao.insert(
            HistoryEntity(
                expression = expression,
                result = result,
                timestampMillis = timestampMillis
            )
        )
    }

    suspend fun restoreEntry(entry: HistoryEntry) {
        historyDao.insert(HistoryEntity.fromDomain(entry))
    }

    suspend fun deleteEntry(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearAll() {
        historyDao.deleteAll()
    }

    suspend fun pruneOlderThanDays(days: Int, nowMillis: Long = System.currentTimeMillis()) {
        val cutoffMillis = nowMillis - days.toLong() * 24L * 60L * 60L * 1000L
        historyDao.deleteOlderThan(cutoffMillis)
    }
}
