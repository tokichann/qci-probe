package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.guide.AdbCommandGuide
import com.example.data.guide.OemDialGuide
import com.example.data.guide.QciKnowledgeBase
import com.example.data.guide.QciStandardEntry
import com.example.ui.components.InstrumentCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.EmeraldHealthy
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.TelemetryTextStyles
import com.example.ui.theme.VioletSlice

@Composable
fun EngineeringGuideScreen(
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) }
    val sections = listOf("工程模式", "ADB 核对", "QCI 百科")
    val (matchedGuide, sortedGuides) = remember { QciKnowledgeBase.sortedGuidesForCurrentDevice() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("engineering_guide_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.guide_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    sections.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedSection == index,
                            onClick = { selectedSection = index },
                            shape = SegmentedButtonDefaults.itemShape(index, sections.size),
                            modifier = Modifier.testTag("guide_segment_$index")
                        ) {
                            Text(text = label, maxLines = 1)
                        }
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> {
                item {
                    InstrumentCard(
                        modifier = Modifier.widthIn(max = 720.dp),
                        borderColor = CyanSignal.copy(alpha = 0.4f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = CyanSignal,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "当前设备：${QciKnowledgeBase.detectedBrandDisplay}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "点击「打开拨号盘」仅跳转系统拨号界面（无需敏感权限），绝不会自动拨出。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(sortedGuides, key = { it.id }) { guide ->
                    OemDialGuideCard(
                        guide = guide,
                        isRecommended = matchedGuide?.id == guide.id,
                        onOpenDialer = {
                            openSystemDialer(context, guide.dialCode, onNotify)
                        },
                        onCopyCode = {
                            copyToClipboard(context, "工程代码", guide.dialCode)
                            onNotify("已复制 ${guide.dialCode} 到剪贴板")
                        },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }

            1 -> {
                item {
                    InstrumentCard(
                        modifier = Modifier.widthIn(max = 720.dp),
                        borderColor = VioletSlice.copy(alpha = 0.45f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = VioletSlice
                            )
                            Text(
                                text = "免 Root 电脑端 ADB 诊断方法",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "当部分机型屏蔽拨号工程代码时，可开启手机「开发者选项 -> USB 调试」连接电脑，通过以下免 Root ADB 命令直接读取 Android Telephony 与 Connectivity 系统服务状态。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(QciKnowledgeBase.adbGuides, key = { it.title }) { adb ->
                    AdbGuideCard(
                        guide = adb,
                        onCopy = {
                            copyToClipboard(context, adb.title, adb.command)
                            onNotify("已复制 ADB 命令到剪贴板")
                        },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }

            2 -> {
                item {
                    InstrumentCard(
                        modifier = Modifier.widthIn(max = 720.dp),
                        containerColor = CyanSignal.copy(alpha = 0.08f),
                        borderColor = CyanSignal.copy(alpha = 0.45f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = CyanSignal
                            )
                            Text(
                                text = "核心科普：CQI ≠ QCI（最常见误区）",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanSignal
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.cqi_vs_qci_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                items(QciKnowledgeBase.qciReferenceTable, key = { it.qci }) { entry ->
                    QciReferenceCard(
                        entry = entry,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun OemDialGuideCard(
    guide: OemDialGuide,
    isRecommended: Boolean,
    onOpenDialer: () -> Unit,
    onCopyCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    InstrumentCard(
        modifier = modifier,
        borderColor = if (isRecommended) EmeraldHealthy.copy(alpha = 0.65f) else OutlineSubtle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = guide.brandLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = guide.menuName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isRecommended) {
                StatusPillBadge(text = "本机匹配", accentColor = EmeraldHealthy)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianBg)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = guide.dialCode,
                style = TelemetryTextStyles.MetricValue,
                color = CyanSignal
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = guide.qciSupportNote,
            style = MaterialTheme.typography.labelMedium,
            color = EmeraldHealthy
        )
        Spacer(modifier = Modifier.height(8.dp))
        guide.steps.forEachIndexed { idx, step ->
            Text(
                text = "${idx + 1}. $step",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onOpenDialer,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("dial_code_${guide.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Dialpad,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("打开拨号盘")
            }
            OutlinedButton(
                onClick = onCopyCode,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("copy_code_${guide.id}"),
                border = BorderStroke(1.dp, OutlineSubtle)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("复制代码")
            }
        }
    }
}

@Composable
private fun AdbGuideCard(
    guide: AdbCommandGuide,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    InstrumentCard(modifier = modifier) {
        Text(
            text = guide.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianBg)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(8.dp))
                .padding(12.dp)
        ) {
            Text(
                text = guide.command,
                style = TelemetryTextStyles.CodeBlock,
                color = EmeraldHealthy
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = guide.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onCopy,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("copy_adb_${guide.title.hashCode()}"),
            border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.5f))
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("复制 ADB 命令")
        }
    }
}

@Composable
private fun QciReferenceCard(
    entry: QciStandardEntry,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (entry.qci) {
        "QCI 1", "QCI 5" -> VioletSlice
        "QCI 6" -> EmeraldHealthy
        "QCI 7" -> CyanSignal
        "QCI 8" -> AmberCaution
        else -> CoralCritical
    }

    InstrumentCard(
        modifier = modifier,
        containerColor = SurfaceBase,
        borderColor = OutlineSubtle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPillBadge(text = "${entry.qci} / ${entry.fiveQi}", accentColor = badgeColor)
                Text(
                    text = entry.category,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = entry.priorityLevel,
                style = MaterialTheme.typography.labelMedium,
                color = badgeColor
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = entry.typicalUse,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = entry.carrierReference,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun openSystemDialer(
    context: Context,
    code: String,
    onNotify: (String) -> Unit
) {
    val intent = Intent(Intent.ACTION_DIAL).apply {
        data = Uri.parse("tel:${Uri.encode(code)}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        copyToClipboard(context, "工程代码", code)
        onNotify("未能打开系统拨号盘，已将 $code 复制到剪贴板")
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
