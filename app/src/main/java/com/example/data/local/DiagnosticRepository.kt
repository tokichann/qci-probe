package com.example.data.local

import kotlinx.coroutines.flow.Flow

class DiagnosticRepository(
    private val dao: DiagnosticRecordDao
) {
    val records: Flow<List<DiagnosticRecordEntity>> = dao.observeAll()

    suspend fun saveRecord(record: DiagnosticRecordEntity): Long = dao.insert(record)

    suspend fun updateVerification(id: Long, verifiedQci: Int?, note: String) {
        dao.updateVerification(id, verifiedQci, note)
    }

    suspend fun deleteRecord(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.deleteAll()
    }
}
