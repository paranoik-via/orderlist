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
        deliveryDate = null,
        customerName = "Иванов Иван",
        customerContact = "+7 999 111-22-33",
        status = OrderStatus.NEW,
        note = "Доставка в субботу",
        createdAt = date,
        items = listOf(OrderItem(name = "Шкаф-купе", quantity = 1.0, price = 15000.0)),
    )

    private val smith = Order(
        id = 2,
        orderDate = date,
        deliveryDate = null,
        customerName = "John Smith",
        customerContact = null,
        status = OrderStatus.NEW,
        note = null,
        createdAt = date,
        items = listOf(OrderItem(name = "Office desk", quantity = 2.0, price = 500.0)),
    )

    private val orders = listOf(ivanov, smith)

    // --- Поиск ---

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
    fun `ё и е при поиске не различаются`() {
        // На русской клавиатуре «ё» обычно набирают как «е»: «петр» должно находить «Пётр».
        val order = ivanov.copy(
            customerName = "Пётр Сидоров",
            items = listOf(OrderItem(name = "Чётки", quantity = 1.0, price = 100.0)),
        )
        assertTrue(OrderFilter.matches(order, "петр"))
        assertTrue(OrderFilter.matches(order, "ПЁТР"))
        assertTrue(OrderFilter.matches(order, "четки"))
        assertTrue(OrderFilter.matches(order, "чётки"))
    }

    @Test
    fun `поиск идёт по контакту, позициям и примечанию`() {
        assertTrue(OrderFilter.matches(ivanov, "999"))
        assertTrue(OrderFilter.matches(ivanov, "купе"))
        assertTrue(OrderFilter.matches(ivanov, "субботу"))
    }

    @Test
    fun `ищется и по тем позициям, которые не первые`() {
        val order = ivanov.copy(
            items = listOf(
                OrderItem(name = "Шкаф-купе", quantity = 1.0, price = 15000.0),
                OrderItem(name = "Тумба на заказ", quantity = 1.0, price = 5000.0),
            ),
        )
        assertTrue(OrderFilter.matches(order, "тумба"))
    }

    @Test
    fun `пустые контакт и примечание не ломают поиск`() {
        assertFalse(OrderFilter.matches(smith, "субботу"))
        assertFalse(OrderFilter.matches(smith, "999"))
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

    // --- Группы ---

    @Test
    fun `активные - новые, собранные и ожидающие доставку`() {
        listOf(OrderStatus.NEW, OrderStatus.ASSEMBLED, OrderStatus.AWAITING_DELIVERY).forEach {
            assertTrue(it.name, OrderGroup.ACTIVE.matches(it))
        }
        assertFalse(OrderGroup.ACTIVE.matches(OrderStatus.DELIVERED))
        assertFalse(OrderGroup.ACTIVE.matches(OrderStatus.CANCELLED))
    }

    @Test
    fun `группы доставленных и отменённых - по одному статусу`() {
        assertTrue(OrderGroup.DELIVERED.matches(OrderStatus.DELIVERED))
        assertTrue(OrderGroup.CANCELLED.matches(OrderStatus.CANCELLED))
        assertFalse(OrderGroup.DELIVERED.matches(OrderStatus.CANCELLED))
        assertFalse(OrderGroup.CANCELLED.matches(OrderStatus.DELIVERED))
    }

    @Test
    fun `каждый статус попадает ровно в одну из трёх групп`() {
        val groups = listOf(OrderGroup.ACTIVE, OrderGroup.DELIVERED, OrderGroup.CANCELLED)
        OrderStatus.entries.forEach { status ->
            assertEquals("Статус $status", 1, groups.count { it.matches(status) })
        }
    }

    @Test
    fun `все содержит любой статус`() {
        OrderStatus.entries.forEach { assertTrue(it.name, OrderGroup.ALL.matches(it)) }
    }
}
