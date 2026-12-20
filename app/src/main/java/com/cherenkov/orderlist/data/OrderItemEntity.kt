package com.cherenkov.orderlist.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.cherenkov.orderlist.domain.OrderItem

/**
 * Позиция заказа. Удаляется вместе с заказом ([ForeignKey.CASCADE]).
 * [productId] — ссылка на справочник без внешнего ключа: товар можно изменить или удалить
 * в справочнике, а позиция в заказе останется со своей копией названия.
 */
@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("order_id")],
)
data class OrderItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "order_id") val orderId: Long,
    @ColumnInfo(name = "product_id") val productId: Long?,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "quantity") val quantity: Double,
    @ColumnInfo(name = "price") val price: Double,
)

fun OrderItemEntity.toDomain(): OrderItem = OrderItem(
    id = id,
    productId = productId,
    name = name,
    quantity = quantity,
    price = price,
)

fun OrderItem.toEntity(orderId: Long): OrderItemEntity = OrderItemEntity(
    id = 0L,
    orderId = orderId,
    productId = productId,
    name = name,
    quantity = quantity,
    price = price,
)
