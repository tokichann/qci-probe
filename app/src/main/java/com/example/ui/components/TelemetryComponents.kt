package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.rf.SignalGrade
import com.example.data.rf.SignalSample
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CoralCritical
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.EmeraldHealthy
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TelemetryTextStyles
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InstrumentCard(
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceBase,
    borderColor: Color = OutlineSubtle,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor
        )
    }
}

@Composable
fun signalGradeColor(grade: SignalGrade): Color = when (grade) {
    SignalGrade.EXCELLENT -> EmeraldHealthy
    SignalGrade.GOOD -> CyanSignal
    SignalGrade.FAIR -> AmberCaution
    SignalGrade.POOR -> CoralCritical
    SignalGrade.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun SignalArcGauge(
    rsrpDbm: Int?,
    grade: SignalGrade,
    modifier: Modifier = Modifier,
    gaugeSize: Dp = 152.dp
) {
    val targetFraction = if (rsrpDbm != null) {
        ((rsrpDbm + 140f) / 85f).coerceIn(0.05f, 1f)
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "rsrp_arc_fraction"
    )
    val activeColor = signalGradeColor(grade)
    val trackColor = SurfaceElevated

    Box(
        modifier = modifier.size(gaugeSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 11.dp.toPx()
            val inset = strokeWidth / 2f + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val startAngle = 150f
            val sweepTotal = 240f

            // Background arc
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Subtle tick marks
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 1.dp.toPx()
            val innerR = outerR - 4.dp.toPx()
            for (i in 0..12) {
                val deg = startAngle + (sweepTotal / 12f) * i
                val rad = Math.toRadians(deg.toDouble())
                val p1 = Offset(
                    center.x + (innerR * cos(rad)).toFloat(),
                    center.y + (innerR * sin(rad)).toFloat()
                )
                val p2 = Offset(
                    center.x + (outerR * cos(rad)).toFloat(),
                    center.y + (outerR * sin(rad)).toFloat()
                )
                drawLine(
                    color = OutlineSubtle,
                    start = p1,
                    end = p2,
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Active signal arc
            if (animatedFraction > 0.01f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to activeColor.copy(alpha = 0.65f),
                        0.5f to activeColor,
                        1.0f to activeColor
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * animatedFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "RSRP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = rsrpDbm?.toString() ?: "--",
                style = TelemetryTextStyles.HeroReadout,
                color = if (rsrpDbm != null) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (rsrpDbm != null) "dBm · ${grade.label}" else "等待信号",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LiveSignalOscilloscope(
    samples: List<SignalSample>,
    modifier: Modifier = Modifier
) {
    val gridColor = OutlineSubtle.copy(alpha = 0.7f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "实时 RSRP 示波轨迹",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${samples.size} 采样点",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBg)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp))
        ) {
            val validPoints = samples.mapNotNull { it.rsrpDbm }
            if (validPoints.size < 2) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (validPoints.isEmpty()) "等待蜂窝信号采样..." else "正在绘制实时波形...",
                        style = MaterialTheme.typography.bodySmall,
                        color = labelColor
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    val minDbm = -130f
                    val maxDbm = -60f
                    val range = maxDbm - minDbm

                    // Reference grid lines (-80, -100, -120)
                    listOf(-80f, -100f, -120f).forEach { ref ->
                        val y = size.height * (1f - ((ref - minDbm) / range).coerceIn(0f, 1f))
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val stepX = size.width / (validPoints.size - 1).coerceAtLeast(1)
                    val linePath = Path()
                    val fillPath = Path()
                    var lastPoint = Offset.Zero

                    validPoints.forEachIndexed { idx, value ->
                        val x = idx * stepX
                        val normY = ((value.toFloat() - minDbm) / range).coerceIn(0f, 1f)
                        val y = size.height * (1f - normY)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, size.height)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        lastPoint = Offset(x, y)
                    }

                    fillPath.lineTo(lastPoint.x, size.height)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                CyanSignal.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = CyanSignal,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = CyanSignal.copy(alpha = 0.28f),
                        radius = 6.dp.toPx(),
                        center = lastPoint
                    )
                    drawCircle(
                        color = CyanSignal,
                        radius = 3.dp.toPx(),
                        center = lastPoint
                    )
                }
            }
        }
    }
}

@Composable
fun LiveRttTraceChart(
    idleSamples: List<Double>,
    loadedSamples: List<Double>,
    modifier: Modifier = Modifier
) {
    val all = idleSamples + loadedSamples
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp))
    ) {
        if (all.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "等待 RTT 采样数据...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 12.dp)
            ) {
                val maxVal = (all.maxOrNull() ?: 100.0).coerceAtLeast(60.0)
                val barCount = all.size.coerceAtLeast(1)
                val slotW = size.width / barCount
                val barW = (slotW * 0.58f).coerceIn(4.dp.toPx(), 18.dp.toPx())

                // Horizontal grid lines
                for (i in 0..2) {
                    val y = size.height * (i / 2f)
                    drawLine(
                        color = OutlineSubtle.copy(alpha = 0.6f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                all.forEachIndexed { index, rtt ->
                    val isLoaded = index >= idleSamples.size
                    val barHeight = ((rtt / maxVal).toFloat().coerceIn(0.06f, 1f)) * size.height
                    val left = index * slotW + (slotW - barW) / 2f
                    val top = size.height - barHeight
                    val barColor = if (isLoaded) {
                        if (rtt > (idleSamples.average().takeIf { !it.isNaN() } ?: 40.0) + 70.0) {
                            CoralCritical
                        } else {
                            AmberCaution
                        }
                    } else {
                        CyanSignal
                    }
                    drawRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barW, barHeight)
                    )
                }
            }
        }
    }
}

@Composable
fun HeroSpectrumBanner(
    title: String,
    subtitle: String,
    badgeText: String,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_rf_spectrum_bg_1798552320928)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, OutlineSubtle, MaterialTheme.shapes.large)
    ) {
        AsyncImage(
            model = R.drawable.img_rf_spectrum_bg_1798552320928,
            contentDescription = "射频频谱视觉装饰图",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to ObsidianBg.copy(alpha = 0.94f),
                        0.58f to ObsidianBg.copy(alpha = 0.78f),
                        1.0f to ObsidianBg.copy(alpha = 0.28f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            StatusPillBadge(text = badgeText, accentColor = CyanSignal)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}
