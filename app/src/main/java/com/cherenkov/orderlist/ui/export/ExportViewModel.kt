package com.cherenkov.orderlist.ui.export

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cherenkov.orderlist.data.OrderDatabase
import com.cherenkov.orderlist.data.OrderRepository
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.OrderValidator
import com.cherenkov.orderlist.domain.statistics.Period
import com.cherenkov.orderlist.excel.ExportLabels
import com.cherenkov.orderlist.excel.OrdersXlsxExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

data class ExportUiState(
    val period: Period = Period.All,
    /** Сколько заказов попадёт в файл — вместе с отменёнными. */
    val orderCount: Int = 0,
    val total: Double = 0.0,
    val isLoading: Boolean = true,
)

/** Раздел «Экспорт»: выгрузка заказов за период в файл Excel. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OrderRepository(OrderDatabase.get(application).orderDao())

    private val period = MutableStateFlow<Period>(Period.All)

    // «Ожидает доставку» зависит от даты, поэтому «сегодня» — поток, как в заказах и статистике.
    private val today = MutableStateFlow(DateUtils.todayUtcMillis())

    private val orders = today.flatMapLatest { repository.observeOrders(it) }

    val uiState: StateFlow<ExportUiState> =
        combine(orders, period) { all, currentPeriod ->
            val selected = OrdersXlsxExporter.inPeriod(all, currentPeriod)
            ExportUiState(
                period = currentPeriod,
                orderCount = selected.size,
                total = OrderValidator.roundAmount(selected.sumOf { it.total }),
                isLoading = false,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExportUiState(),
        )

    fun setPeriod(value: Period) {
        period.value = value
    }

    /** Пересчитать статус «Ожидает доставку» по сегодняшней дате: он попадает в колонку файла. */
    fun refreshToday() {
        today.value = DateUtils.todayUtcMillis()
    }

    /** Содержимое файла `.xlsx` по заказам выбранного периода. Генерация идёт вне главного потока. */
    suspend fun buildExportBytes(labels: ExportLabels): ByteArray = withContext(Dispatchers.IO) {
        val all = repository.observeOrders(today.value).first()
        OrdersXlsxExporter.toBytes(OrdersXlsxExporter.inPeriod(all, period.value), labels)
    }
}
