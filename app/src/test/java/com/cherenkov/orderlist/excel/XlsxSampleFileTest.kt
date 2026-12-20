package com.cherenkov.orderlist.excel

import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderItem
import com.cherenkov.orderlist.domain.OrderStatus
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
        orderDate = "Дата заказа",
        deliveryDate = "Дата доставки",
        customerName = "Заказчик",
        contact = "Контакт",
        items = "Состав",
        total = "Сумма",
        status = "Статус",
        note = "Примечание",
        createdAt = "Создано",
        statusLabels = mapOf(
            OrderStatus.NEW to "Новый",
            OrderStatus.ASSEMBLED to "Собран",
            OrderStatus.AWAITING_DELIVERY to "Ожидает доставку",
            OrderStatus.DELIVERED to "Доставлен",
            OrderStatus.CANCELLED to "Отменён",
        ),
    )

    private fun date(year: Int, month: Int, day: Int): Long = DateUtils.fromLocalDate(LocalDate.of(year, month, day))

    private fun createdAt(day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2026, 10, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    private val orders = listOf(
        Order(
            id = 1,
            orderDate = date(2026, 10, 9),
            deliveryDate = date(2026, 10, 20),
            customerName = "Иванов Иван Иванович",
            customerContact = "+7 (999) 123-45-67",
            status = OrderStatus.AWAITING_DELIVERY,
            note = "Доставка в субботу до 12:00",
            createdAt = createdAt(9, 12, 30),
            items = listOf(
                OrderItem(name = "Шкаф-купе 2200x1800,\nцвет «венге», 3 двери", quantity = 1.0, price = 15000.5),
                OrderItem(name = "Полка", quantity = 2.5, price = 1000.0),
            ),
        ),
        Order(
            id = 2,
            orderDate = date(2026, 10, 10),
            deliveryDate = null,
            customerName = "Петрова Анна Сергеевна",
            customerContact = null,
            status = OrderStatus.NEW,
            note = null,
            createdAt = createdAt(10, 9, 5),
            items = listOf(OrderItem(name = "Стол обеденный 120x80", quantity = 1.0, price = 12000.0)),
        ),
        Order(
            id = 3,
            orderDate = date(2026, 1, 15),
            deliveryDate = null,
            customerName = "O'Brien & Sons <Ltd>",
            customerContact = "+1 202 555-0143",
            status = OrderStatus.CANCELLED,
            note = "Проверка экранирования XML",
            createdAt = createdAt(15, 23, 59),
            items = listOf(OrderItem(name = """Скидка 5 % & "спецусловия" 10 < 20""", quantity = 1.0, price = 1234.56)),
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
