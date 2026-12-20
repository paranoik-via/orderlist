package com.cherenkov.orderlist.data

import com.cherenkov.orderlist.domain.Customer
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Единственная точка доступа к заказам для UI. */
class OrderRepository(
    private val dao: OrderDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * Все заказы; статус «Ожидает доставку» подставлен по [todayUtc].
     * День передаётся снаружи, чтобы одно и то же «сегодня» использовалось во всех экранах
     * и могло обновиться на следующий день без перезапуска приложения.
     */
    fun observeOrders(todayUtc: Long): Flow<List<Order>> =
        dao.observeAll()
            .map { orders -> orders.map { it.toDomain(todayUtc) } }
            .flowOn(ioDispatcher)

    suspend fun byId(id: Long, todayUtc: Long): Order? = withContext(ioDispatcher) {
        dao.getById(id)?.toDomain(todayUtc)
    }

    /** Создаёт новый заказ (id == 0) или обновляет существующий вместе с позициями. Возвращает id. */
    suspend fun save(order: Order): Long = withContext(ioDispatcher) {
        dao.saveWithItems(order.toEntity(), order.items.map { it.toEntity(order.id) })
    }

    suspend fun delete(id: Long) = withContext(ioDispatcher) { dao.deleteById(id) }

    /** Возвращает удалённый заказ на место с прежним id (отмена удаления). */
    suspend fun restore(order: Order) = withContext(ioDispatcher) {
        dao.insertWithItems(order.toEntity(), order.items.map { it.toEntity(order.id) })
        Unit
    }

    /**
     * Меняет статус заказа, если переход разрешён правилами [OrderStatus].
     * Возвращает `false`, если заказа нет или из его текущего статуса в этот перейти нельзя.
     */
    suspend fun setStatus(orderId: Long, target: OrderStatus, todayUtc: Long): Boolean =
        withContext(ioDispatcher) {
            if (!target.isStored) return@withContext false
            val current = dao.getById(orderId)?.toDomain(todayUtc) ?: return@withContext false
            if (target !in current.status.manualTransitions) return@withContext false
            dao.updateStatus(orderId, target.name)
            true
        }

    fun observeCustomers(): Flow<List<Customer>> =
        dao.observeCustomers()
            .map { rows -> rows.map { Customer(it.name, it.contact) } }
            .flowOn(ioDispatcher)

    suspend fun count(): Int = withContext(ioDispatcher) { dao.count() }
}
