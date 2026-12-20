package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OrderValidatorTest {

    /** Фиксированное «сейчас»: 09.10.2026. Тесты не зависят от системных часов. */
    private val now = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9))

    private fun line(
        name: String = "Шкаф-купе 2200x1800, цвет «венге»",
        quantity: String = "1",
        price: String = "15000",
    ) = OrderLineInput(name = name, quantityRaw = quantity, priceRaw = price)

    private fun input(
        date: Long = now,
        deliveryDate: Long? = null,
        name: String = "Иванов Иван Иванович",
        contact: String = "+7 (999) 123-45-67",
        lines: List<OrderLineInput> = listOf(line()),
        note: String = "",
    ) = OrderInput(date, deliveryDate, name, contact, lines, note)

    @Test
    fun `корректный заказ проходит валидацию`() {
        val result = OrderValidator.validate(input(), now)
        assertTrue(result.isValid)
        assertNull(result.orderDateError)
        assertNull(result.deliveryDateError)
        assertNull(result.nameError)
        assertNull(result.contactError)
        assertNull(result.itemsError)
        assertNull(result.noteError)
        assertEquals(1, result.lines.size)
        assertNull(result.lines[0].nameError)
        assertNull(result.lines[0].quantityError)
        assertNull(result.lines[0].priceError)
    }

    @Test
    fun `заказчик без контакта, даты доставки и примечания допустим`() {
        // Человек может заказать в первый раз и оставить только имя.
        val result = OrderValidator.validate(input(deliveryDate = null, contact = "", note = ""), now)
        assertTrue(result.isValid)
    }

    @Test
    fun `количество и цена с запятой проходят валидацию`() {
        val result = OrderValidator.validate(input(lines = listOf(line(quantity = "1,5", price = "12 000,50"))), now)
        assertTrue(result.isValid)
    }

    // --- Дата заказа ---

    @Test
    fun `дата раньше 2000 года отклоняется`() {
        val date = DateUtils.fromLocalDate(LocalDate.of(1999, 12, 31))
        assertEquals(ValidationError.DATE_TOO_EARLY, OrderValidator.validate(input(date = date), now).orderDateError)
    }

    @Test
    fun `граница 01_01_2000 допустима`() {
        val date = DateUtils.fromLocalDate(LocalDate.of(2000, 1, 1))
        assertNull(OrderValidator.validate(input(date = date), now).orderDateError)
    }

    @Test
    fun `дата дальше десяти лет вперёд отклоняется`() {
        val tooFar = DateUtils.fromLocalDate(LocalDate.of(2036, 10, 10))
        assertEquals(ValidationError.DATE_TOO_LATE, OrderValidator.validate(input(date = tooFar), now).orderDateError)
        val exactlyTenYears = DateUtils.fromLocalDate(LocalDate.of(2036, 10, 9))
        assertNull(OrderValidator.validate(input(date = exactlyTenYears), now).orderDateError)
    }

    // --- Дата доставки ---

    @Test
    fun `дата доставки проверяется теми же правилами, что и дата заказа`() {
        val tooEarly = DateUtils.fromLocalDate(LocalDate.of(1999, 12, 31))
        val tooFar = DateUtils.fromLocalDate(LocalDate.of(2036, 10, 10))
        assertEquals(
            ValidationError.DATE_TOO_EARLY,
            OrderValidator.validate(input(deliveryDate = tooEarly), now).deliveryDateError,
        )
        assertEquals(
            ValidationError.DATE_TOO_LATE,
            OrderValidator.validate(input(deliveryDate = tooFar), now).deliveryDateError,
        )
        assertNull(
            OrderValidator.validate(input(deliveryDate = DateUtils.fromLocalDate(LocalDate.of(2036, 10, 9))), now)
                .deliveryDateError,
        )
    }

    @Test
    fun `дата доставки раньше даты заказа допустима`() {
        // Заказ внесён задним числом: доставка уже состоялась.
        val yesterday = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 8))
        assertTrue(OrderValidator.validate(input(deliveryDate = yesterday), now).isValid)
    }

    // --- Кто заказал ---

    @Test
    fun `пустое имя отклоняется`() {
        assertEquals(ValidationError.NAME_EMPTY, OrderValidator.validate(input(name = ""), now).nameError)
        assertEquals(ValidationError.NAME_EMPTY, OrderValidator.validate(input(name = "   \n\t "), now).nameError)
    }

    @Test
    fun `слишком длинное имя отклоняется, граница допустима`() {
        val maxLength = "а".repeat(OrderValidator.MAX_NAME_LENGTH)
        assertNull(OrderValidator.validate(input(name = maxLength), now).nameError)
        assertEquals(
            ValidationError.NAME_TOO_LONG,
            OrderValidator.validate(input(name = maxLength + "а"), now).nameError,
        )
    }

    @Test
    fun `контакт не обязателен и может быть чем угодно`() {
        // Это может быть телефон, ник или ссылка — формата нет.
        listOf("", "   ", "позвони мне", "t.me/ivanov", "89991234567").forEach { contact ->
            assertNull("Контакт '$contact'", OrderValidator.validate(input(contact = contact), now).contactError)
        }
    }

    @Test
    fun `слишком длинный контакт отклоняется, граница допустима`() {
        val maxLength = "0".repeat(OrderValidator.MAX_CONTACT_LENGTH)
        assertNull(OrderValidator.validate(input(contact = maxLength), now).contactError)
        assertEquals(
            ValidationError.CONTACT_TOO_LONG,
            OrderValidator.validate(input(contact = maxLength + "0"), now).contactError,
        )
    }

    // --- Позиции ---

    @Test
    fun `заказ без позиций отклоняется`() {
        val result = OrderValidator.validate(input(lines = emptyList()), now)
        assertEquals(ValidationError.ITEMS_EMPTY, result.itemsError)
        assertFalse(result.isValid)
        assertTrue(result.lines.isEmpty())
    }

    @Test
    fun `пустое название позиции отклоняется`() {
        val result = OrderValidator.validate(input(lines = listOf(line(name = "  "))), now)
        assertEquals(ValidationError.ITEM_NAME_EMPTY, result.lines[0].nameError)
        assertFalse(result.isValid)
    }

    @Test
    fun `слишком длинное название позиции отклоняется, граница допустима`() {
        val maxLength = "т".repeat(OrderValidator.MAX_ITEM_NAME_LENGTH)
        assertNull(OrderValidator.validate(input(lines = listOf(line(name = maxLength))), now).lines[0].nameError)
        assertEquals(
            ValidationError.ITEM_NAME_TOO_LONG,
            OrderValidator.validate(input(lines = listOf(line(name = maxLength + "т"))), now).lines[0].nameError,
        )
    }

    @Test
    fun `количество обязательно`() {
        val result = OrderValidator.validate(input(lines = listOf(line(quantity = ""))), now)
        assertEquals(ValidationError.QUANTITY_EMPTY, result.lines[0].quantityError)
    }

    @Test
    fun `нечисловое количество отклоняется`() {
        val result = OrderValidator.validate(input(lines = listOf(line(quantity = "две штуки"))), now)
        assertEquals(ValidationError.QUANTITY_INVALID, result.lines[0].quantityError)
    }

    @Test
    fun `количество должно быть больше нуля`() {
        listOf("0", "-1", "0,0").forEach { quantity ->
            assertEquals(
                "Количество '$quantity'",
                ValidationError.QUANTITY_NOT_POSITIVE,
                OrderValidator.validate(input(lines = listOf(line(quantity = quantity))), now).lines[0].quantityError,
            )
        }
        assertNull(OrderValidator.validate(input(lines = listOf(line(quantity = "0,001"))), now).lines[0].quantityError)
    }

    @Test
    fun `слишком большое количество отклоняется, граница допустима`() {
        val max = OrderValidator.MAX_QUANTITY.toLong().toString()
        assertNull(OrderValidator.validate(input(lines = listOf(line(quantity = max))), now).lines[0].quantityError)
        assertEquals(
            ValidationError.QUANTITY_TOO_BIG,
            OrderValidator.validate(input(lines = listOf(line(quantity = "${max}1"))), now).lines[0].quantityError,
        )
    }

    @Test
    fun `цена позиции обязательна`() {
        // В отличие от цены товара в справочнике: заказ без цены не имеет смысла.
        val result = OrderValidator.validate(input(lines = listOf(line(price = "  "))), now)
        assertEquals(ValidationError.PRICE_EMPTY, result.lines[0].priceError)
    }

    @Test
    fun `цена может быть нулевой, но не отрицательной`() {
        assertNull(OrderValidator.validate(input(lines = listOf(line(price = "0"))), now).lines[0].priceError)
        assertEquals(
            ValidationError.AMOUNT_NEGATIVE,
            OrderValidator.validate(input(lines = listOf(line(price = "-100"))), now).lines[0].priceError,
        )
    }

    @Test
    fun `нечисловая цена отклоняется`() {
        assertEquals(
            ValidationError.AMOUNT_INVALID,
            OrderValidator.validate(input(lines = listOf(line(price = "дорого"))), now).lines[0].priceError,
        )
    }

    @Test
    fun `слишком большая цена отклоняется, граница допустима`() {
        assertNull(OrderValidator.validate(input(lines = listOf(line(price = "1000000000"))), now).lines[0].priceError)
        assertEquals(
            ValidationError.AMOUNT_TOO_BIG,
            OrderValidator.validate(input(lines = listOf(line(price = "1000000001"))), now).lines[0].priceError,
        )
    }

    @Test
    fun `validateAmount допускает пустое поле - цена товара в справочнике необязательна`() {
        assertNull(OrderValidator.validateAmount(""))
        assertEquals(ValidationError.AMOUNT_INVALID, OrderValidator.validateAmount("много"))
        assertEquals(ValidationError.AMOUNT_NEGATIVE, OrderValidator.validateAmount("-1"))
    }

    // --- Примечание ---

    @Test
    fun `слишком длинное примечание отклоняется, граница допустима`() {
        val maxLength = "п".repeat(OrderValidator.MAX_NOTE_LENGTH)
        assertNull(OrderValidator.validate(input(note = maxLength), now).noteError)
        assertEquals(
            ValidationError.NOTE_TOO_LONG,
            OrderValidator.validate(input(note = maxLength + "п"), now).noteError,
        )
    }

    // --- Несколько ошибок сразу ---

    @Test
    fun `ошибки по разным полям накапливаются одновременно`() {
        val result = OrderValidator.validate(
            input(name = "", lines = listOf(line(name = "", quantity = "0", price = "abc")), note = "п".repeat(2001)),
            now,
        )
        assertFalse(result.isValid)
        assertEquals(ValidationError.NAME_EMPTY, result.nameError)
        assertEquals(ValidationError.ITEM_NAME_EMPTY, result.lines[0].nameError)
        assertEquals(ValidationError.QUANTITY_NOT_POSITIVE, result.lines[0].quantityError)
        assertEquals(ValidationError.AMOUNT_INVALID, result.lines[0].priceError)
        assertEquals(ValidationError.NOTE_TOO_LONG, result.noteError)
    }

    @Test
    fun `результат по позициям соответствует вводу по количеству и порядку`() {
        val result = OrderValidator.validate(
            input(lines = listOf(line(quantity = "0"), line(), line(price = ""))),
            now,
        )
        assertEquals(3, result.lines.size)
        assertEquals(ValidationError.QUANTITY_NOT_POSITIVE, result.lines[0].quantityError)
        assertNull(result.lines[0].priceError)
        assertNull(result.lines[1].quantityError)
        assertNull(result.lines[1].priceError)
        assertNull(result.lines[2].quantityError)
        assertEquals(ValidationError.PRICE_EMPTY, result.lines[2].priceError)
        assertFalse(result.isValid)
    }

    // --- Разбор числа ---

    @Test
    fun `число принимается и с точкой, и с запятой`() {
        assertEquals(AmountParseResult.Value(1234.56), OrderValidator.parseAmount("1234.56"))
        assertEquals(AmountParseResult.Value(1234.56), OrderValidator.parseAmount("1234,56"))
    }

    @Test
    fun `пробелы-разделители разрядов игнорируются`() {
        assertEquals(AmountParseResult.Value(1234567.0), OrderValidator.parseAmount("1 234 567"))
        // Неразрывные пробелы вставляет экранная клавиатура.
        assertEquals(AmountParseResult.Value(1234567.0), OrderValidator.parseAmount("1\u00A0234\u00A0567"))
        assertEquals(AmountParseResult.Value(1234567.0), OrderValidator.parseAmount("1\u202F234\u202F567"))
        assertEquals(AmountParseResult.Value(1500.5), OrderValidator.parseAmount(" 1 500,5 "))
    }

    @Test
    fun `пустое число отличается от некорректного`() {
        assertEquals(AmountParseResult.Empty, OrderValidator.parseAmount(""))
        assertEquals(AmountParseResult.Empty, OrderValidator.parseAmount("   "))
        assertEquals(AmountParseResult.Invalid, OrderValidator.parseAmount("много"))
        assertEquals(AmountParseResult.Invalid, OrderValidator.parseAmount("12..3"))
    }

    @Test
    fun `округление суммы до копеек`() {
        assertEquals(1234.56, OrderValidator.roundAmount(1234.5600000000001), 0.0)
        assertEquals(1234.57, OrderValidator.roundAmount(1234.565), 0.0)
        assertEquals(100.0, OrderValidator.roundAmount(100.0), 0.0)
    }

    // --- Превращение ввода в заказ ---

    @Test
    fun `toOrder приводит поля к сохраняемому виду`() {
        val order = input(
            name = "  Иванов Иван  ",
            contact = "   ",
            lines = listOf(line(name = "  Шкаф-купе  ", quantity = " 2 ", price = "15 000,5 ")),
            note = "  ",
        ).toOrder(id = 7, status = OrderStatus.NEW, createdAt = 123L)

        assertEquals(7L, order.id)
        assertEquals(now, order.orderDate)
        assertNull(order.deliveryDate)
        assertEquals("Иванов Иван", order.customerName)
        assertNull(order.customerContact)
        assertNull(order.note)
        assertEquals(OrderStatus.NEW, order.status)
        assertEquals(123L, order.createdAt)
        val item = order.items.single()
        assertEquals("Шкаф-купе", item.name)
        assertEquals(2.0, item.quantity, 0.0)
        assertEquals(15000.5, item.price, 0.0)
    }

    @Test
    fun `toOrder считает сумму по позициям`() {
        val order = input(
            lines = listOf(
                line(name = "Шкаф-купе", quantity = "2", price = "15000"),
                line(name = "Полка", quantity = "1,5", price = "1000,10"),
            ),
            note = "Доставка в субботу",
        ).toOrder(id = 0, status = OrderStatus.NEW, createdAt = 0L)

        assertEquals("+7 (999) 123-45-67", order.customerContact)
        assertEquals("Доставка в субботу", order.note)
        assertEquals(1500.15, order.items[1].sum, 1e-9)
        assertEquals(31_500.15, order.total, 0.0)
    }

    @Test
    fun `toOrder различает товар справочника и свой товар`() {
        val order = input(
            lines = listOf(
                OrderLineInput("Шкаф-купе", "1", "15000", productId = 12L),
                OrderLineInput("Тумба на заказ", "1", "5000"),
            ),
        ).toOrder(id = 0, status = OrderStatus.NEW, createdAt = 0L)

        assertEquals(12L, order.items[0].productId)
        assertNull(order.items[1].productId)
    }

    @Test
    fun `toOrder сохраняет дату доставки`() {
        val delivery = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 20))
        assertEquals(delivery, input(deliveryDate = delivery).toOrder(0, OrderStatus.NEW, 0).deliveryDate)
    }
}
