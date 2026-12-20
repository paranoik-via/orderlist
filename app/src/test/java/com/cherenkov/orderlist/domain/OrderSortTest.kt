package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OrderSortTest {

    private fun day(day: Int): Long = DateUtils.fromLocalDate(LocalDate.of(2026, 12, day))

    private fun order(
        id: Long,
        deliveryDay: Int?,
        createdAt: Long = day(1),
        status: OrderStatus = OrderStatus.NEW,
    ) = Order(
        id = id,
        orderDate = day(1),
        deliveryDate = deliveryDay?.let(::day),
        customerName = "Заказчик $id",
        customerContact = null,
        status = status,
        note = null,
        createdAt = createdAt,
        items = emptyList(),
    )

    private fun ids(orders: List<Order>) = orders.map { it.id }

    // --- Активные ---

    @Test
    fun `активные без даты доставки идут первыми, затем от ближайшей даты`() {
        val orders = listOf(order(1, deliveryDay = 24), order(2, deliveryDay = null), order(3, deliveryDay = 20))

        assertEquals(listOf(2L, 3L, 1L), ids(OrderSort.sort(orders, OrderGroup.ACTIVE)))
    }

    @Test
    fun `активные без даты - сначала недавно созданные`() {
        val orders = listOf(order(1, deliveryDay = null, createdAt = day(1)), order(2, deliveryDay = null, createdAt = day(5)))

        assertEquals(listOf(2L, 1L), ids(OrderSort.sort(orders, OrderGroup.ACTIVE)))
    }

    @Test
    fun `активные с одной датой доставки - сначала недавно созданные`() {
        val orders = listOf(order(1, deliveryDay = 20, createdAt = day(5)), order(2, deliveryDay = 20, createdAt = day(2)))

        assertEquals(listOf(1L, 2L), ids(OrderSort.sort(orders, OrderGroup.ACTIVE)))
    }

    @Test
    fun `при равных датах сохраняется исходный порядок - статус на очерёдность не влияет`() {
        val orders = listOf(
            order(1, deliveryDay = 20, status = OrderStatus.NEW),
            order(2, deliveryDay = 20, status = OrderStatus.AWAITING_DELIVERY),
        )

        assertEquals(listOf(1L, 2L), ids(OrderSort.sort(orders, OrderGroup.ACTIVE)))
    }

    // --- Завершённые ---

    @Test
    fun `завершённые идут от поздних дат к ранним`() {
        val delivered = listOf(
            order(1, deliveryDay = 20, status = OrderStatus.DELIVERED),
            order(2, deliveryDay = null, status = OrderStatus.DELIVERED),
            order(3, deliveryDay = 24, status = OrderStatus.DELIVERED),
        )

        assertEquals(listOf(3L, 1L, 2L), ids(OrderSort.sort(delivered, OrderGroup.DELIVERED)))
    }

    @Test
    fun `завершённые с одной датой - сначала недавно созданные`() {
        val cancelled = listOf(
            order(1, deliveryDay = 20, createdAt = day(1), status = OrderStatus.CANCELLED),
            order(2, deliveryDay = 20, createdAt = day(5), status = OrderStatus.CANCELLED),
        )

        assertEquals(listOf(2L, 1L), ids(OrderSort.sort(cancelled, OrderGroup.CANCELLED)))
    }

    @Test
    fun `в группе Все перемешанные заказы идут от поздних дат к ранним`() {
        val all = listOf(
            order(1, deliveryDay = 20),
            order(2, deliveryDay = null, status = OrderStatus.DELIVERED),
            order(3, deliveryDay = 24, status = OrderStatus.CANCELLED),
        )

        assertEquals(listOf(3L, 1L, 2L), ids(OrderSort.sort(all, OrderGroup.ALL)))
    }

    @Test
    fun `исходный список не меняется`() {
        val orders = listOf(order(1, deliveryDay = 24), order(2, deliveryDay = null))

        OrderSort.sort(orders, OrderGroup.ACTIVE)

        assertEquals(listOf(1L, 2L), ids(orders))
    }
}
