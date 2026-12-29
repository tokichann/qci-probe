package com.example.data.qos

import com.example.data.rf.RfTelemetryState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

class QosProbeEngine {

    private data class ProbeEndpoint(
        val label: String,
        val pingUrl: String,
        val loadUrl: String
    )

    private val candidateEndpoints = listOf(
        ProbeEndpoint(
            label = "Cloudflare Global",
            pingUrl = "https://1.1.1.1/cdn-cgi/trace",
            loadUrl = "https://speed.cloudflare.com/__down?bytes=3500000"
        ),
        ProbeEndpoint(
            label = "Google 204 Edge",
            pingUrl = "https://connectivitycheck.gstatic.com/generate_204",
            loadUrl = "https://speed.cloudflare.com/__down?bytes=2500000"
        ),
        ProbeEndpoint(
            label = "MIUI / CN Edge",
            pingUrl = "https://connect.rom.miui.com/generate_204",
            loadUrl = "https://dl.google.com/dl/android/studio/ide-zips/2022.1.1.21/android-studio-2022.1.1.21-mac.dmg"
        )
    )

    private val pingClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val loadClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun runProbe(
        rfSnapshot: RfTelemetryState,
        onProgress: (QosProbeUiState.Running) -> Unit
    ): QosProbeReport = withContext(Dispatchers.IO) {
        val rttTrace = mutableListOf<Double>()

        onProgress(
            QosProbeUiState.Running(
                phase = QosProbePhase.ENDPOINT_SELECT,
                progress = 0.05f,
                statusText = "正在选择最快的可达测试节点...",
                liveRttMs = null,
                liveMbps = null,
                rttTrace = emptyList()
            )
        )

        val selectedEndpoint = selectReachableEndpoint()
            ?: throw IOException("无法连接网络探测节点，请确认已开启移动数据或网络畅通。")

        // Phase 1: Idle Latency & Jitter (10 probes)
        val idleSamples = mutableListOf<Double>()
        var idleFailures = 0
        val totalIdleProbes = 10

        for (i in 1..totalIdleProbes) {
            if (!isActive) throw CancellationException()
            val sample = measureSingleRttMs(selectedEndpoint.pingUrl)
            if (sample != null) {
                idleSamples += sample
                rttTrace += sample
            } else {
                idleFailures++
            }
            onProgress(
                QosProbeUiState.Running(
                    phase = QosProbePhase.IDLE_LATENCY,
                    progress = 0.10f + (i.toFloat() / totalIdleProbes) * 0.35f,
                    statusText = "空闲基线采样 ($i/$totalIdleProbes) · ${selectedEndpoint.label}",
                    liveRttMs = sample,
                    liveMbps = null,
                    rttTrace = rttTrace.toList()
                )
            )
            delay(140L)
        }

        if (idleSamples.isEmpty()) {
            throw IOException("空闲延迟采样全部超时，请检查当前网络连接。")
        }

        // Phase 2: Loaded Throughput + Concurrent Bufferbloat RTT
        val loadedSamples = mutableListOf<Double>()
        val bytesDownloaded = AtomicLong(0L)
        val loadStartNs = System.nanoTime()
        val maxLoadDurationMs = 4500L

        coroutineScope {
            val streamWorkers = List(2) { workerIdx ->
                async(Dispatchers.IO) {
                    runDownloadLoadWorker(
                        url = selectedEndpoint.loadUrl,
                        fallbackUrl = selectedEndpoint.pingUrl,
                        maxDurationMs = maxLoadDurationMs,
                        bytesCounter = bytesDownloaded,
                        workerTag = workerIdx
                    )
                }
            }

            val loadedProbeCount = 6
            for (step in 1..loadedProbeCount) {
                if (!isActive) throw CancellationException()
                delay(550L)
                val loadedRtt = measureSingleRttMs(selectedEndpoint.pingUrl)
                if (loadedRtt != null) {
                    loadedSamples += loadedRtt
                    rttTrace += loadedRtt
                }
                val elapsedSec = ((System.nanoTime() - loadStartNs) / 1_000_000_000.0)
                    .coerceAtLeast(0.2)
                val liveMbps = (bytesDownloaded.get() * 8.0) / (elapsedSec * 1_000_000.0)
                onProgress(
                    QosProbeUiState.Running(
                        phase = QosProbePhase.LOADED_THROUGHPUT,
                        progress = 0.48f + (step.toFloat() / loadedProbeCount) * 0.42f,
                        statusText = "并发负载压测与延迟膨胀检测 ($step/$loadedProbeCount)",
                        liveRttMs = loadedRtt,
                        liveMbps = if (bytesDownloaded.get() > 0L) liveMbps else null,
                        rttTrace = rttTrace.toList()
                    )
                )
            }

            streamWorkers.awaitAll()
        }

        val totalLoadSec = ((System.nanoTime() - loadStartNs) / 1_000_000_000.0).coerceAtLeast(0.3)
        val totalBytes = bytesDownloaded.get()
        val throughputMbps = if (totalBytes > 16_384L) {
            (totalBytes * 8.0) / (totalLoadSec * 1_000_000.0)
        } else {
            null
        }

        onProgress(
            QosProbeUiState.Running(
                phase = QosProbePhase.ANALYZING,
                progress = 0.95f,
                statusText = "正在综合 RF 信号与负载膨胀率推断优先级...",
                liveRttMs = loadedSamples.lastOrNull() ?: idleSamples.lastOrNull(),
                liveMbps = throughputMbps,
                rttTrace = rttTrace.toList()
            )
        )

        val sortedIdle = idleSamples.sorted()
        val idleAvg = idleSamples.average()
        val idleMin = sortedIdle.first()
        val p95Index = ((sortedIdle.size - 1) * 0.95).roundToInt().coerceIn(0, sortedIdle.lastIndex)
        val idleP95 = sortedIdle[p95Index]
        val jitter = calculateJitterMs(idleSamples)
        val lossPercent = (idleFailures.toDouble() / totalIdleProbes.toDouble()) * 100.0
        val loadedAvg = loadedSamples.takeIf { it.isNotEmpty() }?.average()
        val inflation = loadedAvg?.let { (it - idleAvg).coerceAtLeast(0.0) }

        val evaluation = evaluateQosBehavior(
            rf = rfSnapshot,
            idleAvgMs = idleAvg,
            jitterMs = jitter,
            inflationMs = inflation,
            throughputMbps = throughputMbps
        )

        QosProbeReport(
            timestampMillis = System.currentTimeMillis(),
            probeEndpointLabel = selectedEndpoint.label,
            idleRttAvgMs = idleAvg,
            idleRttMinMs = idleMin,
            idleRttP95Ms = idleP95,
            jitterMs = jitter,
            packetLossPercent = lossPercent,
            loadedRttAvgMs = loadedAvg,
            latencyInflationMs = inflation,
            throughputMbps = throughputMbps,
            idleSamplesMs = idleSamples,
            loadedSamplesMs = loadedSamples,
            tier = evaluation.tier,
            inferredQciRange = evaluation.qciRange,
            summaryReason = evaluation.reason,
            actionableTip = evaluation.tip,
            capturedCarrier = rfSnapshot.carrierName,
            capturedMccMnc = rfSnapshot.mccMnc,
            capturedNetworkType = rfSnapshot.networkTypeLabel,
            capturedTransport = rfSnapshot.transportLabel,
            capturedBand = rfSnapshot.servingCell.band,
            capturedArfcn = rfSnapshot.servingCell.arfcn,
            capturedPci = rfSnapshot.servingCell.pci,
            capturedRsrpDbm = rfSnapshot.servingCell.rsrpDbm,
            capturedRsrqDb = rfSnapshot.servingCell.rsrqDb,
            capturedSinrDb = rfSnapshot.servingCell.sinrDb,
            capturedCqi = rfSnapshot.servingCell.cqi,
            capturedSliceFlags = rfSnapshot.capabilities.toCompactFlagString()
        )
    }

    private fun selectReachableEndpoint(): ProbeEndpoint? {
        for (ep in candidateEndpoints) {
            val rtt = measureSingleRttMs(ep.pingUrl)
            if (rtt != null) return ep
        }
        return null
    }

    private fun measureSingleRttMs(url: String): Double? {
        val request = Request.Builder()
            .url(url)
            .head()
            .header("Cache-Control", "no-cache")
            .build()
        val startNs = System.nanoTime()
        return try {
            pingClient.newCall(request).execute().use { response ->
                if (response.code in 200..399) {
                    (System.nanoTime() - startNs) / 1_000_000.0
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun runDownloadLoadWorker(
        url: String,
        fallbackUrl: String,
        maxDurationMs: Long,
        bytesCounter: AtomicLong,
        workerTag: Int
    ) {
        val deadline = System.currentTimeMillis() + maxDurationMs
        val targetUrl = if (workerTag == 0) url else "$url&w=$workerTag"
        val request = Request.Builder()
            .url(targetUrl)
            .header("Cache-Control", "no-cache")
            .build()
        val buffer = ByteArray(16 * 1024)
        try {
            loadClient.newCall(request).execute().use { response ->
                val body = response.body ?: return
                body.byteStream().use { input ->
                    while (System.currentTimeMillis() < deadline) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        bytesCounter.addAndGet(read.toLong())
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Fallback lightweight burst loop if primary payload host is blocked
            while (System.currentTimeMillis() < deadline) {
                try {
                    val fbReq = Request.Builder().url(fallbackUrl).build()
                    loadClient.newCall(fbReq).execute().use { resp ->
                        val bytes = resp.body?.bytes()?.size ?: 0
                        bytesCounter.addAndGet(bytes.toLong())
                    }
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    private fun calculateJitterMs(samples: List<Double>): Double {
        if (samples.size < 2) return 0.0
        var diffSum = 0.0
        for (i in 1 until samples.size) {
            diffSum += abs(samples[i] - samples[i - 1])
        }
        return diffSum / (samples.size - 1)
    }

    private data class EvaluationResult(
        val tier: QosPriorityTier,
        val qciRange: String,
        val reason: String,
        val tip: String
    )

    private fun evaluateQosBehavior(
        rf: RfTelemetryState,
        idleAvgMs: Double,
        jitterMs: Double,
        inflationMs: Double?,
        throughputMbps: Double?
    ): EvaluationResult {
        val caps = rf.capabilities
        if (!caps.isCellularActive && caps.isWifiActive) {
            return EvaluationResult(
                tier = QosPriorityTier.WIFI_CHANNEL,
                qciRange = "非蜂窝测试",
                reason = "当前活跃传输通道为 Wi-Fi，测得数据反映宽带/路由器质量，而非运营商蜂窝 QCI。",
                tip = "请关闭 Wi-Fi 并切换至目标 SIM 卡 4G/5G 蜂窝数据后重新探测。"
            )
        }

        val rsrp = rf.servingCell.rsrpDbm
        val sinr = rf.servingCell.sinrDb
        val is5g = rf.networkTypeLabel.contains("5G")
        val hasPrioritySlice = caps.hasPrioritizeLatency || caps.hasPrioritizeBandwidth
        val systemCongested = caps.isNotCongested == false

        // Weak RF bottleneck check
        if ((rsrp != null && rsrp < -112) || (sinr != null && sinr < 0)) {
            return EvaluationResult(
                tier = QosPriorityTier.RF_BOTTLENECK,
                qciRange = "需改善信号后再测",
                reason = "当前射频质量偏弱（RSRP ${rsrp ?: "--"} dBm / SINR ${sinr ?: "--"} dB），空口重传会掩盖核心网 QCI 调度差异。",
                tip = "建议移至窗边或室外 RSRP > -98 dBm 区域重测，以排除弱信号干扰。"
            )
        }

        // Explicit 5G Slice priority capability reported by Android
        if (hasPrioritySlice) {
            return EvaluationResult(
                tier = QosPriorityTier.HIGH_PRIORITY,
                qciRange = "推断 5QI 优先切片 / QCI 6–7",
                reason = "系统 NetworkCapabilities 检测到运营商优先级切片标志，且空口负载响应平稳。",
                tip = "可进入「指南」页打开工程模式进一步确认承载 PDU Session 的精确 5QI。"
            )
        }

        val goodRf = (rsrp == null || rsrp >= -98) && (sinr == null || sinr >= 6)
        val heavyInflation = inflationMs != null && inflationMs >= 85.0
        val lowThroughputForGoodRf = throughputMbps != null && goodRf && (
            (is5g && throughputMbps < 15.0) || (!is5g && throughputMbps < 6.0)
        )

        if (systemCongested || (goodRf && (heavyInflation || lowThroughputForGoodRf))) {
            return EvaluationResult(
                tier = QosPriorityTier.CONGESTED_DEPRIORITIZED,
                qciRange = "行为特征偏向 QCI 8 / 9（拥塞或降权）",
                reason = buildString {
                    append("射频信号条件良好")
                    if (systemCongested) append("，系统标记网络拥塞")
                    if (heavyInflation) append("，负载延迟膨胀高达 +${inflationMs?.roundToInt()} ms")
                    if (lowThroughputForGoodRf) append("，并发吞吐偏低 (${String.format("%.1f", throughputMbps)} Mbps)")
                    append("，符合基站繁忙时段低优先级排队或套餐限速特征。")
                },
                tip = "建议分别在晚高峰（20:00）与凌晨（02:00）各测一次并在「记录」页对比，同时通过工程模式核对实测 QCI。"
            )
        }

        val lowInflation = inflationMs != null && inflationMs <= 28.0
        val strongThroughput = throughputMbps != null && (
            (is5g && throughputMbps >= 60.0) || (!is5g && throughputMbps >= 25.0)
        )

        if (idleAvgMs <= 45.0 && jitterMs <= 10.0 && (lowInflation || strongThroughput)) {
            return EvaluationResult(
                tier = QosPriorityTier.HIGH_PRIORITY,
                qciRange = "行为特征偏向 QCI 6 / 7（高优或极空闲基站）",
                reason = "空闲延迟低 (${idleAvgMs.roundToInt()} ms)、抖动小 (${String.format("%.1f", jitterMs)} ms)，负载下排队膨胀极低，调度表现优秀。",
                tip = "注意：基站完全空闲时 QCI 8 也可跑出类似表现，建议在人流密集晚高峰复测，并用工程模式核对准确 QCI。"
            )
        }

        return EvaluationResult(
            tier = QosPriorityTier.STANDARD_PRIORITY,
            qciRange = "行为特征偏向 QCI 7 / 8（常规商用档位）",
            reason = "空闲延迟 ${idleAvgMs.roundToInt()} ms、抖动 ${String.format("%.1f", jitterMs)} ms，负载下存在正常范围内的排队波动，无明显极端限速特征。",
            tip = "前往「指南」页使用本机工程模式代码查看真实承载 QCI，并回到「记录」页手动标注存档。"
        )
    }
}
