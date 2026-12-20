package com.cherenkov.orderlist.excel

import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderItem
import com.cherenkov.orderlist.domain.OrderStatus
import com.cherenkov.orderlist.domain.statistics.Period
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class OrdersXlsxExporterTest {

    private val statusLabels = mapOf(
        OrderStatus.NEW to "Новый",
        OrderStatus.ASSEMBLED to "Собран",
        OrderStatus.AWAITING_DELIVERY to "Ожидает доставку",
        OrderStatus.DELIVERED to "Доставлен",
        OrderStatus.CANCELLED to "Отменён",
    )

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
        statusLabels = statusLabels,
    )

    private fun date(year: Int, month: Int, day: Int): Long = DateUtils.fromLocalDate(LocalDate.of(year, month, day))

    private val createdAt = LocalDateTime.of(2026, 10, 9, 12, 0)
        .toInstant(ZoneOffset.UTC)
        .toEpochMilli()

    /** Заказ со всеми полями: две позиции, одна — с многострочным названием. */
    private val fullOrder = Order(
        id = 1,
        orderDate = date(2026, 10, 9),
        deliveryDate = date(2026, 10, 20),
        customerName = "Иванов Иван Иванович",
        customerContact = "+7 (999) 123-45-67",
        status = OrderStatus.AWAITING_DELIVERY,
        note = "Доставка в субботу до 12:00",
        createdAt = createdAt,
        items = listOf(
            OrderItem(name = "Шкаф-купе 2200x1800,\nцвет «венге»", quantity = 2.0, price = 7500.25),
            OrderItem(name = "Полка", quantity = 1.5, price = 1000.0),
        ),
    )

    /** Минимальный заказ: без даты доставки, контакта и примечания. */
    private val minimalOrder = Order(
        id = 2,
        orderDate = date(2026, 10, 10),
        deliveryDate = null,
        customerName = "Петрова Анна",
        customerContact = null,
        status = OrderStatus.NEW,
        note = null,
        createdAt = createdAt,
        items = listOf(OrderItem(name = "Стол обеденный", quantity = 1.0, price = 12000.0)),
    )

    private fun export(orders: List<Order>) =
        XlsxArchive(OrdersXlsxExporter.toBytes(orders, labels))

    @Test
    fun `шапка содержит все десять колонок в заданном порядке`() {
        val archive = export(listOf(fullOrder))
        val header = archive.cellsOf(archive.sheetRows().first())
        assertEquals("№", header.getValue("A1").inlineText())
        assertEquals("Дата заказа", header.getValue("B1").inlineText())
        assertEquals("Дата доставки", header.getValue("C1").inlineText())
        assertEquals("Заказчик", header.getValue("D1").inlineText())
        assertEquals("Контакт", header.getValue("E1").inlineText())
        assertEquals("Состав", header.getValue("F1").inlineText())
        assertEquals("Сумма", header.getValue("G1").inlineText())
        assertEquals("Статус", header.getValue("H1").inlineText())
        assertEquals("Примечание", header.getValue("I1").inlineText())
        assertEquals("Создано", header.getValue("J1").inlineText())
        assertEquals(10, header.keys.size)
    }

    @Test
    fun `каждому заказу соответствует одна строка`() {
        val archive = export(listOf(fullOrder, minimalOrder))
        assertEquals(3, archive.sheetRows().size)
    }

    @Test
    fun `порядок заказов в файле сохраняется`() {
        val archive = export(listOf(minimalOrder, fullOrder))
        val rows = archive.sheetRows()
        assertEquals("Петрова Анна", archive.cellsOf(rows[1]).getValue("D2").inlineText())
        assertEquals("Иванов Иван Иванович", archive.cellsOf(rows[2]).getValue("D3").inlineText())
    }

    @Test
    fun `нумерация строк начинается с единицы`() {
        val archive = export(listOf(fullOrder, minimalOrder))
        val rows = archive.sheetRows()
        assertEquals(1.0, archive.cellsOf(rows[1]).getValue("A2").numericValue(), 0.0)
        assertEquals(2.0, archive.cellsOf(rows[2]).getValue("A3").numericValue(), 0.0)
    }

    @Test
    fun `дата заказа - числовая ячейка с форматом даты`() {
        val archive = export(listOf(fullOrder))
        val cell = archive.cellsOf(archive.sheetRows()[1]).getValue("B2")
        assertEquals("2", cell.styleIndex())
        assertEquals(DateUtils.toExcelDateSerial(fullOrder.orderDate), cell.numericValue(), 1e-9)
    }

    @Test
    fun `дата доставки - формат даты, а без неё пустая ячейка`() {
        val archive = export(listOf(fullOrder, minimalOrder))
        val rows = archive.sheetRows()
        val filled = archive.cellsOf(rows[1]).getValue("C2")
        assertEquals("2", filled.styleIndex())
        assertEquals(DateUtils.toExcelDateSerial(date(2026, 10, 20)), filled.numericValue(), 1e-9)

        val empty = archive.cellsOf(rows[2]).getValue("C3")
        assertFalse(empty.hasValue())
    }

    @Test
    fun `состав - по строке на позицию, количество через умножение`() {
        val archive = export(listOf(fullOrder))
        val cell = archive.cellsOf(archive.sheetRows()[1]).getValue("F2")
        assertEquals(
            "2 × Шкаф-купе 2200x1800,\nцвет «венге»\n1,5 × Полка",
            cell.inlineText(),
        )
    }

    @Test
    fun `сумма - числовая ячейка с денежным форматом`() {
        val archive = export(listOf(fullOrder))
        val cell = archive.cellsOf(archive.sheetRows()[1]).getValue("G2")
        assertEquals("3", cell.styleIndex())
        assertEquals(16_500.5, cell.numericValue(), 1e-9)
    }

    @Test
    fun `статус - название из подписей`() {
        OrderStatus.entries.forEach { status ->
            val archive = export(listOf(fullOrder.copy(status = status)))
            assertEquals(
                "Статус $status",
                statusLabels.getValue(status),
                archive.cellsOf(archive.sheetRows()[1]).getValue("H2").inlineText(),
            )
        }
    }

    @Test
    fun `контакт и примечание без значения дают пустые ячейки`() {
        val archive = export(listOf(minimalOrder))
        val cells = archive.cellsOf(archive.sheetRows()[1])
        assertFalse(cells.getValue("E2").hasValue())
        assertFalse(cells.getValue("I2").hasValue())
    }

    @Test
    fun `колонка создано использует формат даты-времени`() {
        val archive = export(listOf(fullOrder))
        assertEquals("4", archive.cellsOf(archive.sheetRows()[1]).getValue("J2").styleIndex())
    }

    @Test
    fun `кириллица и кавычки переживают экспорт`() {
        val archive = export(listOf(fullOrder))
        val cells = archive.cellsOf(archive.sheetRows()[1])
        assertEquals("Иванов Иван Иванович", cells.getValue("D2").inlineText())
        assertEquals("+7 (999) 123-45-67", cells.getValue("E2").inlineText())
        assertTrue(cells.getValue("F2").inlineText().contains("«венге»"))
        assertEquals("Доставка в субботу до 12:00", cells.getValue("I2").inlineText())
    }

    @Test
    fun `экспорт пустого списка даёт валидный файл с одной шапкой`() {
        val archive = export(emptyList())
        XlsxArchive.REQUIRED_PARTS.forEach { archive.parse(it) }
        assertEquals(1, archive.sheetRows().size)
    }

    @Test
    fun `экспорт большого списка не ломает структуру файла`() {
        val orders = (1..500).map { index ->
            fullOrder.copy(id = index.toLong(), customerName = "Заказчик №$index")
        }
        val archive = export(orders)
        archive.parse(XlsxArchive.SHEET_PART)
        assertEquals(501, archive.sheetRows().size)
        assertEquals(
            500.0,
            archive.cellsOf(archive.sheetRows()[500]).getValue("A501").numericValue(),
            0.0,
        )
    }

    @Test
    fun `имя листа берётся из подписей`() {
        assertTrue(export(listOf(fullOrder))["xl/workbook.xml"].contains("""name="Заказы""""))
    }

    // --- Отбор заказов за период ---

    private val novemberOrder = fullOrder.copy(id = 10, orderDate = date(2026, 11, 9))

    private val decemberOrder = fullOrder.copy(id = 11, orderDate = date(2026, 12, 9))

    private val cancelledDecemberOrder = minimalOrder.copy(id = 12, orderDate = date(2026, 12, 10), status = OrderStatus.CANCELLED)

    private val orders = listOf(novemberOrder, decemberOrder, cancelledDecemberOrder)

    @Test
    fun `для файла отбираются заказы периода по дате заказа, включая отменённые`() {
        val selected = OrdersXlsxExporter.inPeriod(orders, Period.Month(2026, 12))

        assertEquals(listOf(decemberOrder, cancelledDecemberOrder), selected)
    }

    @Test
    fun `порядок заказов при отборе сохраняется`() {
        val selected = OrdersXlsxExporter.inPeriod(orders.reversed(), Period.Month(2026, 12))

        assertEquals(listOf(cancelledDecemberOrder, decemberOrder), selected)
    }

    @Test
    fun `всё время отбирает все заказы`() {
        // Это период по умолчанию: раньше «Всё время» не содержало ни одной даты, и файл выходил пустым.
        assertEquals(orders, OrdersXlsxExporter.inPeriod(orders, Period.All))
    }

    @Test
    fun `в пустом периоде нет заказов`() {
        assertTrue(OrdersXlsxExporter.inPeriod(orders, Period.Month(2020, 1)).isEmpty())
    }
}
