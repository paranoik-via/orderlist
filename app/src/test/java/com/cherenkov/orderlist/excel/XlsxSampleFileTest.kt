package com.cherenkov.orderlist.excel

import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Пишет образец файла в `app/build/xlsx-sample/orders_sample.xlsx`.
 *
 * Нужен для проверки AC-3: получившийся файл открывается независимым читателем
 * OOXML (вне этой сборки), а не только собственным парсером проекта.
 */
class XlsxSampleFileTest {

    private val labels = ExportLabels(
        sheetName = "Заказы",
        number = "№",
        date = "Дата",
        customerName = "ФИО",
        customerPhone = "Телефон",
        productInfo = "Товар",
        amount = "Сумма",
        note = "Примечание",
        createdAt = "Создано",
    )

    private fun createdAt(day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2026, 10, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    private val orders = listOf(
        Order(
            id = 1,
            orderDate = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9)),
            customerName = "Иванов Иван Иванович",
            customerPhone = "+7 (999) 123-45-67",
            productInfo = "Шкаф-купе 2200x1800,\nцвет «венге», 3 двери",
            amount = 15000.5,
            note = "Доставка в субботу до 12:00",
            createdAt = createdAt(9, 12, 30),
        ),
        Order(
            id = 2,
            orderDate = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 10)),
            customerName = "Петрова Анна Сергеевна",
            customerPhone = "89991234567",
            productInfo = "Стол обеденный 120x80",
            amount = null,
            note = null,
            createdAt = createdAt(10, 9, 5),
        ),
        Order(
            id = 3,
            orderDate = DateUtils.fromLocalDate(LocalDate.of(2026, 1, 15)),
            customerName = "O'Brien & Sons <Ltd>",
            customerPhone = "+1 202 555-0143",
            productInfo = """Скидка 5 % & "спецусловия" 10 < 20""",
            amount = 1234.56,
            note = "Проверка экранирования XML",
            createdAt = createdAt(15, 23, 59),
        ),
    )

    @Test
    fun `образец файла записывается на диск`() {
        val directory = File("build/xlsx-sample").apply { mkdirs() }
        val file = File(directory, "orders_sample.xlsx")
        file.writeBytes(OrdersXlsxExporter.toBytes(orders, labels))

        assertTrue("Файл не создан", file.exists())
        assertTrue("Файл подозрительно мал: ${file.length()} байт", file.length() > 1000)
    }
}
