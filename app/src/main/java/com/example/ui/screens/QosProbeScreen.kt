package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.qos.QosPriorityTier
import com.example.data.qos.QosProbeReport
import com.example.data.qos.QosProbeUiState
import com.example.data.rf.RfTelemetryState
import com.example.ui.components.HeroSpectrumBanner
import com.example.ui.components.InstrumentCard
import com.example.ui.components.LiveRttTraceChart
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.EmeraldHealthy
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TelemetryTextStyles
import com.example.ui.theme.VioletSlice
import java.util.Locale

@Composable
fun QosProbeScreen(
    rfState: RfTelemetryState,
    qosState: QosProbeUiState,
    onStartProbe: () -> Unit,
    onCancelProbe: () -> Unit,
    onSaveReport: (verifiedQci: Int?, note: String) -> Unit,
    onOpenGuideTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showTagDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("qos_probe_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            HeroSpectrumBanner(
                title = stringResource(R.string.qos_title),
                subtitle = "空闲 RTT · 负载延迟膨胀 (Bufferbloat) · 结合 RSRP/SINR 行为推断",
                badgeText = "NON-ROOT ACTIVE PROBE",
                modifier = Modifier.widthIn(max = 720.dp)
            )
        }

        // Current channel warning / context
        item {
            val isWifi = !rfState.capabilities.isCellularActive && rfState.capabilities.isWifiActive
            InstrumentCard(
                modifier = Modifier.widthIn(max = 720.dp),
                containerColor = if (isWifi) AmberCaution.copy(alpha = 0.08f) else SurfaceBase,
                borderColor = if (isWifi) AmberCaution.copy(alpha = 0.45f) else OutlineSubtle
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "当前测试通道：${rfState.carrierName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${rfState.networkTypeLabel} · ${rfState.servingCell.band} · RSRP ${rfState.servingCell.rsrpDbm ?: "--"} dBm · SINR ${rfState.servingCell.sinrDb ?: "--"} dB",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPillBadge(
                        text = if (isWifi) "Wi-Fi" else if (rfState.capabilities.isCellularActive) "蜂窝" else "离线",
                        accentColor = if (isWifi) AmberCaution else if (rfState.capabilities.isCellularActive) EmeraldHealthy else CoralCritical
                    )
                }
                if (isWifi) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = AmberCaution,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "建议关闭 Wi-Fi 切至 4G/5G 蜂窝数据，以获取真实运营商 QoS 调度特征。",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberCaution
                        )
                    }
                }
            }
        }

        // Control Card (Idle / Running / Error)
        item {
            InstrumentCard(modifier = Modifier.widthIn(max = 720.dp)) {
                when (qosState) {
                    is QosProbeUiState.Idle -> {
                        Text(
                            text = stringResource(R.string.non_root_notice_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = CyanSignal
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.non_root_notice_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onStartProbe,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("start_qos_probe_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.start_probe))
                        }
                    }

                    is QosProbeUiState.Running -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = qosState.phase.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanSignal
                            )
                            Text(
                                text = "${(qosState.progress * 100).toInt()}%",
                                style = TelemetryTextStyles.MetricCompact,
                                color = CyanSignal
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { qosState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = CyanSignal,
                            trackColor = SurfaceElevated
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = qosState.statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LiveMiniMetric(
                                label = "实时 RTT",
                                value = qosState.liveRttMs?.let {
                                    String.format(Locale.US, "%.1f ms", it)
                                } ?: "--",
                                color = CyanSignal,
                                modifier = Modifier.weight(1f)
                            )
                            LiveMiniMetric(
                                label = "实时负载吞吐",
                                value = qosState.liveMbps?.let {
                                    String.format(Locale.US, "%.1f Mbps", it)
                                } ?: "--",
                                color = EmeraldHealthy,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        val idlePart = qosState.rttTrace.take(10)
                        val loadedPart = if (qosState.rttTrace.size > 10) qosState.rttTrace.drop(10) else emptyList()
                        LiveRttTraceChart(idleSamples = idlePart, loadedSamples = loadedPart)
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onCancelProbe,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("cancel_qos_probe_button"),
                            border = BorderStroke(1.dp, CoralCritical.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralCritical)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.stop_probe))
                        }
                    }

                    is QosProbeUiState.Error -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = CoralCritical
                            )
                            Text(
                                text = "探测未能完成",
                                style = MaterialTheme.typography.titleMedium,
                                color = CoralCritical
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = qosState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onStartProbe,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("retry_qos_probe_button")
                        ) {
                            Text(text = "重新开始探测")
                        }
                    }

                    is QosProbeUiState.Completed -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldHealthy,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "探测完成 · ${qosState.report.probeEndpointLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldHealthy
                                )
                            }
                            TextButton(
                                onClick = onStartProbe,
                                modifier = Modifier.testTag("rerun_qos_probe_button")
                            ) {
                                Text(text = "重新探测", color = CyanSignal)
                            }
                        }
                    }
                }
            }
        }

        // Completed Report Card
        if (qosState is QosProbeUiState.Completed) {
            item {
                QosReportCard(
                    report = qosState.report,
                    isSaved = qosState.savedRecordId != null,
                    onQuickSave = { onSaveReport(null, "") },
                    onOpenTagDialog = { showTagDialog = true },
                    onOpenGuideTab = onOpenGuideTab,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showTagDialog && qosState is QosProbeUiState.Completed) {
        QciTagDialog(
            initialQci = null,
            initialNote = "",
            onDismiss = { showTagDialog = false },
            onConfirm = { qci, note ->
                onSaveReport(qci, note)
                showTagDialog = false
            }
        )
    }
}

@Composable
private fun QosReportCard(
    report: QosProbeReport,
    isSaved: Boolean,
    onQuickSave: () -> Unit,
    onOpenTagDialog: () -> Unit,
    onOpenGuideTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tierColor = when (report.tier) {
        QosPriorityTier.HIGH_PRIORITY -> EmeraldHealthy
        QosPriorityTier.STANDARD_PRIORITY -> CyanSignal
        QosPriorityTier.CONGESTED_DEPRIORITIZED -> CoralCritical
        QosPriorityTier.RF_BOTTLENECK -> AmberCaution
        QosPriorityTier.WIFI_CHANNEL -> VioletSlice
    }

    InstrumentCard(
        modifier = modifier,
        borderColor = tierColor.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QoS 优先级行为推断",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            StatusPillBadge(text = report.tier.badge, accentColor = tierColor)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = report.tier.title,
            style = MaterialTheme.typography.headlineSmall,
            color = tierColor
        )
        Text(
            text = "推断参考：${report.inferredQciRange}（非基带直读）",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = report.summaryReason,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "建议：${report.actionableTip}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))
        LiveRttTraceChart(
            idleSamples = report.idleSamplesMs,
            loadedSamples = report.loadedSamplesMs
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "青色 = 空闲基线 RTT",
                style = MaterialTheme.typography.labelSmall,
                color = CyanSignal
            )
            Text(
                text = "橙/红 = 负载排队 RTT (Bufferbloat)",
                style = MaterialTheme.typography.labelSmall,
                color = AmberCaution
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = OutlineSubtle)
        Spacer(modifier = Modifier.height(12.dp))

        // 2x3 Metric Breakdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiveMiniMetric(
                label = "空闲平均 RTT",
                value = String.format(Locale.US, "%.1f ms", report.idleRttAvgMs),
                color = CyanSignal,
                modifier = Modifier.weight(1f)
            )
            LiveMiniMetric(
                label = "抖动 (Jitter)",
                value = String.format(Locale.US, "%.1f ms", report.jitterMs),
                color = if (report.jitterMs <= 12.0) EmeraldHealthy else AmberCaution,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiveMiniMetric(
                label = "负载平均 RTT",
                value = report.loadedRttAvgMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "--",
                color = AmberCaution,
                modifier = Modifier.weight(1f)
            )
            LiveMiniMetric(
                label = "延迟膨胀 (+Δ)",
                value = report.latencyInflationMs?.let { String.format(Locale.US, "+%.0f ms", it) } ?: "--",
                color = when {
                    report.latencyInflationMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    report.latencyInflationMs < 35.0 -> EmeraldHealthy
                    report.latencyInflationMs < 85.0 -> AmberCaution
                    else -> CoralCritical
                },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiveMiniMetric(
                label = "并发负载吞吐",
                value = report.throughputMbps?.let { String.format(Locale.US, "%.1f Mbps", it) } ?: "--",
                color = EmeraldHealthy,
                modifier = Modifier.weight(1f)
            )
            LiveMiniMetric(
                label = "P95 延迟 / 丢包",
                value = String.format(Locale.US, "%.0fms / %.0f%%", report.idleRttP95Ms, report.packetLossPercent),
                color = CyanSignal,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onQuickSave,
                enabled = !isSaved,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("save_qos_report_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = if (isSaved) "已存入本机" else "保存报告")
            }
            OutlinedButton(
                onClick = onOpenTagDialog,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("tag_verified_qci_button"),
                border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.Default.EditNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "标注实测 QCI")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = onOpenGuideTab,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_engineering_guide_from_report")
        ) {
            Icon(
                imageVector = Icons.Default.Build,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "打开免 Root 工程模式指南，核对精确 QCI")
        }
    }
}

@Composable
private fun LiveMiniMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = TelemetryTextStyles.MetricCompact,
                color = color,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QciTagDialog(
    initialQci: Int?,
    initialNote: String,
    onDismiss: () -> Unit,
    onConfirm: (Int?, String) -> Unit
) {
    var selectedQci by remember { mutableStateOf(initialQci) }
    var noteText by remember { mutableStateOf(initialNote) }
    val qciOptions = listOf(6, 7, 8, 9, 1, 5)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceBase,
        title = {
            Text(text = "标注工程模式实测 QCI / 5QI", color = MaterialTheme.colorScheme.onSurface)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "若你已通过手机工程模式或 ADB 核对到真实 QCI 档位，可在此标记并记录套餐或时段备注：",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedQci == null,
                        onClick = { selectedQci = null },
                        label = { Text("未标注") }
                    )
                    qciOptions.forEach { qci ->
                        FilterChip(
                            selected = selectedQci == qci,
                            onClick = { selectedQci = qci },
                            label = { Text("QCI $qci") }
                        )
                    }
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("备注（如：晚高峰 / 5G 加速包 / SIM1）") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qci_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedQci, noteText.trim()) },
                modifier = Modifier.testTag("confirm_qci_tag_button")
            ) {
                Text("保存标注")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
