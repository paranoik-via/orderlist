package com.cherenkov.orderlist.domain.statistics

import com.cherenkov.orderlist.domain.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodTest {

    private fun utc(year: Int, month: Int, day: Int): Long = DateUtils.fromLocalDate(LocalDate.of(year, month, day))

    private fun date(year: Int, month: Int, day: Int): LocalDate = LocalDate.of(year, month, day)

    // --- Границы ---

    @Test
    fun `месяц - с первого до последнего дня`() {
        assertEquals(date(2026, 12, 1), Period.Month(2026, 12).firstDay)
        assertEquals(date(2026, 12, 31), Period.Month(2026, 12).lastDay)
        assertEquals(utc(2026, 12, 1), Period.Month(2026, 12).startUtc)
        assertEquals(utc(2026, 12, 31), Period.Month(2026, 12).endUtc)
        // Февраль обычного и високосного года.
        assertEquals(date(2027, 2, 28), Period.Month(2027, 2).lastDay)
        assertEquals(date(2028, 2, 29), Period.Month(2028, 2).lastDay)
    }

    @Test
    fun `квартал - три месяца`() {
        assertEquals(date(2026, 10, 1), Period.Quarter(2026, 4).firstDay)
        assertEquals(date(2026, 12, 31), Period.Quarter(2026, 4).lastDay)
        assertEquals(date(2026, 4, 1), Period.Quarter(2026, 2).firstDay)
        assertEquals(date(2026, 6, 30), Period.Quarter(2026, 2).lastDay)
    }

    @Test
    fun `год - с 1 января по 31 декабря`() {
        assertEquals(date(2026, 1, 1), Period.Year(2026).firstDay)
        assertEquals(date(2026, 12, 31), Period.Year(2026).lastDay)
    }

    @Test
    fun `произвольный диапазон включает обе даты`() {
        val range = Period.Range(utc(2026, 12, 1), utc(2026, 12, 10))
        assertEquals(date(2026, 12, 1), range.firstDay)
        assertEquals(date(2026, 12, 10), range.lastDay)
    }

    @Test
    fun `перепутанные местами даты диапазона понимаются`() {
        val reversed = Period.Range(utc(2026, 12, 10), utc(2026, 12, 1))
        assertEquals(date(2026, 12, 1), reversed.firstDay)
        assertEquals(date(2026, 12, 10), reversed.lastDay)
    }

    @Test
    fun `всё время не имеет границ`() {
        assertNull(Period.All.firstDay)
        assertNull(Period.All.lastDay)
        assertNull(Period.All.startUtc)
        assertNull(Period.All.endUtc)
    }

    // --- Попадание ---

    @Test
    fun `даты на границах периода входят, соседние - нет`() {
        val december = Period.Month(2026, 12)
        assertTrue(december.contains(utc(2026, 12, 1)))
        assertTrue(december.contains(utc(2026, 12, 31)))
        assertFalse(december.contains(utc(2026, 11, 30)))
        assertFalse(december.contains(utc(2027, 1, 1)))
    }

    @Test
    fun `всё время содержит любую дату`() {
        // Это период по умолчанию в экспорте: без такого правила файл выходил бы пустым.
        assertTrue(Period.All.contains(utc(2000, 1, 1)))
        assertTrue(Period.All.contains(utc(2100, 12, 31)))
    }

    @Test
    fun `дата без значения не попадает ни в один период`() {
        assertFalse(Period.Month(2026, 12).contains(null))
        assertFalse(Period.Range(utc(2026, 12, 1), utc(2026, 12, 10)).contains(null))
        assertFalse(Period.All.contains(null))
    }

    @Test
    fun `диапазон содержит только свои дни`() {
        val range = Period.Range(utc(2026, 12, 1), utc(2026, 12, 10))
        assertTrue(range.contains(utc(2026, 12, 5)))
        assertFalse(range.contains(utc(2026, 11, 30)))
        assertFalse(range.contains(utc(2026, 12, 11)))
    }

    // --- Соседние периоды ---

    @Test
    fun `соседние месяцы переходят через год`() {
        assertEquals(Period.Month(2026, 11), Period.Month(2026, 12).previous())
        assertEquals(Period.Month(2027, 1), Period.Month(2026, 12).next())
        assertEquals(Period.Month(2026, 12), Period.Month(2027, 1).previous())
    }

    @Test
    fun `соседние кварталы переходят через год`() {
        assertEquals(Period.Quarter(2026, 3), Period.Quarter(2026, 4).previous())
        assertEquals(Period.Quarter(2026, 4), Period.Quarter(2027, 1).previous())
        assertEquals(Period.Quarter(2027, 1), Period.Quarter(2026, 4).next())
        assertEquals(Period.Quarter(2026, 2), Period.Quarter(2026, 1).next())
    }

    @Test
    fun `соседние годы`() {
        assertEquals(Period.Year(2025), Period.Year(2026).previous())
        assertEquals(Period.Year(2027), Period.Year(2026).next())
    }

    @Test
    fun `у диапазона и всё время соседних нет`() {
        val range = Period.Range(utc(2026, 12, 1), utc(2026, 12, 10))
        assertSame(range, range.previous())
        assertSame(range, range.next())
        assertSame(Period.All, Period.All.previous())
        assertSame(Period.All, Period.All.next())
    }

    // --- Текущие периоды ---

    @Test
    fun `текущие периоды определяются по сегодняшней дате`() {
        val december = LocalDate.of(2026, 12, 20)
        assertEquals(Period.Month(2026, 12), Period.currentMonth(december))
        assertEquals(Period.Quarter(2026, 4), Period.currentQuarter(december))
        assertEquals(Period.Year(2026), Period.currentYear(december))
        assertEquals(Period.Quarter(2026, 1), Period.currentQuarter(LocalDate.of(2026, 1, 15)))
        assertEquals(Period.Quarter(2026, 2), Period.currentQuarter(LocalDate.of(2026, 6, 1)))
        assertEquals(Period.Quarter(2026, 3), Period.currentQuarter(LocalDate.of(2026, 9, 30)))
    }

    // --- Шаг графика ---

    @Test
    fun `шаг графика - месяц по дням, квартал по неделям, год по месяцам`() {
        assertEquals(ChartStep.DAY, Period.Month(2026, 12).step())
        assertEquals(ChartStep.WEEK, Period.Quarter(2026, 4).step())
        assertEquals(ChartStep.MONTH, Period.Year(2026).step())
    }

    @Test
    fun `шаг произвольного диапазона зависит от его длины`() {
        val newYear = utc(2026, 1, 1)
        assertEquals(ChartStep.DAY, Period.Range(newYear, utc(2026, 2, 14)).step()) // 45 дней
        assertEquals(ChartStep.WEEK, Period.Range(newYear, utc(2026, 2, 15)).step()) // 46 дней
        assertEquals(ChartStep.WEEK, Period.Range(newYear, utc(2028, 1, 1)).step()) // 731 день
        assertEquals(ChartStep.MONTH, Period.Range(newYear, utc(2028, 1, 2)).step()) // 732 дня
    }

    @Test
    fun `шаг диапазона не зависит от того, в каком порядке заданы даты`() {
        assertEquals(ChartStep.DAY, Period.Range(utc(2026, 2, 14), utc(2026, 1, 1)).step())
    }

    @Test
    fun `у всё времени шаг - месяц`() {
        assertEquals(ChartStep.MONTH, Period.All.step())
    }

    // --- Начало колонки графика ---

    @Test
    fun `колонка недели начинается с понедельника`() {
        // 1 октября 2026 - четверг; понедельник той же недели - 28 сентября.
        assertEquals(LocalDate.of(2026, 9, 28), LocalDate.of(2026, 10, 1).bucketStart(ChartStep.WEEK))
        assertEquals(LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 5).bucketStart(ChartStep.WEEK)) // понедельник
        assertEquals(LocalDate.of(2026, 9, 28), LocalDate.of(2026, 10, 4).bucketStart(ChartStep.WEEK)) // воскресенье
    }

    @Test
    fun `колонка месяца начинается с первого числа`() {
        assertEquals(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 20).bucketStart(ChartStep.MONTH))
    }

    @Test
    fun `колонка дня не сдвигается`() {
        assertEquals(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 20).bucketStart(ChartStep.DAY))
    }
}
