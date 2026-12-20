package com.cherenkov.orderlist.domain.statistics

import com.cherenkov.orderlist.domain.DateUtils
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

/**
 * Период, за который считаются статистика и экспорт. Границы — календарные дни
 * пользователя, обе даты включительно.
 */
sealed interface Period {
    data class Month(val year: Int, val month: Int) : Period
    data class Quarter(val year: Int, val quarter: Int) : Period
    data class Year(val year: Int) : Period

    /** Произвольный диапазон. Даты — полночь UTC (см. [DateUtils]); перепутанные местами понимаются. */
    data class Range(val fromUtc: Long, val toUtc: Long) : Period

    /** Без ограничения по датам. */
    data object All : Period

    companion object {
        fun currentMonth(today: LocalDate): Month = Month(today.year, today.monthValue)
        fun currentQuarter(today: LocalDate): Quarter = Quarter(today.year, (today.monthValue - 1) / 3 + 1)
        fun currentYear(today: LocalDate): Year = Year(today.year)
    }
}

/** Шаг графика: одна колонка — день, неделя (с понедельника) или месяц. */
enum class ChartStep { DAY, WEEK, MONTH }

/** Первый день периода. */
val Period.firstDay: LocalDate?
    get() = when (this) {
        is Period.Month -> LocalDate.of(year, month, 1)
        is Period.Quarter -> LocalDate.of(year, (quarter - 1) * 3 + 1, 1)
        is Period.Year -> LocalDate.of(year, 1, 1)
        is Period.Range -> if (fromUtc <= toUtc) DateUtils.toLocalDate(fromUtc) else DateUtils.toLocalDate(toUtc)
        Period.All -> null
    }

/** Последний день периода. */
val Period.lastDay: LocalDate?
    get() = when (this) {
        is Period.Month -> firstDay?.plusMonths(1)?.minusDays(1)
        is Period.Quarter -> firstDay?.plusMonths(3)?.minusDays(1)
        is Period.Year -> firstDay?.plusYears(1)?.minusDays(1)
        is Period.Range -> if (fromUtc <= toUtc) DateUtils.toLocalDate(toUtc) else DateUtils.toLocalDate(fromUtc)
        Period.All -> null
    }

/** Начало периода — полночь UTC или `null` для [Period.All]. */
val Period.startUtc: Long?
    get() = firstDay?.let { DateUtils.fromLocalDate(it) }

/** Конец периода — полночь UTC (включительно) или `null` для [Period.All]. */
val Period.endUtc: Long?
    get() = lastDay?.let { DateUtils.fromLocalDate(it) }

/**
 * Попадает ли дата (полночь UTC) в период. «Всё время» содержит любую дату.
 * Дата без значения не попадает ни в один период: по ней нельзя определить принадлежность.
 */
fun Period.contains(dateUtc: Long?): Boolean {
    if (dateUtc == null) return false
    if (this is Period.All) return true
    val start = startUtc
    val end = endUtc
    return start != null && end != null && dateUtc in start..end
}

/** Соседний период назад. Для произвольного диапазона и «всё время» стрелок нет. */
fun Period.previous(): Period = when (this) {
    is Period.Month -> firstDay?.minusMonths(1)?.let { Period.Month(it.year, it.monthValue) } ?: this
    is Period.Quarter -> if (quarter == 1) Period.Quarter(year - 1, 4) else Period.Quarter(year, quarter - 1)
    is Period.Year -> Period.Year(year - 1)
    is Period.Range, Period.All -> this
}

/** Соседний период вперёд. Для произвольного диапазона и «всё время» стрелок нет. */
fun Period.next(): Period = when (this) {
    is Period.Month -> firstDay?.plusMonths(1)?.let { Period.Month(it.year, it.monthValue) } ?: this
    is Period.Quarter -> if (quarter == 4) Period.Quarter(year + 1, 1) else Period.Quarter(year, quarter + 1)
    is Period.Year -> Period.Year(year + 1)
    is Period.Range, Period.All -> this
}

/** Шаг графика подбирается по длине периода: месяц — дни, квартал — недели, год — месяцы. */
fun Period.step(): ChartStep = when (this) {
    is Period.Month -> ChartStep.DAY
    is Period.Quarter -> ChartStep.WEEK
    is Period.Year -> ChartStep.MONTH
    is Period.Range -> {
        val first = firstDay
        val last = lastDay
        val days = if (first != null && last != null) ChronoUnit.DAYS.between(first, last) + 1 else 0L
        when {
            days <= 45 -> ChartStep.DAY
            days <= 731 -> ChartStep.WEEK
            else -> ChartStep.MONTH
        }
    }
    Period.All -> ChartStep.MONTH
}

/** Начало отрезка графика, в который попадает дата: тот же день, понедельник или первый день месяца. */
internal fun LocalDate.bucketStart(step: ChartStep): LocalDate = when (step) {
    ChartStep.DAY -> this
    ChartStep.WEEK -> with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    ChartStep.MONTH -> withDayOfMonth(1)
}
