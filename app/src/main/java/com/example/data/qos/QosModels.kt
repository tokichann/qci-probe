package com.example.data.qos

enum class QosProbePhase(val title: String) {
    ENDPOINT_SELECT("探测可用节点"),
    IDLE_LATENCY("空闲基线延迟采样"),
    LOADED_THROUGHPUT("并发负载与延迟膨胀压测"),
    ANALYZING("结合射频质量生成推断")
}

enum class QosPriorityTier(
    val title: String,
    val badge: String
) {
    HIGH_PRIORITY("高优先级调度特征", "优选 / 非拥塞"),
    STANDARD_PRIORITY("标准优先级特征", "常规档位"),
    CONGESTED_DEPRIORITIZED("疑似繁忙降权 / 限速", "拥塞 / 降权风险"),
    RF_BOTTLENECK("无线弱信号制约", "射频受限"),
    WIFI_CHANNEL("当前通过 Wi-Fi 测得", "非蜂窝通道")
}

data class QosProbeReport(
    val timestampMillis: Long,
    val probeEndpointLabel: String,
    val idleRttAvgMs: Double,
    val idleRttMinMs: Double,
    val idleRttP95Ms: Double,
    val jitterMs: Double,
    val packetLossPercent: Double,
    val loadedRttAvgMs: Double?,
    val latencyInflationMs: Double?,
    val throughputMbps: Double?,
    val idleSamplesMs: List<Double>,
    val loadedSamplesMs: List<Double>,
    val tier: QosPriorityTier,
    val inferredQciRange: String,
    val summaryReason: String,
    val actionableTip: String,
    val capturedCarrier: String,
    val capturedMccMnc: String,
    val capturedNetworkType: String,
    val capturedTransport: String,
    val capturedBand: String,
    val capturedArfcn: Int?,
    val capturedPci: Int?,
    val capturedRsrpDbm: Int?,
    val capturedRsrqDb: Int?,
    val capturedSinrDb: Int?,
    val capturedCqi: Int?,
    val capturedSliceFlags: String
)

sealed interface QosProbeUiState {
    data object Idle : QosProbeUiState

    data class Running(
        val phase: QosProbePhase,
        val progress: Float,
        val statusText: String,
        val liveRttMs: Double?,
        val liveMbps: Double?,
        val rttTrace: List<Double>
    ) : QosProbeUiState

    data class Completed(
        val report: QosProbeReport,
        val savedRecordId: Long? = null
    ) : QosProbeUiState

    data class Error(
        val message: String
    ) : QosProbeUiState
}
