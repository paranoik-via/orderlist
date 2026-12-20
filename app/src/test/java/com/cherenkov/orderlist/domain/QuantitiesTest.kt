package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class QuantitiesTest {

    @Test
    fun `целое количество - без дробной части`() {
        assertEquals("2", formatQuantity(2.0))
        assertEquals("1", formatQuantity(1.0))
        assertEquals("999", formatQuantity(999.0))
    }

    @Test
    fun `дробное количество - через запятую, без лишних нулей`() {
        assertEquals("1,5", formatQuantity(1.5))
        assertEquals("2,25", formatQuantity(2.25))
        assertEquals("1,125", formatQuantity(1.125))
        assertEquals("0,5", formatQuantity(0.5))
    }

    @Test
    fun `тысячи разделены неразрывным пробелом`() {
        // Обычный пробел позволил бы перенести «1 234» как «1» и «234» на разных строках.
        assertEquals("1\u00A0234,5", formatQuantity(1234.5))
        assertEquals("1\u00A0000\u00A0000", formatQuantity(1_000_000.0))
    }

    @Test
    fun `позиция одной строкой`() {
        assertEquals("2 × Шкаф-купе", formatLine(2.0, "Шкаф-купе"))
        assertEquals("1,5 × Полка", formatLine(1.5, "Полка"))
    }
}
