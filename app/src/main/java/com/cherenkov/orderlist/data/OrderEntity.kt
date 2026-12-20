package com.cherenkov.orderlist.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cherenkov.orderlist.domain.Order

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "order_date") val orderDate: Long,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "customer_phone") val customerPhone: String,
    @ColumnInfo(name = "product_info") val productInfo: String,
    @ColumnInfo(name = "amount") val amount: Double?,
    @ColumnInfo(name = "note") val note: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

fun OrderEntity.toDomain(): Order = Order(
    id = id,
    orderDate = orderDate,
    customerName = customerName,
    customerPhone = customerPhone,
    productInfo = productInfo,
    amount = amount,
    note = note,
    createdAt = createdAt,
)

fun Order.toEntity(): OrderEntity = OrderEntity(
    id = id,
    orderDate = orderDate,
    customerName = customerName,
    customerPhone = customerPhone,
    productInfo = productInfo,
    amount = amount,
    note = note,
    createdAt = createdAt,
)
