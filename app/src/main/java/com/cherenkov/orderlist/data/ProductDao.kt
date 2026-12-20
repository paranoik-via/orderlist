package com.cherenkov.orderlist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {

    /**
     * Все товары справочника. Порядок задаётся не в SQL: сортировка и поиск идут в Kotlin —
     * см. [com.cherenkov.orderlist.domain.ProductFilter].
     */
    @Query("SELECT * FROM products")
    fun observeAll(): Flow<List<ProductEntity>>

    /** Возвращает id новой записи; если id в [entity] не равен нулю, он сохраняется. */
    @Insert
    suspend fun insert(entity: ProductEntity): Long

    @Update
    suspend fun update(entity: ProductEntity)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteById(id: Long)
}
