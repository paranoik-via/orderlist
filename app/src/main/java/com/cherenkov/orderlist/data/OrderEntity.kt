package com.cherenkov.orderlist.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderStatus

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "order_date") val orderDate: Long,
    @ColumnInfo(name = "delivery_date") val deliveryDate: Long?,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "customer_contact") val customerContact: String?,
    /** Имя [OrderStatus] без «Ожидает доставку»: этот статус вычисляется при чтении. */
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "note") val note: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** Заказчик, который уже заказывал: имя и контакт берутся из прошлых заказов. */
data class CustomerRow(
    @ColumnInfo(name = "customer_name") val name: String,
    @ColumnInfo(name = "customer_contact") val contact: String?,
)

/** Считывает статус из базы; неизвестное значение не падает, а считается «Новым». */
internal fun String.toStoredStatus(): OrderStatus =
    OrderStatus.entries.firstOrNull { it.name == this && it.isStored } ?: OrderStatus.NEW

/**
 * Заказ с позициями. «Сегодня» передаётся снаружи, чтобы статус «Ожидает доставку»
 * определялся одним и тем же днём для всего списка.
 */
fun OrderWithItems.toDomain(todayUtc: Long): Order {
    val stored = order.status.toStoredStatus()
    return Order(
        id = order.id,
        orderDate = order.orderDate,
        deliveryDate = order.deliveryDate,
        customerName = order.customerName,
        customerContact = order.customerContact,
        status = OrderStatus.resolve(stored, order.deliveryDate, todayUtc),
        note = order.note,
        createdAt = order.createdAt,
        items = items.map { it.toDomain() },
    )
}

fun Order.toEntity(): OrderEntity = OrderEntity(
    id = id,
    orderDate = orderDate,
    deliveryDate = deliveryDate,
    customerName = customerName,
    customerContact = customerContact,
    status = status.stored.name,
    note = note,
    createdAt = createdAt,
)
