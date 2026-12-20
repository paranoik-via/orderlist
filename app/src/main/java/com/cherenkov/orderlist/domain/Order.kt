package com.cherenkov.orderlist.domain

/**
 * Позиция заказа: товар из справочника ([productId] задан) или свой товар, вписанный
 * вручную (`productId == null`). Название хранится копией — правка или удаление товара
 * в справочнике не меняет уже оформленные заказы.
 */
data class OrderItem(
    val id: Long = 0L,
    val productId: Long? = null,
    val name: String,
    val quantity: Double,
    val price: Double,
) {
    /** Стоимость позиции без округления. */
    val sum: Double
        get() = quantity * price
}

/**
 * Заказ: один человек, одна дата доставки (может быть ещё не известна) и список позиций.
 *
 * @property orderDate дата заказа — полночь выбранного дня в UTC (см. [DateUtils]).
 * @property deliveryDate дата доставки в том же представлении или `null`, если не задана.
 * @property status статус с учётом даты доставки: «Ожидает доставку» уже подставлено.
 */
data class Order(
    val id: Long = 0L,
    val orderDate: Long,
    val deliveryDate: Long?,
    val customerName: String,
    val customerContact: String?,
    val status: OrderStatus,
    val note: String?,
    val createdAt: Long,
    val items: List<OrderItem> = emptyList(),
) {
    /** Сумма заказа по всем позициям, округлённая до копеек. */
    val total: Double
        get() = OrderValidator.roundAmount(items.sumOf { it.sum })
}
