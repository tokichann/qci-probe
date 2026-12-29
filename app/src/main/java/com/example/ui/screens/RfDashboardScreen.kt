package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.rf.RfTelemetryState
import com.example.ui.components.InstrumentCard
import com.example.ui.components.LiveSignalOscilloscope
import com.example.ui.components.SignalArcGauge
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RfDashboardScreen(
    rfState: RfTelemetryState,
    onRefreshNow: () -> Unit,
    onPermissionsResult: () -> Unit,
    onSaveSnapshot: () -> Unit,
    onNavigateToProbe: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCqiDialog by remember { mutableStateOf(false) }
    var expandNeighbors by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onPermissionsResult()
    }

    val missingPermissions = !rfState.hasPhoneStatePermission || !rfState.hasLocationPermission

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("rf_dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header row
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
                        text = stringResource(R.string.rf_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val timeStr = if (rfState.lastUpdatedMillis > 0L) {
                        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                        "实时采样 · 更新于 ${fmt.format(Date(rfState.lastUpdatedMillis))}"
                    } else {
                        "正在初始化蜂窝遥测..."
                    }
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshNow,
                        modifier = Modifier.testTag("rf_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "手动刷新射频采样",
                            tint = CyanSignal,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onSaveSnapshot,
                        modifier = Modifier.testTag("rf_save_snapshot_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = stringResource(R.string.save_rf_snapshot),
                            tint = EmeraldHealthy,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Permission prompt card if needed
        if (missingPermissions) {
            item {
                InstrumentCard(
                    modifier = Modifier.widthIn(max = 720.dp),
                    containerColor = AmberCaution.copy(alpha = 0.08f),
                    borderColor = AmberCaution.copy(alpha = 0.45f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = AmberCaution,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.permission_banner_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberCaution
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.permission_banner_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_PHONE_STATE,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberCaution,
                            contentColor = Color(0xFF1F1302)
                        ),
                        modifier = Modifier.testTag("grant_rf_permissions_button")
                    ) {
                        Text(text = stringResource(R.string.grant_permissions))
                    }
                }
            }
        }

        // Carrier + NetworkCapabilities Hero Card
        item {
            InstrumentCard(modifier = Modifier.widthIn(max = 720.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CellTower,
                            contentDescription = "运营商基站",
                            tint = CyanSignal,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = rfState.carrierName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "PLMN ${rfState.mccMnc} · ${rfState.transportLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPillBadge(
                        text = rfState.networkTypeLabel,
                        accentColor = if (rfState.networkTypeLabel.contains("5G")) EmeraldHealthy else CyanSignal
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Responsive Gauge + Live Oscilloscope
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWide = maxWidth >= 460.dp
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SignalArcGauge(
                                rsrpDbm = rfState.servingCell.rsrpDbm,
                                grade = rfState.signalGrade,
                                gaugeSize = 148.dp
                            )
                            LiveSignalOscilloscope(
                                samples = rfState.signalHistory,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SignalArcGauge(
                                rsrpDbm = rfState.servingCell.rsrpDbm,
                                grade = rfState.signalGrade,
                                gaugeSize = 152.dp
                            )
                            LiveSignalOscilloscope(samples = rfState.signalHistory)
                        }
                    }
                }

                // NetworkCapabilities Slicing / Congestion Badges
                val capTags = rfState.capabilities.toSummaryTags()
                if (capTags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = OutlineSubtle)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Android NetworkCapabilities 能力与切片标识",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        capTags.forEach { tag ->
                            val tagColor = when {
                                tag.contains("切片") -> VioletSlice
                                tag.contains("非拥塞") -> EmeraldHealthy
                                tag.contains("拥塞") -> CoralCritical
                                tag.contains("Wi-Fi") -> AmberCaution
                                else -> CyanSignal
                            }
                            StatusPillBadge(text = tag, accentColor = tagColor)
                        }
                        rfState.capabilities.linkDownstreamKbps?.let { down ->
                            StatusPillBadge(
                                text = "系统预估下行 ${down / 1000} Mbps",
                                accentColor = CyanSignal
                            )
                        }
                    }
                }

                rfState.statusNote?.let { note ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberCaution
                    )
                }
            }
        }

        // Primary RF Signal Metrics Grid (2x2)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "射频信号质量指标",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "RSRQ (参考质量)",
                        value = rfState.servingCell.rsrqDb?.let { "$it dB" } ?: "--",
                        hint = "越接近 0 越纯净",
                        accent = CyanSignal,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "SINR / RSSNR (信噪比)",
                        value = rfState.servingCell.sinrDb?.let { "$it dB" } ?: "--",
                        hint = "> 13 dB 为优质",
                        accent = EmeraldHealthy,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "CQI (信道质量 · 非 QCI)",
                        value = rfState.servingCell.cqi?.toString() ?: "--",
                        hint = "点击查看与 QCI 区别",
                        accent = VioletSlice,
                        showInfoIcon = true,
                        onClick = { showCqiDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cqi_info_tile")
                    )
                    MetricTile(
                        label = "工作频段 (Band)",
                        value = rfState.servingCell.band,
                        hint = rfState.servingCell.arfcn?.let { "ARFCN $it" } ?: "频点待读取",
                        accent = CyanSignal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Serving Cell Identity Parameters
        item {
            InstrumentCard(modifier = Modifier.widthIn(max = 720.dp)) {
                Text(
                    text = "服务小区底层参数 (${rfState.servingCell.rat})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                CellParamRow(
                    leftLabel = "PCI (物理小区 ID)",
                    leftValue = rfState.servingCell.pci?.toString() ?: "--",
                    rightLabel = "TAC (跟踪区码)",
                    rightValue = rfState.servingCell.tac?.toString() ?: "--"
                )
                Spacer(modifier = Modifier.height(8.dp))
                CellParamRow(
                    leftLabel = "CI / NCI (小区标识)",
                    leftValue = rfState.servingCell.ci?.toString() ?: "--",
                    rightLabel = "小区带宽",
                    rightValue = rfState.servingCell.bandwidthKhz?.let { "${it / 1000} MHz" } ?: "--"
                )
                rfState.servingCell.timingAdvance?.let { ta ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "时间提前量 (TA): $ta · 估算基站距离约 ${(ta * 78)} m",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Expandable Neighbor Cells
        item {
            InstrumentCard(modifier = Modifier.widthIn(max = 720.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandNeighbors = !expandNeighbors }
                        .padding(vertical = 4.dp)
                        .testTag("neighbor_cells_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "邻区射频列表 (${rfState.neighborCells.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "用于判断是否存在更强频段或同频干扰",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (expandNeighbors) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expandNeighbors) "收起邻区" else "展开邻区",
                        tint = CyanSignal
                    )
                }

                AnimatedVisibility(visible = expandNeighbors) {
                    Column(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (rfState.neighborCells.isEmpty()) {
                            Text(
                                text = "当前基带暂未上报邻区测量报告。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            rfState.neighborCells.forEach { nb ->
                                Surface(
                                    color = SurfaceElevated,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, OutlineSubtle)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "${nb.rat} · ${nb.band}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "PCI ${nb.pci ?: "--"} · ARFCN ${nb.arfcn ?: "--"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = nb.rsrpDbm?.let { "$it dBm" } ?: "--",
                                            style = TelemetryTextStyles.MetricCompact,
                                            color = CyanSignal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick CTA to QoS Probe
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSaveSnapshot,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("bottom_save_snapshot_button"),
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.save_rf_snapshot))
                }
                Button(
                    onClick = onNavigateToProbe,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("goto_qos_probe_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "开始 QoS 压测")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showCqiDialog) {
        AlertDialog(
            onDismissRequest = { showCqiDialog = false },
            containerColor = SurfaceBase,
            title = {
                Text(
                    text = stringResource(R.string.cqi_vs_qci_title),
                    color = CyanSignal
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.cqi_vs_qci_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                TextButton(onClick = { showCqiDialog = false }) {
                    Text(text = "知道了", color = CyanSignal)
                }
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    hint: String,
    accent: Color,
    modifier: Modifier = Modifier,
    showInfoIcon: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Surface(
        modifier = cardModifier,
        shape = MaterialTheme.shapes.medium,
        color = SurfaceBase,
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (showInfoIcon) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "查看 CQI 说明",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = value,
                style = TelemetryTextStyles.MetricValue,
                color = accent,
                maxLines = 1
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CellParamRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = leftValue,
                style = TelemetryTextStyles.MetricCompact,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = rightValue,
                style = TelemetryTextStyles.MetricCompact,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
