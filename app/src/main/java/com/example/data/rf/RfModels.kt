package com.example.data.rf

enum class SignalGrade(val label: String) {
    EXCELLENT("极佳"),
    GOOD("良好"),
    FAIR("一般"),
    POOR("较弱"),
    UNKNOWN("未知")
}

data class SignalSample(
    val timestampMillis: Long,
    val rsrpDbm: Int?,
    val sinrDb: Int?
)

data class NetworkCapabilityFlags(
    val isCellularActive: Boolean = false,
    val isWifiActive: Boolean = false,
    val isConnected: Boolean = false,
    val hasInternetValidated: Boolean = false,
    val isNotCongested: Boolean? = null,
    val isNotMetered: Boolean = false,
    val hasPrioritizeLatency: Boolean = false,
    val hasPrioritizeBandwidth: Boolean = false,
    val linkDownstreamKbps: Int? = null,
    val linkUpstreamKbps: Int? = null
) {
    fun toSummaryTags(): List<String> {
        val tags = mutableListOf<String>()
        if (hasPrioritizeLatency) tags += "5G 低延迟切片"
        if (hasPrioritizeBandwidth) tags += "5G 高带宽切片"
        when (isNotCongested) {
            true -> tags += "系统标记: 非拥塞"
            false -> tags += "系统标记: 拥塞"
            null -> Unit
        }
        if (isCellularActive) tags += "蜂窝数据通道"
        else if (isWifiActive) tags += "当前走 Wi-Fi 通道"
        return tags
    }

    fun toCompactFlagString(): String {
        val parts = mutableListOf<String>()
        if (hasPrioritizeLatency) parts += "PRIORITIZE_LATENCY"
        if (hasPrioritizeBandwidth) parts += "PRIORITIZE_BANDWIDTH"
        if (isNotCongested == false) parts += "CONGESTED"
        if (isNotCongested == true) parts += "NOT_CONGESTED"
        return if (parts.isEmpty()) "STANDARD" else parts.joinToString(",")
    }
}

data class ServingCellInfo(
    val rat: String = "--",
    val band: String = "--",
    val arfcn: Int? = null,
    val pci: Int? = null,
    val ci: Long? = null,
    val tac: Int? = null,
    val bandwidthKhz: Int? = null,
    val rsrpDbm: Int? = null,
    val rsrqDb: Int? = null,
    val sinrDb: Int? = null,
    val cqi: Int? = null,
    val timingAdvance: Int? = null
)

data class NeighborCellInfo(
    val rat: String,
    val band: String,
    val pci: Int?,
    val arfcn: Int?,
    val rsrpDbm: Int?,
    val rsrqDb: Int?
)

data class RfTelemetryState(
    val hasPhoneStatePermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val simPresent: Boolean = false,
    val carrierName: String = "等待读取...",
    val mccMnc: String = "--",
    val networkTypeLabel: String = "--",
    val isNrNsaOverride: Boolean = false,
    val isRoaming: Boolean = false,
    val servingCell: ServingCellInfo = ServingCellInfo(),
    val neighborCells: List<NeighborCellInfo> = emptyList(),
    val capabilities: NetworkCapabilityFlags = NetworkCapabilityFlags(),
    val signalHistory: List<SignalSample> = emptyList(),
    val lastUpdatedMillis: Long = 0L,
    val statusNote: String? = null
) {
    val signalGrade: SignalGrade
        get() = evaluateRsrpGrade(servingCell.rsrpDbm)

    val transportLabel: String
        get() = when {
            capabilities.isCellularActive && capabilities.isWifiActive -> "蜂窝 + Wi-Fi"
            capabilities.isCellularActive -> "蜂窝数据"
            capabilities.isWifiActive -> "Wi-Fi（建议切蜂窝测 QCI）"
            capabilities.isConnected -> "其他网络"
            else -> "离线"
        }

    companion object {
        fun evaluateRsrpGrade(rsrp: Int?): SignalGrade = when {
            rsrp == null -> SignalGrade.UNKNOWN
            rsrp >= -85 -> SignalGrade.EXCELLENT
            rsrp >= -100 -> SignalGrade.GOOD
            rsrp >= -112 -> SignalGrade.FAIR
            else -> SignalGrade.POOR
        }
    }
}
