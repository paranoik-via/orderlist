package com.cherenkov.orderlist.domain

/**
 * Заказ.
 *
 * @param orderDate дата заказа — полночь выбранного дня в UTC (см. [DateUtils]).
 *   Такое представление не зависит от часового пояса устройства, поэтому дата
 *   не «съезжает» при переезде или смене настроек.
 * @param createdAt момент создания записи (обычная метка времени epoch millis).
 */
data class Order(
    val id: Long = 0L,
    val orderDate: Long,
    val customerName: String,
    val customerPhone: String,
    val productInfo: String,
    val amount: Double? = null,
    val note: String? = null,
    val createdAt: Long,
)
