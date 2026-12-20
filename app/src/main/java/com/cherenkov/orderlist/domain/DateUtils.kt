package com.cherenkov.orderlist.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Работа с датами. Весь код — чистые функции на `java.time` (доступен с API 26),
 * без зависимостей от Android, поэтому покрывается обычными JVM unit-тестами.
 *
 * Календарная дата заказа хранится как полночь дня в UTC — то же представление,
 * что использует Material 3 DatePicker, поэтому значения совместимы напрямую.
 */
object DateUtils {

    /**
     * Число дней между началом отсчёта Excel (30.12.1899) и epoch (01.01.1970).
     * Смещение учитывает известную ошибку Excel, считающего 1900 год високосным,
     * и поэтому верно для всех дат начиная с 01.03.1900.
     */
    const val EXCEL_EPOCH_DAY_OFFSET: Long = 25569L

    private const val SECONDS_PER_DAY = 86_400.0

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

    /** Календарная дата из «UTC-полуночи». */
    fun toLocalDate(utcMillis: Long): LocalDate =
        Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()

    /** «UTC-полночь» для календарной даты. */
    fun fromLocalDate(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** Отбрасывает время, оставляя полночь того же календарного дня (в UTC). */
    fun normalizeToStartOfDay(utcMillis: Long): Long = fromLocalDate(toLocalDate(utcMillis))

    /**
     * Сегодняшняя дата в календаре пользователя, представленная как UTC-полночь.
     * Берётся именно локальный календарный день: в Москве в 01:00 9 октября
     * сегодняшний день — 9 октября, а не 8-е, как было бы при пересчёте через UTC.
     */
    fun todayUtcMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        fromLocalDate(LocalDate.now(zone))

    /** Дата в формате `dd.MM.yyyy`. */
    fun formatDate(utcMillis: Long): String = dateFormatter.format(toLocalDate(utcMillis))

    /** Дата и время в формате `dd.MM.yyyy HH:mm` в часовом поясе устройства. */
    fun formatDateTime(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        dateTimeFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    /**
     * Серийный номер Excel для календарной даты.
     * 01.01.1970 -> 25569, 01.01.2000 -> 36526.
     */
    fun toExcelDateSerial(utcMillis: Long): Double =
        (toLocalDate(utcMillis).toEpochDay() + EXCEL_EPOCH_DAY_OFFSET).toDouble()

    /**
     * Серийный номер Excel для момента времени: целая часть — день, дробная — время суток.
     * Пересчёт идёт через часовой пояс устройства, чтобы в файле было местное время,
     * а не UTC.
     */
    fun toExcelDateTimeSerial(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Double {
        val dateTime = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDateTime()
        val days = dateTime.toLocalDate().toEpochDay() + EXCEL_EPOCH_DAY_OFFSET
        return days + dateTime.toLocalTime().toSecondOfDay() / SECONDS_PER_DAY
    }
}
