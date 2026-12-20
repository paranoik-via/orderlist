package com.cherenkov.orderlist.domain

/**
 * Товар из справочника.
 *
 * Заказ хранит копию названия, а не ссылку на [id]: правка или удаление товара
 * в справочнике не меняет уже оформленные заказы.
 *
 * @param price цена по умолчанию; подставляется в заказ, если сумма ещё не указана.
 */
data class Product(
    val id: Long = 0L,
    val name: String,
    val price: Double? = null,
)
