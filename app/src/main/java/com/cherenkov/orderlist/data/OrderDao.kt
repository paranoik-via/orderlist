package com.cherenkov.orderlist.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Заказ вместе с позициями. Поиск и сортировка делаются в Kotlin (см. `OrderFilter`, `OrderSort`). */
data class OrderWithItems(
    @Embedded val order: OrderEntity,
    @Relation(parentColumn = "id", entityColumn = "order_id")
    val items: List<OrderItemEntity>,
)

@Dao
abstract class OrderDao {

    /** От старых к новым: так заказы идут в файле Excel и приходят на экраны. */
    @Transaction
    @Query("SELECT * FROM orders ORDER BY id")
    abstract fun observeAll(): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :id")
    abstract suspend fun getById(id: Long): OrderWithItems?

    /** Заказчики из прошлых заказов — для подсказок при вводе имени. */
    @Query("SELECT DISTINCT customer_name, customer_contact FROM orders ORDER BY customer_name")
    abstract fun observeCustomers(): Flow<List<CustomerRow>>

    @Insert
    abstract suspend fun insert(entity: OrderEntity): Long

    @Update
    abstract suspend fun update(entity: OrderEntity)

    @Query("DELETE FROM orders WHERE id = :id")
    abstract suspend fun deleteById(id: Long)

    @Insert
    abstract suspend fun insertItems(items: List<OrderItemEntity>)

    @Query("DELETE FROM order_items WHERE order_id = :orderId")
    abstract suspend fun deleteItems(orderId: Long)

    @Query("UPDATE orders SET status = :status WHERE id = :id")
    abstract suspend fun updateStatus(id: Long, status: String)

    @Query("SELECT COUNT(*) FROM orders")
    abstract suspend fun count(): Int

    /**
     * Сохраняет заказ вместе с позициями одной транзакцией. Новый заказ (id == 0)
     * создаётся, существующий обновляется, его позиции заменяются целиком.
     */
    @Transaction
    open suspend fun saveWithItems(order: OrderEntity, items: List<OrderItemEntity>): Long {
        val orderId = if (order.id == 0L) insert(order) else {
            update(order)
            order.id
        }
        deleteItems(orderId)
        insertItems(items.map { it.copy(orderId = orderId) })
        return orderId
    }

    /** Вставляет заказ с прежним id и позициями одной транзакцией — так возвращают удалённый заказ. */
    @Transaction
    open suspend fun insertWithItems(order: OrderEntity, items: List<OrderItemEntity>) {
        insert(order)
        insertItems(items.map { it.copy(orderId = order.id) })
    }
}
