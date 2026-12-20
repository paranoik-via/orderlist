package com.cherenkov.orderlist.domain

/**
 * Поиск по заказам (FR-1.4).
 *
 * Фильтрация сделана в Kotlin, а не SQL-запросом, намеренно: SQLite выполняет
 * регистронезависимое сравнение (`LIKE`, `COLLATE NOCASE`, `UPPER`) только для ASCII,
 * поэтому `LIKE '%иван%'` не нашёл бы «Иван». Kotlin сравнивает по правилам Unicode.
 */
object OrderFilter {

    fun matches(order: Order, query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return order.customerName.contains(needle, ignoreCase = true) ||
            order.customerPhone.contains(needle, ignoreCase = true) ||
            order.productInfo.contains(needle, ignoreCase = true) ||
            (order.note?.contains(needle, ignoreCase = true) == true)
    }

    fun filter(orders: List<Order>, query: String): List<Order> {
        val needle = query.trim()
        if (needle.isEmpty()) return orders
        return orders.filter { matches(it, needle) }
    }
}
