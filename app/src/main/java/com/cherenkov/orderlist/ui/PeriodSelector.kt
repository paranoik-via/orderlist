package com.cherenkov.orderlist.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.statistics.Period
import com.cherenkov.orderlist.domain.statistics.endUtc
import com.cherenkov.orderlist.domain.statistics.firstDay
import com.cherenkov.orderlist.domain.statistics.lastDay
import com.cherenkov.orderlist.domain.statistics.next
import com.cherenkov.orderlist.domain.statistics.previous
import com.cherenkov.orderlist.domain.statistics.startUtc
import com.cherenkov.orderlist.ui.edit.DateField
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Заголовок периода: «Декабрь 2026», «4-й квартал 2026», «2026 год», диапазон дат. */
@Composable
fun periodTitle(period: Period): String = when (period) {
    is Period.Month -> monthTitleFormatter.format(LocalDate.of(period.year, period.month, 1))
        .replaceFirstChar { it.titlecase() }
    is Period.Quarter -> stringResource(R.string.period_quarter_title, period.quarter, period.year)
    is Period.Year -> stringResource(R.string.period_year_title, period.year)
    is Period.Range -> stringResource(
        R.string.period_range_title,
        DateUtils.formatDate(period.startUtc ?: 0L),
        DateUtils.formatDate(period.endUtc ?: 0L),
    )
    Period.All -> stringResource(R.string.period_all)
}

private val monthTitleFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("ru"))

/** Каким был бы период того же места календаря, но другого вида. */
private fun Period.toKind(kind: Kind, today: LocalDate): Period {
    val anchor = firstDay ?: today
    return when (kind) {
        Kind.MONTH -> Period.Month(anchor.year, anchor.monthValue)
        Kind.QUARTER -> Period.Quarter(anchor.year, (anchor.monthValue - 1) / 3 + 1)
        Kind.YEAR -> Period.Year(anchor.year)
        Kind.RANGE -> {
            val from = startUtc
            val to = endUtc
            if (from != null && to != null) {
                Period.Range(from, to)
            } else {
                // Без границ (например, «всё время») произвольным становится текущий месяц.
                val month = Period.Month(anchor.year, anchor.monthValue)
                Period.Range(month.startUtc!!, month.endUtc!!)
            }
        }
        Kind.ALL -> Period.All
    }
}

private enum class Kind { MONTH, QUARTER, YEAR, RANGE, ALL }

/**
 * Выбор периода: месяц, квартал или год со стрелками на соседний, произвольный диапазон
 * или «всё время». Общий для статистики и экспорта.
 *
 * @param allowAll показывать ли вариант «Всё время».
 */
@Composable
fun PeriodSelector(
    period: Period,
    allowAll: Boolean,
    onChange: (Period) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    var pickingEdge by remember { mutableStateOf<Edge?>(null) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KindChip(R.string.period_month, period is Period.Month) { onChange(period.toKind(Kind.MONTH, today)) }
            KindChip(R.string.period_quarter, period is Period.Quarter) { onChange(period.toKind(Kind.QUARTER, today)) }
            KindChip(R.string.period_year, period is Period.Year) { onChange(period.toKind(Kind.YEAR, today)) }
            if (allowAll) {
                KindChip(R.string.period_all, period is Period.All) { onChange(Period.All) }
            }
            KindChip(R.string.period_range, period is Period.Range) { onChange(period.toKind(Kind.RANGE, today)) }
        }

        when (period) {
            is Period.Month, is Period.Quarter, is Period.Year -> Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onChange(period.previous()) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.period_prev))
                }
                Text(
                    text = periodTitle(period),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onChange(period.next()) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.period_next))
                }
            }

            is Period.Range -> Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DateField(
                    label = stringResource(R.string.period_from),
                    dateUtc = period.startUtc,
                    emptyText = "",
                    onPick = { pickingEdge = Edge.FROM },
                    onClear = null,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                DateField(
                    label = stringResource(R.string.period_to),
                    dateUtc = period.endUtc,
                    emptyText = "",
                    onPick = { pickingEdge = Edge.TO },
                    onClear = null,
                    modifier = Modifier.weight(1f),
                )
            }

            Period.All -> Text(
                text = stringResource(R.string.period_all_hint),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }

    pickingEdge?.let { edge ->
        val current = (if (edge == Edge.FROM) period.startUtc else period.endUtc) ?: DateUtils.todayUtcMillis()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = current)
        DatePickerDialog(
            onDismissRequest = { pickingEdge = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            val pickedUtc = DateUtils.normalizeToStartOfDay(picked)
                            val from = period.startUtc ?: pickedUtc
                            val to = period.endUtc ?: pickedUtc
                            // Range понимает перепутанные местами даты сам, но приведём к порядку сразу.
                            val newRange = if (edge == Edge.FROM) Period.Range(pickedUtc, to) else Period.Range(from, pickedUtc)
                            onChange(newRange)
                        }
                        pickingEdge = null
                    },
                ) {
                    Text(stringResource(R.string.order_dialog_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingEdge = null }) {
                    Text(stringResource(R.string.order_dialog_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private enum class Edge { FROM, TO }

@Composable
private fun KindChip(titleRes: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(titleRes)) },
    )
}
