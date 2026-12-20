package com.cherenkov.orderlist.data

import com.cherenkov.orderlist.domain.Order
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Единственная точка доступа к данным для UI. */
class OrderRepository(
    private val dao: OrderDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    fun observeOrders(): Flow<List<Order>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }.flowOn(ioDispatcher)

    suspend fun byId(id: Long): Order? = withContext(ioDispatcher) { dao.getById(id)?.toDomain() }

    /** Создаёт новый заказ (id == 0) или обновляет существующий. Возвращает id заказа. */
    suspend fun save(order: Order): Long = withContext(ioDispatcher) {
        if (order.id == 0L) {
            dao.insert(order.toEntity())
        } else {
            dao.update(order.toEntity())
            order.id
        }
    }

    suspend fun delete(id: Long) = withContext(ioDispatcher) { dao.deleteById(id) }

    /**
     * Возвращает удалённый заказ на место с прежним id (отмена удаления, FR-1.7).
     * Room вставляет переданный id как есть, если он не равен нулю, поэтому позиция
     * записи в списке не меняется.
     */
    suspend fun restore(order: Order) = withContext(ioDispatcher) {
        dao.insert(order.toEntity())
        Unit
    }
}
