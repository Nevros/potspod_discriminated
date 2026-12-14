package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SoftSlateText
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TriggerGold
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

enum class ChartAxis { LEFT, RIGHT }

data class TelemetrySeries(
    val label: String,
    val values: List<Double?>,
    val color: Color,
    val axis: ChartAxis = ChartAxis.LEFT,
    val fillArea: Boolean = false,
    val isTriggerMarker: Boolean = false,
    val unit: String = ""
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelemetryChartCard(
    title: String,
    labels: List<String>,
    seriesList: List<TelemetrySeries>,
    triggerNotes: List<String?> = emptyList(),
    leftRange: Pair<Double, Double>? = null,
    rightRange: Pair<Double, Double>? = null,
    leftBeginAtZero: Boolean = false,
    rightBeginAtZero: Boolean = false,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember(labels.size) { mutableStateOf<Int?>(null) }

    val hasAnyData = remember(seriesList) {
        seriesList.any { s -> s.values.any { it != null } }
    }

    val leftBounds = remember(seriesList, leftRange, leftBeginAtZero) {
        leftRange ?: computeAutoRange(
            seriesList.filter { it.axis == ChartAxis.LEFT }.flatMap { it.values }.filterNotNull(),
            beginAtZero = leftBeginAtZero
        )
    }
    val hasRightAxis = remember(seriesList) {
        seriesList.any { it.axis == ChartAxis.RIGHT }
    }
    val rightBounds = remember(seriesList, rightRange, rightBeginAtZero, hasRightAxis) {
        if (!hasRightAxis) null
        else rightRange ?: computeAutoRange(
            seriesList.filter { it.axis == ChartAxis.RIGHT }.flatMap { it.values }.filterNotNull(),
            beginAtZero = rightBeginAtZero
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MidnightSurface)
            .border(1.dp, SurfaceStroke, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Color-coded legend
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            seriesList.forEach { series ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(if (series.isTriggerMarker) 9.dp else 8.dp)
                            .clip(if (series.isTriggerMarker) RoundedCornerShape(2.dp) else CircleShape)
                            .background(series.color)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = series.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlateText
                    )
                }
            }
        }

        // Scrub readout pill when user touches/drags across chart
        val activeIdx = selectedIndex?.takeIf { it in labels.indices }
        if (activeIdx != null && hasAnyData) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ElevatedSurface)
                    .border(1.dp, SurfaceStroke, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = labels[activeIdx],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    val note = triggerNotes.getOrNull(activeIdx)?.takeIf { it.isNotBlank() }
                    if (note != null) {
                        Text(
                            text = "▲ $note",
                            style = MaterialTheme.typography.labelSmall,
                            color = TriggerGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    seriesList.filter { !it.isTriggerMarker }.forEach { s ->
                        val v = s.values.getOrNull(activeIdx)
                        if (v != null) {
                            Text(
                                text = "${s.label.substringBefore(" (")}: ${String.format(Locale.US, "%.1f", v)}${s.unit}",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = s.color
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!hasAnyData || labels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElevatedSurface.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No telemetry in this window yet.\nConnect laurs_pots_pod or Load CSV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSlateText
                )
            }
        } else {
            val leftColor = seriesList.firstOrNull { it.axis == ChartAxis.LEFT }?.color ?: SoftSlateText
            val rightColor = seriesList.firstOrNull { it.axis == ChartAxis.RIGHT }?.color ?: SoftSlateText

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Y-Axis Labels
                Column(
                    modifier = Modifier
                        .width(38.dp)
                        .height(172.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    val (lMin, lMax) = leftBounds
                    Text(formatAxisTick(lMax), fontFamily = MonoFontFamily, fontSize = 9.5.sp, color = leftColor)
                    Text(formatAxisTick((lMin + lMax) / 2.0), fontFamily = MonoFontFamily, fontSize = 9.5.sp, color = leftColor.copy(alpha = 0.75f))
                    Text(formatAxisTick(lMin), fontFamily = MonoFontFamily, fontSize = 9.5.sp, color = leftColor)
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Interactive Plot Canvas
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(172.dp)
                        .pointerInput(labels.size) {
                            detectTapGestures { offset ->
                                if (labels.size > 1) {
                                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val idx = (fraction * (labels.size - 1)).roundToInt()
                                    selectedIndex = if (selectedIndex == idx) null else idx
                                }
                            }
                        }
                        .pointerInput(labels.size) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, _ ->
                                    if (labels.size > 1) {
                                        val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        selectedIndex = (fraction * (labels.size - 1)).roundToInt()
                                    }
                                }
                            )
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val padTop = 8.dp.toPx()
                    val padBottom = 8.dp.toPx()
                    val plotH = (h - padTop - padBottom).coerceAtLeast(1f)
                    val count = labels.size

                    // Subtle horizontal grid lines
                    val gridEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    for (i in 0..4) {
                        val y = padTop + (plotH * i / 4f)
                        drawLine(
                            color = SurfaceStroke.copy(alpha = 0.65f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f,
                            pathEffect = if (i == 0 || i == 4) null else gridEffect
                        )
                    }

                    fun xFor(i: Int): Float = if (count <= 1) w / 2f else (i.toFloat() / (count - 1)) * w

                    fun yFor(value: Double, axis: ChartAxis): Float {
                        val (minV, maxV) = if (axis == ChartAxis.RIGHT && rightBounds != null) rightBounds else leftBounds
                        val span = (maxV - minV).takeIf { it > 1e-6 } ?: 1.0
                        val norm = ((value - minV) / span).coerceIn(0.0, 1.0)
                        return padTop + plotH * (1f - norm.toFloat())
                    }

                    // Draw line & area series first
                    for (series in seriesList.filter { !it.isTriggerMarker }) {
                        val linePath = Path()
                        val fillPath = Path()
                        var started = false
                        var firstX = 0f
                        var lastX = 0f

                        for (i in 0 until count) {
                            val v = series.values.getOrNull(i) ?: continue
                            val x = xFor(i)
                            val y = yFor(v, series.axis)
                            if (!started) {
                                linePath.moveTo(x, y)
                                if (series.fillArea) {
                                    fillPath.moveTo(x, padTop + plotH)
                                    fillPath.lineTo(x, y)
                                }
                                firstX = x
                                started = true
                            } else {
                                linePath.lineTo(x, y)
                                if (series.fillArea) {
                                    fillPath.lineTo(x, y)
                                }
                            }
                            lastX = x
                        }

                        if (started) {
                            if (series.fillArea && lastX >= firstX) {
                                fillPath.lineTo(lastX, padTop + plotH)
                                fillPath.close()
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            series.color.copy(alpha = 0.24f),
                                            series.color.copy(alpha = 0.02f)
                                        ),
                                        startY = padTop,
                                        endY = padTop + plotH
                                    )
                                )
                            }
                            drawPath(
                                path = linePath,
                                color = series.color,
                                style = Stroke(
                                    width = 2.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    // Draw yellow triangle trigger markers on top
                    for (series in seriesList.filter { it.isTriggerMarker }) {
                        val triRadius = 6.dp.toPx()
                        for (i in 0 until count) {
                            val v = series.values.getOrNull(i) ?: continue
                            val cx = xFor(i)
                            val cy = yFor(v, series.axis)
                            val tri = Path().apply {
                                moveTo(cx, cy - triRadius)
                                lineTo(cx + triRadius * 0.92f, cy + triRadius * 0.8f)
                                lineTo(cx - triRadius * 0.92f, cy + triRadius * 0.8f)
                                close()
                            }
                            drawPath(path = tri, color = series.color)
                        }
                    }

                    // Draw active scrub vertical hairline + dots
                    if (activeIdx != null) {
                        val cx = xFor(activeIdx)
                        drawLine(
                            color = Color.White.copy(alpha = 0.55f),
                            start = Offset(cx, padTop),
                            end = Offset(cx, padTop + plotH),
                            strokeWidth = 1.2.dp.toPx()
                        )
                        for (series in seriesList.filter { !it.isTriggerMarker }) {
                            val v = series.values.getOrNull(activeIdx) ?: continue
                            val cy = yFor(v, series.axis)
                            drawCircle(color = series.color, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(color = MidnightSurface, radius = 2.dp.toPx(), center = Offset(cx, cy))
                        }
                    }
                }

                // Optional Right Y-Axis Labels
                if (hasRightAxis && rightBounds != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(
                        modifier = Modifier
                            .width(38.dp)
                            .height(172.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.Start
                    ) {
                        val (rMin, rMax) = rightBounds
                        Text(formatAxisTick(rMax), fontFamily = MonoFontFamily, fontSize = 9.5.sp, color = rightColor)
                        Text(formatAxisTick((rMin + rMax) / 2.0), fontFamily = MonoFontFamily, fontSize = 9.5.sp, color = rightColor.copy(alpha = 0.75f))
                        Text(formatAxisTick(rMin), fontFamily = MonoFontFamily, fontSize = 9.5.sp, color = rightColor)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // X-Axis time labels (Start, Mid, End)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 44.dp, end = if (hasRightAxis) 44.dp else 0.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = labels.first(),
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    color = SoftSlateText
                )
                if (labels.size > 2) {
                    Text(
                        text = labels[labels.size / 2],
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        color = SoftSlateText
                    )
                }
                if (labels.size > 1) {
                    Text(
                        text = labels.last(),
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        color = SoftSlateText
                    )
                }
            }
        }
    }
}

private fun computeAutoRange(values: List<Double>, beginAtZero: Boolean): Pair<Double, Double> {
    if (values.isEmpty()) return 0.0 to 100.0
    var minV = values.min()
    var maxV = values.max()
    if (beginAtZero) {
        minV = minOf(0.0, minV)
    }
    if (maxV - minV < 1.0) {
        minV = floor(minV - 2.0)
        maxV = ceil(maxV + 2.0)
    } else {
        val pad = (maxV - minV) * 0.1
        minV = if (beginAtZero && minV == 0.0) 0.0 else minV - pad
        maxV += pad
    }
    return minV to maxV
}

private fun formatAxisTick(value: Double): String {
    return if (value >= 100.0 || value <= -100.0) {
        value.roundToInt().toString()
    } else if (value == value.roundToInt().toDouble()) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}
