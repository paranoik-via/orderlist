package com.cherenkov.orderlist.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cherenkov.orderlist.data.OrderDatabase
import com.cherenkov.orderlist.data.OrderRepository
import com.cherenkov.orderlist.data.ProductRepository
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderFilter
import com.cherenkov.orderlist.domain.Product
import com.cherenkov.orderlist.domain.ProductFilter
import com.cherenkov.orderlist.excel.ExportLabels
import com.cherenkov.orderlist.excel.OrdersXlsxExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OrdersUiState(
    val orders: List<Order> = emptyList(),
    val query: String = "",
    val isLoading: Boolean = true,
)

data class ProductsUiState(
    val products: List<Product> = emptyList(),
    val query: String = "",
    val isLoading: Boolean = true,
)

class OrdersViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OrderRepository(OrderDatabase.get(application).orderDao())
    private val productRepository = ProductRepository(OrderDatabase.get(application).productDao())

    private val query = MutableStateFlow("")
    private val productQuery = MutableStateFlow("")

    /** Последний удалённый заказ — для отмены удаления (FR-1.7). */
    private var lastDeleted: Order? = null

    val uiState: StateFlow<OrdersUiState> =
        combine(repository.observeOrders(), query) { orders, currentQuery ->
            OrdersUiState(
                orders = OrderFilter.filter(orders, currentQuery),
                query = currentQuery,
                isLoading = false,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OrdersUiState(),
        )

    fun setQuery(value: String) {
        query.value = value
    }

    suspend fun loadOrder(id: Long): Order? = repository.byId(id)

    suspend fun save(order: Order): Long = repository.save(order)

    fun delete(order: Order) {
        lastDeleted = order
        viewModelScope.launch { repository.delete(order.id) }
    }

    fun undoDelete() {
        val order = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch { repository.restore(order) }
    }

    /**
     * Готовит содержимое файла `.xlsx` из того, что сейчас видно в списке (FR-5.8).
     * Генерация идёт вне главного потока (FR-5.12).
     */
    suspend fun buildExportBytes(labels: ExportLabels): ByteArray = withContext(Dispatchers.IO) {
        OrdersXlsxExporter.toBytes(uiState.value.orders, labels)
    }

    // ---- Справочник товаров ----

    /** Товары с учётом строки поиска, в алфавитном порядке. */
    val productsUiState: StateFlow<ProductsUiState> =
        combine(productRepository.observeProducts(), productQuery) { products, currentQuery ->
            ProductsUiState(
                products = ProductFilter.filter(products, currentQuery),
                query = currentQuery,
                isLoading = false,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProductsUiState(),
        )

    fun setProductQuery(value: String) {
        productQuery.value = value
    }

    suspend fun saveProduct(product: Product): Long = productRepository.save(product)

    fun deleteProduct(product: Product) {
        viewModelScope.launch { productRepository.delete(product.id) }
    }

    /**
     * Отмена удаления привязана к конкретному товару: если удалить два товара подряд,
     * каждое сообщение «Отменить» возвращает свой, а не последний удалённый.
     */
    fun restoreProduct(product: Product) {
        viewModelScope.launch { productRepository.restore(product) }
    }
}
