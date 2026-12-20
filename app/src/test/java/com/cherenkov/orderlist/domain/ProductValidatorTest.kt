package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductValidatorTest {

    @Test
    fun `корректный товар проходит валидацию`() {
        val result = ProductValidator.validate("Шкаф-купе", "15000,50")
        assertTrue(result.isValid)
        assertNull(result.nameError)
        assertNull(result.priceError)
    }

    @Test
    fun `пустая цена допустима`() {
        val result = ProductValidator.validate("Шкаф-купе", "")
        assertTrue(result.isValid)
        assertNull(result.priceError)
    }

    // --- Название ---

    @Test
    fun `пустое название отклоняется`() {
        assertEquals(
            ProductValidationError.NAME_EMPTY,
            ProductValidator.validate("", "100").nameError,
        )
    }

    @Test
    fun `название из одних пробелов отклоняется`() {
        assertEquals(
            ProductValidationError.NAME_EMPTY,
            ProductValidator.validate("   \n\t ", "100").nameError,
        )
    }

    @Test
    fun `слишком длинное название отклоняется, граница допустима`() {
        val maxLength = "я".repeat(ProductValidator.MAX_NAME_LENGTH)
        assertNull(ProductValidator.validate(maxLength, "").nameError)
        assertEquals(
            ProductValidationError.NAME_TOO_LONG,
            ProductValidator.validate("${maxLength}я", "").nameError,
        )
    }

    // --- Цена ---

    @Test
    fun `цена принимает запятую и точку`() {
        assertTrue(ProductValidator.validate("Стол", "1500,50").isValid)
        assertTrue(ProductValidator.validate("Стол", "1500.50").isValid)
    }

    @Test
    fun `мусор в цене отклоняется`() {
        assertEquals(
            ValidationError.AMOUNT_INVALID,
            ProductValidator.validate("Стол", "дорого").priceError,
        )
    }

    @Test
    fun `отрицательная цена отклоняется`() {
        assertEquals(
            ValidationError.AMOUNT_NEGATIVE,
            ProductValidator.validate("Стол", "-100").priceError,
        )
    }

    @Test
    fun `слишком большая цена отклоняется, граница допустима`() {
        val maxAmount = OrderValidator.MAX_AMOUNT.toLong().toString()
        assertTrue(ProductValidator.validate("Стол", maxAmount).isValid)
        assertEquals(
            ValidationError.AMOUNT_TOO_BIG,
            ProductValidator.validate("Стол", "${maxAmount}1").priceError,
        )
    }

    @Test
    fun `ошибки накапливаются по полям`() {
        val result = ProductValidator.validate("  ", "дорого")
        assertEquals(ProductValidationError.NAME_EMPTY, result.nameError)
        assertEquals(ValidationError.AMOUNT_INVALID, result.priceError)
    }
}
