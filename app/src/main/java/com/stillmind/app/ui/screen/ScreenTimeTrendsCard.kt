package com.stillmind.app.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillmind.app.R
import com.stillmind.app.domain.DailyScreenTimePoint
import com.stillmind.app.domain.ScreenTimeAnalytics
import com.stillmind.app.ui.components.QuietCard
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ScreenTimeTrendsCard(
    state: ScreenTimeUiState,
    formatMinutes: (Int) -> String,
    formatDate: (java.time.LocalDate) -> String,
    onRangeSelected: (ScreenTimeRange) -> Unit,
    onDaySelected: (java.time.LocalDate?) -> Unit,
) {
    QuietCard {
        Text(stringResource(R.string.screen_trends_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.trendRange == ScreenTimeRange.DAYS_7,
                onClick = { onRangeSelected(ScreenTimeRange.DAYS_7) },
                label = { Text(stringResource(R.string.screen_trends_7d)) },
            )
            FilterChip(
                selected = state.trendRange == ScreenTimeRange.DAYS_30,
                onClick = { onRangeSelected(ScreenTimeRange.DAYS_30) },
                label = { Text(stringResource(R.string.screen_trends_30d)) },
            )
        }
        Spacer(Modifier.height(12.dp))
        if (!state.usageGranted) {
            Text(
                stringResource(R.string.screen_trends_no_permission),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@QuietCard
        }
        val summary = state.trendSummary
        if (summary == null || summary.points.isEmpty()) {
            Text(
                stringResource(R.string.screen_trends_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@QuietCard
        }
        val selected = summary.points.firstOrNull { it.date == state.selectedTrendDate }
        ScreenTimeBarChart(
            points = summary.points,
            averageMinutes = summary.averageMinutesExact,
            selectedDate = state.selectedTrendDate,
            averageLabel = stringResource(R.string.screen_trends_avg_label, formatMinutes(summary.averageMinutes)),
            onDaySelected = onDaySelected,
        )
        if (selected != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(
                    R.string.screen_trends_selected_day,
                    formatDate(selected.date),
                    formatMinutes(selected.totalMinutes),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else if (summary.totalMinutes == 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.screen_trends_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MetricColumn(
                label = stringResource(R.string.screen_trends_daily_avg),
                value = formatMinutes(summary.averageMinutes),
            )
            MetricColumn(
                label = stringResource(R.string.screen_trends_trend),
                value = formatDelta(summary.deltaPercent),
            )
            MetricColumn(
                label = stringResource(R.string.screen_trends_best_day),
                value = summary.bestDay?.let { day ->
                    stringResource(
                        R.string.screen_trends_best_day_value,
                        formatDate(day.date),
                        formatMinutes(day.totalMinutes),
                    )
                } ?: stringResource(R.string.screen_trends_delta_unavailable),
            )
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start, modifier = Modifier.padding(end = 8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun formatDelta(deltaPercent: Int?): String {
    if (deltaPercent == null) return stringResource(R.string.screen_trends_delta_unavailable)
    val signed = if (deltaPercent > 0) "+$deltaPercent" else deltaPercent.toString()
    return stringResource(R.string.screen_trends_delta, signed)
}

@Composable
private fun ScreenTimeBarChart(
    points: List<DailyScreenTimePoint>,
    averageMinutes: Float,
    selectedDate: java.time.LocalDate?,
    averageLabel: String,
    onDaySelected: (java.time.LocalDate?) -> Unit,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val selectedColor = MaterialTheme.colorScheme.secondary
    val averageColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val weekdayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EE", locale) }
    val dayFormatter = remember(locale) { DateTimeFormatter.ofPattern("d.M", locale) }
    val labelIndexes = remember(points.size) { ScreenTimeAnalytics.labelIndexes(points.size) }
    val labelStyle = TextStyle(color = labelColor, fontSize = 10.sp)
    val avgStyle = TextStyle(color = averageColor, fontSize = 11.sp)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(188.dp)
            .pointerInput(points, selectedDate) {
                detectTapGestures { offset ->
                    if (points.isEmpty()) return@detectTapGestures
                    val slot = size.width / points.size.toFloat()
                    val index = (offset.x / slot).toInt().coerceIn(0, points.lastIndex)
                    val tapped = points[index].date
                    onDaySelected(if (tapped == selectedDate) null else tapped)
                }
            },
    ) {
        if (points.isEmpty()) return@Canvas
        val leftPad = 4.dp.toPx()
        val rightPad = 4.dp.toPx()
        val topPad = 22.dp.toPx()
        val bottomPad = 28.dp.toPx()
        val chartWidth = size.width - leftPad - rightPad
        val chartHeight = size.height - topPad - bottomPad
        val maxMinutes = (points.maxOf { it.totalMinutes }.coerceAtLeast(averageMinutes.toInt()).coerceAtLeast(1)).toFloat()
        val slot = chartWidth / points.size
        val barWidth = (slot * 0.62f).coerceAtMost(18.dp.toPx()).coerceAtLeast(3.dp.toPx())

        points.forEachIndexed { index, point ->
            val fraction = (point.totalMinutes / maxMinutes).coerceIn(0f, 1f)
            val barHeight = if (point.totalMinutes <= 0) 2.dp.toPx() else (chartHeight * fraction).coerceAtLeast(3.dp.toPx())
            val x = leftPad + slot * index + (slot - barWidth) / 2f
            val y = topPad + chartHeight - barHeight
            drawRoundRect(
                color = if (point.date == selectedDate) selectedColor else barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
        }

        val avgY = topPad + chartHeight - (chartHeight * (averageMinutes / maxMinutes).coerceIn(0f, 1f))
        drawLine(
            color = averageColor,
            start = Offset(leftPad, avgY),
            end = Offset(size.width - rightPad, avgY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        )
        val avgLayout = textMeasurer.measure(averageLabel, avgStyle)
        drawText(
            textLayoutResult = avgLayout,
            topLeft = Offset(
                x = (size.width - avgLayout.size.width - rightPad).coerceAtLeast(leftPad),
                y = (avgY - avgLayout.size.height - 2.dp.toPx()).coerceAtLeast(0f),
            ),
        )

        labelIndexes.forEach { index ->
            val point = points[index]
            val label = if (points.size <= 7) {
                point.date.format(weekdayFormatter)
            } else {
                point.date.format(dayFormatter)
            }
            val layout = textMeasurer.measure(label, labelStyle)
            val centerX = leftPad + slot * index + slot / 2f
            val x = (centerX - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(x, size.height - layout.size.height),
            )
        }
    }
}