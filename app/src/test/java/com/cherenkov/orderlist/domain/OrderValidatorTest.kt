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

    private fun input(
        date: Long = now,
        name: String = "Иванов Иван Иванович",
        phone: String = "+7 (999) 123-45-67",
        product: String = "Шкаф-купе 2200x1800, цвет «венге»",
        amount: String = "15000",
        note: String = "",
    ) = OrderInput(date, name, phone, product, amount, note)

    @Test
    fun `корректный заказ проходит валидацию`() {
        val result = OrderValidator.validate(input(), now)
        assertTrue(result.isValid)
        assertNull(result.nameError)
        assertNull(result.phoneError)
        assertNull(result.productError)
        assertNull(result.amountError)
        assertNull(result.noteError)
        assertNull(result.dateError)
    }

    @Test
    fun `пустая сумма и пустое примечание допустимы`() {
        val result = OrderValidator.validate(input(amount = "", note = ""), now)
        assertTrue(result.isValid)
    }

    // --- ФИО ---

    @Test
    fun `пустое ФИО отклоняется`() {
        assertEquals(
            ValidationError.NAME_EMPTY,
            OrderValidator.validate(input(name = ""), now).nameError,
        )
    }

    @Test
    fun `ФИО из одних пробелов отклоняется`() {
        assertEquals(
            ValidationError.NAME_EMPTY,
            OrderValidator.validate(input(name = "   \n\t "), now).nameError,
        )
    }

    @Test
    fun `слишком длинное ФИО отклоняется, граница допустима`() {
        val maxLength = "а".repeat(OrderValidator.MAX_NAME_LENGTH)
        assertNull(OrderValidator.validate(input(name = maxLength), now).nameError)
        assertEquals(
            ValidationError.NAME_TOO_LONG,
            OrderValidator.validate(input(name = maxLength + "а"), now).nameError,
        )
    }

    // --- Телефон ---

    @Test
    fun `пустой телефон отклоняется`() {
        assertEquals(
            ValidationError.PHONE_EMPTY,
            OrderValidator.validate(input(phone = "  "), now).phoneError,
        )
    }

    @Test
    fun `телефон с буквами отклоняется`() {
        assertEquals(
            ValidationError.PHONE_BAD_CHARS,
            OrderValidator.validate(input(phone = "позвони мне"), now).phoneError,
        )
    }

    @Test
    fun `телефон короче пяти цифр отклоняется`() {
        assertEquals(
            ValidationError.PHONE_TOO_FEW_DIGITS,
            OrderValidator.validate(input(phone = "1234"), now).phoneError,
        )
        assertNull(OrderValidator.validate(input(phone = "12345"), now).phoneError)
    }

    @Test
    fun `слишком длинный телефон отклоняется`() {
        assertEquals(
            ValidationError.PHONE_TOO_LONG,
            OrderValidator.validate(input(phone = "1".repeat(OrderValidator.MAX_PHONE_LENGTH + 1)), now).phoneError,
        )
    }

    @Test
    fun `телефон в разных привычных форматах принимается`() {
        listOf("89991234567", "+7 999 123 45 67", "+7(999)123-45-67", "8-999-123-45-67")
            .forEach { phone ->
                assertNull(
                    "Телефон $phone должен проходить валидацию",
                    OrderValidator.validate(input(phone = phone), now).phoneError,
                )
            }
    }

    // --- Товар ---

    @Test
    fun `пустое описание товара отклоняется`() {
        assertEquals(
            ValidationError.PRODUCT_EMPTY,
            OrderValidator.validate(input(product = ""), now).productError,
        )
    }

    @Test
    fun `слишком длинное описание товара отклоняется`() {
        val tooLong = "т".repeat(OrderValidator.MAX_PRODUCT_LENGTH + 1)
        assertEquals(
            ValidationError.PRODUCT_TOO_LONG,
            OrderValidator.validate(input(product = tooLong), now).productError,
        )
    }

    // --- Сумма ---

    @Test
    fun `сумма принимается и с точкой, и с запятой`() {
        assertEquals(AmountParseResult.Value(1234.56), OrderValidator.parseAmount("1234.56"))
        assertEquals(AmountParseResult.Value(1234.56), OrderValidator.parseAmount("1234,56"))
    }

    @Test
    fun `пробелы-разделители разрядов игнорируются`() {
        assertEquals(AmountParseResult.Value(1234567.0), OrderValidator.parseAmount("1 234 567"))
        assertEquals(AmountParseResult.Value(1234567.0), OrderValidator.parseAmount("1 234 567"))
    }

    @Test
    fun `пустая сумма отличается от некорректной`() {
        assertEquals(AmountParseResult.Empty, OrderValidator.parseAmount(""))
        assertEquals(AmountParseResult.Empty, OrderValidator.parseAmount("   "))
        assertEquals(AmountParseResult.Invalid, OrderValidator.parseAmount("много"))
        assertEquals(AmountParseResult.Invalid, OrderValidator.parseAmount("12..3"))
    }

    @Test
    fun `нечисловая сумма отклоняется`() {
        assertEquals(
            ValidationError.AMOUNT_INVALID,
            OrderValidator.validate(input(amount = "дорого"), now).amountError,
        )
    }

    @Test
    fun `отрицательная сумма отклоняется`() {
        assertEquals(
            ValidationError.AMOUNT_NEGATIVE,
            OrderValidator.validate(input(amount = "-100"), now).amountError,
        )
    }

    @Test
    fun `слишком большая сумма отклоняется, граница допустима`() {
        assertNull(OrderValidator.validate(input(amount = "1000000000"), now).amountError)
        assertEquals(
            ValidationError.AMOUNT_TOO_BIG,
            OrderValidator.validate(input(amount = "1000000001"), now).amountError,
        )
    }

    @Test
    fun `округление суммы до копеек`() {
        assertEquals(1234.56, OrderValidator.roundAmount(1234.5600000000001), 0.0)
        assertEquals(1234.57, OrderValidator.roundAmount(1234.565), 0.0)
        assertEquals(100.0, OrderValidator.roundAmount(100.0), 0.0)
    }

    // --- Примечание ---

    @Test
    fun `слишком длинное примечание отклоняется`() {
        val tooLong = "п".repeat(OrderValidator.MAX_NOTE_LENGTH + 1)
        assertEquals(
            ValidationError.NOTE_TOO_LONG,
            OrderValidator.validate(input(note = tooLong), now).noteError,
        )
    }

    // --- Дата ---

    @Test
    fun `дата раньше 2000 года отклоняется`() {
        val date = DateUtils.fromLocalDate(LocalDate.of(1999, 12, 31))
        assertEquals(
            ValidationError.DATE_TOO_EARLY,
            OrderValidator.validate(input(date = date), now).dateError,
        )
    }

    @Test
    fun `граница 01_01_2000 допустима`() {
        val date = DateUtils.fromLocalDate(LocalDate.of(2000, 1, 1))
        assertNull(OrderValidator.validate(input(date = date), now).dateError)
    }

    @Test
    fun `дата дальше десяти лет вперёд отклоняется`() {
        val tooFar = DateUtils.fromLocalDate(LocalDate.of(2036, 10, 10))
        assertEquals(
            ValidationError.DATE_TOO_LATE,
            OrderValidator.validate(input(date = tooFar), now).dateError,
        )
        val exactlyTenYears = DateUtils.fromLocalDate(LocalDate.of(2036, 10, 9))
        assertNull(OrderValidator.validate(input(date = exactlyTenYears), now).dateError)
    }

    @Test
    fun `ошибки по разным полям накапливаются одновременно`() {
        val result = OrderValidator.validate(
            input(name = "", phone = "", product = "", amount = "abc"),
            now,
        )
        assertFalse(result.isValid)
        assertEquals(ValidationError.NAME_EMPTY, result.nameError)
        assertEquals(ValidationError.PHONE_EMPTY, result.phoneError)
        assertEquals(ValidationError.PRODUCT_EMPTY, result.productError)
        assertEquals(ValidationError.AMOUNT_INVALID, result.amountError)
    }
}
