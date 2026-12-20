package com.cherenkov.orderlist.ui.products

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cherenkov.orderlist.data.OrderDatabase
import com.cherenkov.orderlist.data.ProductRepository
import com.cherenkov.orderlist.domain.Product
import com.cherenkov.orderlist.domain.ProductFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProductsUiState(
    /** Товары с учётом строки поиска, в алфавитном порядке. */
    val products: List<Product> = emptyList(),
    val query: String = "",
    val isLoading: Boolean = true,
)

/** Справочник товаров: товары, которые всегда доступны к заказу. */
class ProductsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProductRepository(OrderDatabase.get(application).productDao())

    private val query = MutableStateFlow("")

    val uiState: StateFlow<ProductsUiState> =
        combine(repository.observeProducts(), query) { products, currentQuery ->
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

    /** Весь справочник в алфавитном порядке — для выбора товара в заказе. */
    val products: StateFlow<List<Product>> = repository.observeProducts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun setQuery(value: String) {
        query.value = value
    }

    suspend fun save(product: Product): Long = repository.save(product)

    fun delete(product: Product) {
        viewModelScope.launch { repository.delete(product.id) }
    }

    /**
     * Отмена удаления привязана к конкретному товару: если удалить два товара подряд,
     * каждое сообщение «Отменить» возвращает свой, а не последний удалённый.
     */
    fun restore(product: Product) {
        viewModelScope.launch { repository.restore(product) }
    }
}
