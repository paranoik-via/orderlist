package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OrderFilterTest {

    private val date = DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9))

    private val ivanov = Order(
        id = 1,
        orderDate = date,
        customerName = "Иванов Иван",
        customerPhone = "+7 999 111-22-33",
        productInfo = "Шкаф-купе",
        amount = 15000.0,
        note = "Доставка в субботу",
        createdAt = date,
    )

    private val smith = Order(
        id = 2,
        orderDate = date,
        customerName = "John Smith",
        customerPhone = "+1 202 555-0143",
        productInfo = "Office desk",
        amount = null,
        note = null,
        createdAt = date,
    )

    private val orders = listOf(ivanov, smith)

    @Test
    fun `пустой запрос не фильтрует`() {
        assertEquals(orders, OrderFilter.filter(orders, ""))
        assertEquals(orders, OrderFilter.filter(orders, "   "))
    }

    @Test
    fun `кириллица ищется без учёта регистра`() {
        // Главная причина, по которой поиск сделан в Kotlin, а не SQL-запросом:
        // SQLite LIKE регистронезависим только для ASCII.
        assertTrue(OrderFilter.matches(ivanov, "иванов"))
        assertTrue(OrderFilter.matches(ivanov, "ИВАНОВ"))
        assertTrue(OrderFilter.matches(ivanov, "ИвАноВ"))
        assertTrue(OrderFilter.matches(ivanov, "шкаф"))
    }

    @Test
    fun `латиница ищется без учёта регистра`() {
        assertTrue(OrderFilter.matches(smith, "smith"))
        assertTrue(OrderFilter.matches(smith, "SMITH"))
    }

    @Test
    fun `поиск идёт по телефону, товару и примечанию`() {
        assertTrue(OrderFilter.matches(ivanov, "999"))
        assertTrue(OrderFilter.matches(ivanov, "купе"))
        assertTrue(OrderFilter.matches(ivanov, "субботу"))
    }

    @Test
    fun `пустое примечание не ломает поиск`() {
        assertFalse(OrderFilter.matches(smith, "субботу"))
    }

    @Test
    fun `фильтр возвращает только подходящие заказы`() {
        assertEquals(listOf(ivanov), OrderFilter.filter(orders, "ИВАН"))
        assertEquals(listOf(smith), OrderFilter.filter(orders, "desk"))
        assertEquals(emptyList<Order>(), OrderFilter.filter(orders, "диван"))
    }

    @Test
    fun `пробелы вокруг запроса обрезаются`() {
        assertEquals(listOf(ivanov), OrderFilter.filter(orders, "  Иванов  "))
    }
}
