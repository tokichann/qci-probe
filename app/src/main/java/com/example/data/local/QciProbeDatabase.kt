package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DiagnosticRecordEntity::class],
    version = 1,
    exportSchema = false
)
abstract class QciProbeDatabase : RoomDatabase() {
    abstract fun diagnosticRecordDao(): DiagnosticRecordDao

    companion object {
        @Volatile
        private var instance: QciProbeDatabase? = null

        fun getInstance(context: Context): QciProbeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QciProbeDatabase::class.java,
                    "qci_probe_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
