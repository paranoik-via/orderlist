package com.cherenkov.orderlist.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cherenkov.orderlist.data.OrderDatabase
import com.cherenkov.orderlist.data.OrderRepository
import com.cherenkov.orderlist.domain.Customer
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderFilter
import com.cherenkov.orderlist.domain.OrderGroup
import com.cherenkov.orderlist.domain.OrderSort
import com.cherenkov.orderlist.domain.OrderStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OrdersUiState(
    /** Заказы выбранной группы с учётом поиска, в порядке для этой группы. */
    val orders: List<Order> = emptyList(),
    val query: String = "",
    val group: OrderGroup = OrderGroup.ACTIVE,
    /** Сколько заказов в каждой группе — для подписей у переключателя. */
    val counts: Map<OrderGroup, Int> = emptyMap(),
    /** Сегодняшняя дата (полночь UTC): по ней подсвечиваются наступившие сроки доставки. */
    val todayUtc: Long = 0L,
    val isLoading: Boolean = true,
)

/** Список заказов и форма заказа. */
@OptIn(ExperimentalCoroutinesApi::class)
class OrdersViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OrderRepository(OrderDatabase.get(application).orderDao())

    private val query = MutableStateFlow("")
    private val group = MutableStateFlow(OrderGroup.ACTIVE)
    private val today = MutableStateFlow(DateUtils.todayUtcMillis())

    private val orders = today.flatMapLatest { repository.observeOrders(it) }

    val uiState: StateFlow<OrdersUiState> =
        combine(orders, query, group, today) { all, currentQuery, currentGroup, todayUtc ->
            val inGroup = all.filter { currentGroup.matches(it.status) }
            OrdersUiState(
                orders = OrderSort.sort(OrderFilter.filter(inGroup, currentQuery), currentGroup),
                query = currentQuery,
                group = currentGroup,
                counts = OrderGroup.entries.associateWith { counted -> all.count { counted.matches(it.status) } },
                todayUtc = todayUtc,
                isLoading = false,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OrdersUiState(),
        )

    /** Заказчики из прошлых заказов — для подсказок при вводе имени. */
    val customers: StateFlow<List<Customer>> = repository.observeCustomers().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun setQuery(value: String) {
        query.value = value
    }

    fun setGroup(value: OrderGroup) {
        group.value = value
    }

    /** Пересчитать статус «Ожидает доставку» по сегодняшней дате. */
    fun refreshToday() {
        today.value = DateUtils.todayUtcMillis()
    }

    suspend fun loadOrder(id: Long): Order? = repository.byId(id, today.value)

    suspend fun save(order: Order): Long = repository.save(order)

    fun delete(order: Order) {
        viewModelScope.launch { repository.delete(order.id) }
    }

    /** Возвращает свой заказ: у каждого сообщения «Отменить» свой, поэтому два удаления подряд не путают заказы. */
    fun restore(order: Order) {
        viewModelScope.launch { repository.restore(order) }
    }

    /** Возвращает `false`, если переход из текущего статуса запрещён. */
    suspend fun setStatus(orderId: Long, status: OrderStatus): Boolean =
        repository.setStatus(orderId, status, today.value)
}
