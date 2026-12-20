package com.cherenkov.orderlist.data

import com.cherenkov.orderlist.domain.Product
import com.cherenkov.orderlist.domain.ProductFilter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Единственная точка доступа к справочнику товаров для UI. */
class ProductRepository(
    private val dao: ProductDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Товары в алфавитном порядке без учёта регистра. */
    fun observeProducts(): Flow<List<Product>> =
        dao.observeAll()
            .map { entities -> ProductFilter.sort(entities.map { it.toDomain() }) }
            .flowOn(ioDispatcher)

    /** Создаёт новый товар (id == 0) или обновляет существующий. Возвращает id товара. */
    suspend fun save(product: Product): Long = withContext(ioDispatcher) {
        if (product.id == 0L) {
            dao.insert(product.toEntity())
        } else {
            dao.update(product.toEntity())
            product.id
        }
    }

    suspend fun delete(id: Long) = withContext(ioDispatcher) { dao.deleteById(id) }

    /** Возвращает удалённый товар на место с прежним id (отмена удаления). */
    suspend fun restore(product: Product) = withContext(ioDispatcher) {
        dao.insert(product.toEntity())
        Unit
    }
}
