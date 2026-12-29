package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.local.DiagnosticRecordEntity
import com.example.ui.HistoryFilter
import com.example.ui.components.InstrumentCard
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    records: List<DiagnosticRecordEntity>,
    activeFilter: HistoryFilter,
    compareMode: Boolean,
    compareSelectedIds: List<Long>,
    onFilterChange: (HistoryFilter) -> Unit,
    onToggleCompareMode: () -> Unit,
    onToggleCompareSelect: (Long) -> Unit,
    onUpdateVerification: (Long, Int?, String) -> Unit,
    onDeleteRecord: (Long) -> Unit,
    onClearAll: () -> Unit,
    onNavigateToProbe: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingRecord by remember { mutableStateOf<DiagnosticRecordEntity?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filteredRecords = remember(records, activeFilter) {
        when (activeFilter) {
            HistoryFilter.ALL -> records
            HistoryFilter.FIVE_G -> records.filter { it.networkType.contains("5G") }
            HistoryFilter.FOUR_G -> records.filter { it.networkType.contains("4G") || it.networkType.contains("LTE") }
            HistoryFilter.QOS_ONLY -> records.filter { it.recordType == DiagnosticRecordEntity.TYPE_QOS_PROBE }
            HistoryFilter.VERIFIED_QCI -> records.filter { it.verifiedQci != null }
        }
    }

    val comparePair = remember(records, compareSelectedIds) {
        if (compareSelectedIds.size == 2) {
            val a = records.firstOrNull { it.id == compareSelectedIds[0] }
            val b = records.firstOrNull { it.id == compareSelectedIds[1] }
            if (a != null && b != null) a to b else null
        } else null
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("history_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header + actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "共 ${records.size} 条本地记录 · 离线存储于本机",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (records.size >= 2) {
                        IconButton(
                            onClick = onToggleCompareMode,
                            modifier = Modifier.testTag("toggle_compare_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CompareArrows,
                                contentDescription = if (compareMode) "退出对比模式" else "进入双记录对比模式",
                                tint = if (compareMode) EmeraldHealthy else CyanSignal,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (records.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_all_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "清空所有记录",
                                tint = CoralCritical,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Filter row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Compare mode banner / side-by-side delta panel
        if (compareMode) {
            item {
                if (comparePair == null) {
                    InstrumentCard(
                        modifier = Modifier.widthIn(max = 720.dp),
                        containerColor = EmeraldHealthy.copy(alpha = 0.08f),
                        borderColor = EmeraldHealthy.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = "对比模式已开启 (${compareSelectedIds.size}/2)",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldHealthy
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "请勾选任意 2 条记录（例如晚高峰 vs 凌晨，或不同 SIM 卡），即可查看 RSRP、延迟膨胀与吞吐差值。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    ComparisonPanel(
                        recordA = comparePair.first,
                        recordB = comparePair.second,
                        onCloseCompare = onToggleCompareMode,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }
        }

        // Empty State or Records List
        if (filteredRecords.isEmpty()) {
            item {
                InstrumentCard(modifier = Modifier.widthIn(max = 720.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = CyanSignal.copy(alpha = 0.65f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (records.isEmpty()) "尚无本地检测记录" else "当前筛选条件下没有匹配记录",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "你可以在「射频」页保存基站快照，或在「压测」页完成 QoS 探测后存入本机进行跨时段对比。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onNavigateToProbe,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("empty_history_start_probe")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("前往 QoS 压测")
                        }
                    }
                }
            }
        } else {
            items(filteredRecords, key = { it.id }) { record ->
                HistoryRecordCard(
                    record = record,
                    compareMode = compareMode,
                    isSelectedForCompare = compareSelectedIds.contains(record.id),
                    onToggleSelect = { onToggleCompareSelect(record.id) },
                    onEditTag = { editingRecord = record },
                    onDelete = { onDeleteRecord(record.id) },
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    editingRecord?.let { rec ->
        QciTagDialog(
            initialQci = rec.verifiedQci,
            initialNote = rec.note,
            onDismiss = { editingRecord = null },
            onConfirm = { qci, note ->
                onUpdateVerification(rec.id, qci, note)
                editingRecord = null
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SurfaceBase,
            title = { Text("清空所有本地记录？") },
            text = {
                Text(
                    text = "此操作将永久删除本机保存的所有射频快照与 QoS 压测记录，无法撤销。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAll()
                        showClearDialog = false
                    }
                ) {
                    Text("确认清空", color = CoralCritical)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun HistoryRecordCard(
    record: DiagnosticRecordEntity,
    compareMode: Boolean,
    isSelectedForCompare: Boolean,
    onToggleSelect: () -> Unit,
    onEditTag: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeText = remember(record.timestampMillis) {
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(record.timestampMillis))
    }
    val isQos = record.recordType == DiagnosticRecordEntity.TYPE_QOS_PROBE

    InstrumentCard(
        modifier = modifier.then(
            if (compareMode) Modifier.clickable(onClick = onToggleSelect) else Modifier
        ),
        borderColor = if (isSelectedForCompare) EmeraldHealthy else OutlineSubtle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (compareMode) {
                    Checkbox(
                        checked = isSelectedForCompare,
                        onCheckedChange = { onToggleSelect() }
                    )
                }
                Column {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPillBadge(
                            text = if (isQos) "QoS 压测" else "射频快照",
                            accentColor = if (isQos) CyanSignal else EmeraldHealthy
                        )
                        record.verifiedQci?.let { qci ->
                            StatusPillBadge(
                                text = "实测 QCI $qci",
                                accentColor = VioletSlice
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${record.carrierName} · ${record.networkType}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$timeText · ${record.band} · PCI ${record.pci ?: "--"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!compareMode) {
                Row {
                    IconButton(
                        onClick = onEditTag,
                        modifier = Modifier.testTag("edit_record_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditNote,
                            contentDescription = "编辑实测 QCI 与备注",
                            tint = CyanSignal,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_record_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "删除此记录",
                            tint = CoralCritical.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = OutlineSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        // Compact metrics line
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactDataPill(
                label = "RSRP",
                value = record.rsrpDbm?.let { "$it dBm" } ?: "--",
                modifier = Modifier.weight(1f)
            )
            CompactDataPill(
                label = "SINR",
                value = record.sinrDb?.let { "$it dB" } ?: "--",
                modifier = Modifier.weight(1f)
            )
            if (isQos) {
                CompactDataPill(
                    label = "空闲/膨胀",
                    value = "${record.idleRttAvgMs?.toInt() ?: "--"}/+${record.latencyInflationMs?.toInt() ?: "--"}ms",
                    modifier = Modifier.weight(1.25f)
                )
                CompactDataPill(
                    label = "吞吐",
                    value = record.throughputMbps?.let { String.format(Locale.US, "%.1fM", it) } ?: "--",
                    modifier = Modifier.weight(0.95f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${record.inferredTier} · ${record.inferredQciRange}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (record.note.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "备注：${record.note}",
                style = MaterialTheme.typography.bodySmall,
                color = AmberCaution
            )
        }
    }
}

@Composable
private fun CompactDataPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = TelemetryTextStyles.MetricCompact,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ComparisonPanel(
    recordA: DiagnosticRecordEntity,
    recordB: DiagnosticRecordEntity,
    onCloseCompare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    InstrumentCard(
        modifier = modifier,
        borderColor = EmeraldHealthy.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "双记录对比分析 (A vs B)",
                style = MaterialTheme.typography.titleMedium,
                color = EmeraldHealthy
            )
            TextButton(onClick = onCloseCompare) {
                Text("退出对比", color = CyanSignal)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "A: ${fmt.format(Date(recordA.timestampMillis))} · ${recordA.carrierName} ${recordA.band}",
            style = MaterialTheme.typography.labelSmall,
            color = CyanSignal
        )
        Text(
            text = "B: ${fmt.format(Date(recordB.timestampMillis))} · ${recordB.carrierName} ${recordB.band}",
            style = MaterialTheme.typography.labelSmall,
            color = VioletSlice
        )
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = OutlineSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        CompareMetricRow(
            metric = "RSRP",
            valA = recordA.rsrpDbm?.let { "$it dBm" } ?: "--",
            valB = recordB.rsrpDbm?.let { "$it dBm" } ?: "--",
            delta = if (recordA.rsrpDbm != null && recordB.rsrpDbm != null) {
                val d = recordB.rsrpDbm - recordA.rsrpDbm
                "${if (d >= 0) "+" else ""}$d dB"
            } else "--",
            positiveIsGood = (recordB.rsrpDbm ?: 0) >= (recordA.rsrpDbm ?: 0)
        )
        CompareMetricRow(
            metric = "空闲延迟",
            valA = recordA.idleRttAvgMs?.let { "${it.toInt()} ms" } ?: "--",
            valB = recordB.idleRttAvgMs?.let { "${it.toInt()} ms" } ?: "--",
            delta = if (recordA.idleRttAvgMs != null && recordB.idleRttAvgMs != null) {
                val d = (recordB.idleRttAvgMs - recordA.idleRttAvgMs).toInt()
                "${if (d >= 0) "+" else ""}$d ms"
            } else "--",
            positiveIsGood = (recordB.idleRttAvgMs ?: Double.MAX_VALUE) <= (recordA.idleRttAvgMs ?: Double.MAX_VALUE)
        )
        CompareMetricRow(
            metric = "负载膨胀",
            valA = recordA.latencyInflationMs?.let { "+${it.toInt()} ms" } ?: "--",
            valB = recordB.latencyInflationMs?.let { "+${it.toInt()} ms" } ?: "--",
            delta = if (recordA.latencyInflationMs != null && recordB.latencyInflationMs != null) {
                val d = (recordB.latencyInflationMs - recordA.latencyInflationMs).toInt()
                "${if (d >= 0) "+" else ""}$d ms"
            } else "--",
            positiveIsGood = (recordB.latencyInflationMs ?: Double.MAX_VALUE) <= (recordA.latencyInflationMs ?: Double.MAX_VALUE)
        )
        CompareMetricRow(
            metric = "并发吞吐",
            valA = recordA.throughputMbps?.let { String.format(Locale.US, "%.1f Mbps", it) } ?: "--",
            valB = recordB.throughputMbps?.let { String.format(Locale.US, "%.1f Mbps", it) } ?: "--",
            delta = if (recordA.throughputMbps != null && recordB.throughputMbps != null) {
                val d = recordB.throughputMbps - recordA.throughputMbps
                String.format(Locale.US, "%+.1f M", d)
            } else "--",
            positiveIsGood = (recordB.throughputMbps ?: 0.0) >= (recordA.throughputMbps ?: 0.0)
        )
        CompareMetricRow(
            metric = "实测 QCI",
            valA = recordA.verifiedQci?.let { "QCI $it" } ?: "未标",
            valB = recordB.verifiedQci?.let { "QCI $it" } ?: "未标",
            delta = "--",
            positiveIsGood = true
        )
    }
}

@Composable
private fun CompareMetricRow(
    metric: String,
    valA: String,
    valB: String,
    delta: String,
    positiveIsGood: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = metric,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = valA,
            style = TelemetryTextStyles.MetricCompact,
            color = CyanSignal,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valB,
            style = TelemetryTextStyles.MetricCompact,
            color = VioletSlice,
            modifier = Modifier.weight(1f)
        )
        val deltaColor: Color = if (delta == "--") {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else if (positiveIsGood) {
            EmeraldHealthy
        } else {
            CoralCritical
        }
        Text(
            text = delta,
            style = TelemetryTextStyles.MetricCompact,
            color = deltaColor,
            modifier = Modifier.weight(0.85f)
        )
    }
}
