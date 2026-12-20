package com.cherenkov.orderlist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {

    /**
     * Все заказы: новые сверху (FR-1.1).
     * SQL-поиска здесь нет намеренно — см. [com.cherenkov.orderlist.domain.OrderFilter].
     */
    @Query("SELECT * FROM orders ORDER BY order_date DESC, created_at DESC")
    fun observeAll(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun getById(id: Long): OrderEntity?

    /** Возвращает id новой записи; если id в [entity] не равен нулю, он сохраняется. */
    @Insert
    suspend fun insert(entity: OrderEntity): Long

    @Update
    suspend fun update(entity: OrderEntity)

    @Query("DELETE FROM orders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM orders")
    suspend fun count(): Int
}
