package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnostic_records")
data class DiagnosticRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val recordType: String, // "RF_SNAPSHOT" or "QOS_PROBE"
    val carrierName: String,
    val mccMnc: String,
    val networkType: String,
    val transportType: String,
    val band: String,
    val arfcn: Int?,
    val pci: Int?,
    val rsrpDbm: Int?,
    val rsrqDb: Int?,
    val sinrDb: Int?,
    val cqi: Int?,
    val idleRttAvgMs: Double?,
    val idleRttMinMs: Double?,
    val idleRttP95Ms: Double?,
    val jitterMs: Double?,
    val loadedRttAvgMs: Double?,
    val latencyInflationMs: Double?,
    val throughputMbps: Double?,
    val packetLossPercent: Double?,
    val sliceFlags: String,
    val inferredTier: String,
    val inferredQciRange: String,
    val verifiedQci: Int? = null,
    val note: String = ""
) {
    companion object {
        const val TYPE_RF_SNAPSHOT = "RF_SNAPSHOT"
        const val TYPE_QOS_PROBE = "QOS_PROBE"
    }
}
