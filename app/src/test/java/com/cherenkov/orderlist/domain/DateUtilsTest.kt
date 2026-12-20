package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class DateUtilsTest {

    private val moscow: ZoneId = ZoneId.of("Europe/Moscow")

    @Test
    fun `fromLocalDate и toLocalDate обратимы`() {
        val date = LocalDate.of(2026, 10, 9)
        val millis = DateUtils.fromLocalDate(date)
        assertEquals(date, DateUtils.toLocalDate(millis))
    }

    @Test
    fun `fromLocalDate даёт полночь UTC`() {
        val millis = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9))
        assertEquals(0, millis % (24 * 60 * 60 * 1000L))
    }

    @Test
    fun `normalizeToStartOfDay отбрасывает время и идемпотентна`() {
        val middleOfDay = LocalDateTime.of(2026, 10, 9, 17, 42, 13)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        val normalized = DateUtils.normalizeToStartOfDay(middleOfDay)
        assertEquals(DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9)), normalized)
        assertEquals(normalized, DateUtils.normalizeToStartOfDay(normalized))
    }

    @Test
    fun `formatDate выдаёт формат dd_MM_yyyy`() {
        assertEquals("09.10.2026", DateUtils.formatDate(DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9))))
        assertEquals("01.01.2000", DateUtils.formatDate(DateUtils.fromLocalDate(LocalDate.of(2000, 1, 1))))
    }

    @Test
    fun `formatDateTime показывает местное время, а не UTC`() {
        // 09.10.2026 21:30 UTC — это 10.10.2026 00:30 в Москве.
        val instant = LocalDateTime.of(2026, 10, 9, 21, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals("10.10.2026 00:30", DateUtils.formatDateTime(instant, moscow))
        assertEquals("09.10.2026 21:30", DateUtils.formatDateTime(instant, ZoneOffset.UTC))
    }

    @Test
    fun `серийные номера Excel совпадают с эталонными значениями`() {
        // Эталоны взяты из Excel: 01.01.1970 = 25569, 01.01.2000 = 36526,
        // 01.03.1900 = 61 (сдвиг из-за несуществующего 29.02.1900 уже учтён).
        assertEquals(25569.0, DateUtils.toExcelDateSerial(DateUtils.fromLocalDate(LocalDate.of(1970, 1, 1))), 0.0)
        assertEquals(36526.0, DateUtils.toExcelDateSerial(DateUtils.fromLocalDate(LocalDate.of(2000, 1, 1))), 0.0)
        assertEquals(61.0, DateUtils.toExcelDateSerial(DateUtils.fromLocalDate(LocalDate.of(1900, 3, 1))), 0.0)
    }

    @Test
    fun `серийный номер даты-времени содержит дробную часть суток`() {
        val noonUtc = LocalDateTime.of(1970, 1, 1, 12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(25569.5, DateUtils.toExcelDateTimeSerial(noonUtc, ZoneOffset.UTC), 1e-9)
    }

    @Test
    fun `серийный номер даты-времени считается в местном часовом поясе`() {
        // 09.10.2026 21:30 UTC = 10.10.2026 00:30 MSK: в Москве это уже следующий день.
        val instant = LocalDateTime.of(2026, 10, 9, 21, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        val moscowSerial = DateUtils.toExcelDateTimeSerial(instant, moscow)
        val utcSerial = DateUtils.toExcelDateTimeSerial(instant, ZoneOffset.UTC)

        val expectedMoscowDay = DateUtils.toExcelDateSerial(DateUtils.fromLocalDate(LocalDate.of(2026, 10, 10)))
        val expectedUtcDay = DateUtils.toExcelDateSerial(DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9)))

        assertEquals(expectedMoscowDay + 30.0 / 1440.0, moscowSerial, 1e-9)
        assertEquals(expectedUtcDay + (21 * 60 + 30) / 1440.0, utcSerial, 1e-9)
    }

    @Test
    fun `todayUtcMillis возвращает локальный календарный день`() {
        val today = DateUtils.todayUtcMillis(moscow)
        assertEquals(LocalDate.now(moscow), DateUtils.toLocalDate(today))
    }
}
