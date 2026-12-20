package com.cherenkov.orderlist.ui.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.statistics.Bucket
import com.cherenkov.orderlist.domain.statistics.ChartStep
import com.cherenkov.orderlist.ui.formatAmount
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * График столбиками без сторонних библиотек: одна колонка на шаг периода, включая пустые.
 * Подписи дат выводятся не чаще семи раз, чтобы не накладывались; значения над колонками —
 * только когда колонок немного.
 */
@Composable
internal fun BarChart(
    buckets: List<Bucket>,
    metric: ChartMetric,
    step: ChartStep,
    modifier: Modifier = Modifier,
) {
    val values = buckets.map { if (metric == ChartMetric.SUM) it.sum else it.orderCount.toDouble() }
    val maxValue = values.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val showValues = buckets.size <= 8

    val textMeasurer = rememberTextMeasurer()
    val barColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val valueStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)
    val dateStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)

    Canvas(modifier = modifier.height(220.dp)) {
        if (buckets.isEmpty()) return@Canvas
        val dateLabelHeight = 18.dp.toPx()
        val chartHeight = size.height - dateLabelHeight
        val valueSpace = if (showValues) 18.dp.toPx() else 0f
        val slot = size.width / buckets.size
        val barWidth = minOf(slot * 0.72f, 28.dp.toPx())
        val labelEvery = ((buckets.size - 1) / 6).coerceAtLeast(1)

        buckets.forEachIndexed { index, bucket ->
            val value = values[index]
            val left = slot * index + (slot - barWidth) / 2
            val barHeight = (value / maxValue * (chartHeight - valueSpace)).toFloat()
            if (barHeight > 0f) {
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, chartHeight - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
            if (showValues && value > 0.0) {
                val label = textMeasurer.measure(formatChartValue(value, metric), valueStyle)
                drawText(
                    label,
                    topLeft = Offset(
                        x = centred(label.size.width, left, barWidth),
                        y = chartHeight - barHeight - label.size.height - 2.dp.toPx(),
                    ),
                )
            }
            // Первая, последняя и каждая шестая: подписи не накладываются друг на друга.
            val labelled = index % labelEvery == 0 ||
                (index == buckets.lastIndex && index % labelEvery >= labelEvery / 2)
            if (labelled) {
                val label = textMeasurer.measure(formatBucketLabel(bucket.startUtc, step), dateStyle)
                drawText(
                    label,
                    topLeft = Offset(x = centred(label.size.width, left, barWidth), y = chartHeight + 2.dp.toPx()),
                )
            }
        }
    }
}

/** Середина подписи совпадает с серединой колонки, но подпись не выходит за края графика. */
private fun DrawScope.centred(textWidth: Int, barLeft: Float, barWidth: Float): Float =
    (barLeft + barWidth / 2 - textWidth / 2).coerceIn(0f, (size.width - textWidth).coerceAtLeast(0f))

internal fun formatChartValue(value: Double, metric: ChartMetric): String = when (metric) {
    ChartMetric.SUM -> formatAmount(value)
    ChartMetric.COUNT -> value.toLong().toString()
}

private val shortMonthFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("LLL", Locale.forLanguageTag("ru"))

/** Подпись под колонкой: число месяца, дата или месяц — в зависимости от шага. */
internal fun formatBucketLabel(startUtc: Long, step: ChartStep): String {
    val date = DateUtils.toLocalDate(startUtc)
    return when (step) {
        ChartStep.DAY -> date.dayOfMonth.toString()
        ChartStep.WEEK -> DateUtils.formatDate(startUtc)
        ChartStep.MONTH -> shortMonthFormatter.format(date)
    }
}
