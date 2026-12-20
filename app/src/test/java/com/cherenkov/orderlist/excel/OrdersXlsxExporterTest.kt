package com.cherenkov.orderlist.excel

import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class OrdersXlsxExporterTest {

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

    private val createdAt = LocalDateTime.of(2026, 10, 9, 12, 0)
        .toInstant(ZoneOffset.UTC)
        .toEpochMilli()

    private val orderWithAmount = Order(
        id = 1,
        orderDate = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9)),
        customerName = "Иванов Иван Иванович",
        customerPhone = "+7 (999) 123-45-67",
        productInfo = "Шкаф-купе 2200x1800,\nцвет «венге»",
        amount = 15000.5,
        note = "Доставка в субботу до 12:00",
        createdAt = createdAt,
    )

    private val orderWithoutAmount = Order(
        id = 2,
        orderDate = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 10)),
        customerName = "Петрова Анна",
        customerPhone = "89991234567",
        productInfo = "Стол обеденный",
        amount = null,
        note = null,
        createdAt = createdAt,
    )

    private fun export(orders: List<Order>) =
        XlsxArchive(OrdersXlsxExporter.toBytes(orders, labels))

    @Test
    fun `шапка содержит все восемь колонок в заданном порядке`() {
        val archive = export(listOf(orderWithAmount))
        val header = archive.cellsOf(archive.sheetRows().first())
        assertEquals("№", header.getValue("A1").inlineText())
        assertEquals("Дата", header.getValue("B1").inlineText())
        assertEquals("ФИО", header.getValue("C1").inlineText())
        assertEquals("Телефон", header.getValue("D1").inlineText())
        assertEquals("Товар", header.getValue("E1").inlineText())
        assertEquals("Сумма", header.getValue("F1").inlineText())
        assertEquals("Примечание", header.getValue("G1").inlineText())
        assertEquals("Создано", header.getValue("H1").inlineText())
    }

    @Test
    fun `каждому заказу соответствует одна строка`() {
        val archive = export(listOf(orderWithAmount, orderWithoutAmount))
        assertEquals(3, archive.sheetRows().size)
    }

    @Test
    fun `порядок заказов в файле сохраняется`() {
        val archive = export(listOf(orderWithoutAmount, orderWithAmount))
        val rows = archive.sheetRows()
        assertEquals("Петрова Анна", archive.cellsOf(rows[1]).getValue("C2").inlineText())
        assertEquals("Иванов Иван Иванович", archive.cellsOf(rows[2]).getValue("C3").inlineText())
    }

    @Test
    fun `нумерация строк начинается с единицы`() {
        val archive = export(listOf(orderWithAmount, orderWithoutAmount))
        val rows = archive.sheetRows()
        assertEquals(1.0, archive.cellsOf(rows[1]).getValue("A2").numericValue(), 0.0)
        assertEquals(2.0, archive.cellsOf(rows[2]).getValue("A3").numericValue(), 0.0)
    }

    @Test
    fun `дата заказа — числовая ячейка с форматом даты`() {
        val archive = export(listOf(orderWithAmount))
        val cell = archive.cellsOf(archive.sheetRows()[1]).getValue("B2")
        assertEquals("2", cell.styleIndex())
        assertEquals(
            DateUtils.toExcelDateSerial(orderWithAmount.orderDate),
            cell.numericValue(),
            1e-9,
        )
    }

    @Test
    fun `сумма — числовая ячейка с денежным форматом`() {
        val archive = export(listOf(orderWithAmount))
        val cell = archive.cellsOf(archive.sheetRows()[1]).getValue("F2")
        assertEquals("3", cell.styleIndex())
        assertEquals(15000.5, cell.numericValue(), 1e-9)
    }

    @Test
    fun `незаполненная сумма даёт пустую ячейку`() {
        val archive = export(listOf(orderWithoutAmount))
        val cell = archive.cellsOf(archive.sheetRows()[1]).getValue("F2")
        assertFalse(cell.hasValue())
    }

    @Test
    fun `незаполненное примечание даёт пустую ячейку`() {
        val archive = export(listOf(orderWithoutAmount))
        assertFalse(archive.cellsOf(archive.sheetRows()[1]).getValue("G2").hasValue())
    }

    @Test
    fun `колонка создано использует формат даты-времени`() {
        val archive = export(listOf(orderWithAmount))
        assertEquals("4", archive.cellsOf(archive.sheetRows()[1]).getValue("H2").styleIndex())
    }

    @Test
    fun `многострочное описание товара сохраняется целиком`() {
        val archive = export(listOf(orderWithAmount))
        assertEquals(
            orderWithAmount.productInfo,
            archive.cellsOf(archive.sheetRows()[1]).getValue("E2").inlineText(),
        )
    }

    @Test
    fun `кириллица и кавычки переживают экспорт`() {
        val archive = export(listOf(orderWithAmount))
        val cells = archive.cellsOf(archive.sheetRows()[1])
        assertEquals("Иванов Иван Иванович", cells.getValue("C2").inlineText())
        assertTrue(cells.getValue("E2").inlineText().contains("«венге»"))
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
            orderWithAmount.copy(id = index.toLong(), customerName = "Заказчик №$index")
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
        assertTrue(export(listOf(orderWithAmount))["xl/workbook.xml"].contains("""name="Заказы""""))
    }
}
