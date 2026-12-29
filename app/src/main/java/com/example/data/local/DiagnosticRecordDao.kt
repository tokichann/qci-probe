package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiagnosticRecordDao {
    @Query("SELECT * FROM diagnostic_records ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<DiagnosticRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: DiagnosticRecordEntity): Long

    @Query("UPDATE diagnostic_records SET verifiedQci = :verifiedQci, note = :note WHERE id = :id")
    suspend fun updateVerification(id: Long, verifiedQci: Int?, note: String)

    @Query("DELETE FROM diagnostic_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM diagnostic_records")
    suspend fun deleteAll()
}
