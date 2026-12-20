package com.cherenkov.orderlist.domain

/**
 * Отбор заказов для списка: группа по статусу и текстовый поиск.
 *
 * Поиск сделан в Kotlin, а не SQL-запросом, намеренно: SQLite выполняет
 * регистронезависимое сравнение (`LIKE`, `COLLATE NOCASE`, `UPPER`) только для ASCII,
 * поэтому `LIKE '%иван%'` не нашёл бы «Иван». Kotlin сравнивает по правилам Unicode.
 */
enum class OrderGroup {
    ACTIVE,
    DELIVERED,
    CANCELLED,
    ALL;

    fun matches(status: OrderStatus): Boolean = when (this) {
        ACTIVE -> status.isActive
        DELIVERED -> status == OrderStatus.DELIVERED
        CANCELLED -> status == OrderStatus.CANCELLED
        ALL -> true
    }
}

object OrderFilter {

    /** Ищет по имени заказчика, контакту, названиям позиций и примечанию. */
    fun matches(order: Order, query: String): Boolean {
        val needle = query.trim().searchKey()
        if (needle.isEmpty()) return true
        return order.customerName.searchKey().contains(needle) ||
            (order.customerContact?.searchKey()?.contains(needle) == true) ||
            (order.note?.searchKey()?.contains(needle) == true) ||
            order.items.any { it.name.searchKey().contains(needle) }
    }

    fun filter(orders: List<Order>, query: String): List<Order> {
        val needle = query.trim()
        if (needle.isEmpty()) return orders
        return orders.filter { matches(it, needle) }
    }
}

object OrderSort {

    /**
     * Активные заказы: сначала без даты доставки (им нужно решить, когда доставлять),
     * затем от ближайшей даты к дальнейшей.
     * Завершённые и все остальные — от поздних дат к ранним.
     */
    fun sort(orders: List<Order>, group: OrderGroup): List<Order> = when (group) {
        OrderGroup.ACTIVE -> orders.sortedWith(
            compareByDescending<Order> { it.deliveryDate == null }
                .thenBy { it.deliveryDate }
                .thenByDescending { it.createdAt },
        )

        OrderGroup.DELIVERED, OrderGroup.CANCELLED, OrderGroup.ALL -> orders.sortedWith(
            compareByDescending<Order> { it.deliveryDate ?: it.orderDate }
                .thenByDescending { it.createdAt },
        )
    }
}
