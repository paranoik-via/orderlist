package ru.zakazy.app.ui.statistics

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ru.zakazy.app.data.OrderDatabase
import ru.zakazy.app.data.OrderRepository
import ru.zakazy.app.domain.DateUtils
import ru.zakazy.app.domain.statistics.DateBasis
import ru.zakazy.app.domain.statistics.DeliveryPlan
import ru.zakazy.app.domain.statistics.OrderStatistics
import ru.zakazy.app.domain.statistics.Period
import ru.zakazy.app.domain.statistics.StatisticsCalculator
import ru.zakazy.app.domain.statistics.StatisticsQuery
import ru.zakazy.app.domain.statistics.next
import ru.zakazy.app.domain.statistics.previous
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/** Что показывают колонки графика: сумма денег или число заказов. */
enum class ChartMetric { SUM, COUNT }

data class StatisticsUiState(
    val period: Period,
    val basis: DateBasis = DateBasis.ORDER_DATE,
    val metric: ChartMetric = ChartMetric.SUM,
    val statistics: OrderStatistics,
    val plan: DeliveryPlan,
    val todayUtc: Long,
    val isLoading: Boolean,
)

/** Раздел «Статистика»: итоги за период и план доставки. */
@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OrderRepository(OrderDatabase.get(application).orderDao())

    private val period = MutableStateFlow<Period>(Period.currentMonth(LocalDate.now()))
    private val basis = MutableStateFlow(DateBasis.ORDER_DATE)
    private val metric = MutableStateFlow(ChartMetric.SUM)
    private val today = MutableStateFlow(DateUtils.todayUtcMillis())

    private val orders = today.flatMapLatest { repository.observeOrders(it) }

    private val emptyStatistics = StatisticsCalculator.calculate(emptyList(), StatisticsQuery(period.value, basis.value))
    private val emptyPlan = StatisticsCalculator.deliveryPlan(emptyList())

    val uiState: StateFlow<StatisticsUiState> =
        combine(orders, period, basis, metric, today) { all, currentPeriod, currentBasis, currentMetric, todayUtc ->
            StatisticsUiState(
                period = currentPeriod,
                basis = currentBasis,
                metric = currentMetric,
                statistics = StatisticsCalculator.calculate(
                    all,
                    StatisticsQuery(currentPeriod, currentBasis),
                ),
                plan = StatisticsCalculator.deliveryPlan(all),
                todayUtc = todayUtc,
                isLoading = false,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatisticsUiState(
                period = period.value,
                statistics = emptyStatistics,
                plan = emptyPlan,
                todayUtc = today.value,
                isLoading = true,
            ),
        )

    fun setPeriod(value: Period) {
        period.value = value
    }

    fun previousPeriod() {
        period.value = period.value.previous()
    }

    fun nextPeriod() {
        period.value = period.value.next()
    }

    fun setBasis(value: DateBasis) {
        basis.value = value
    }

    fun setMetric(value: ChartMetric) {
        metric.value = value
    }

    /** Пересчитать статус «Ожидает доставку» и план доставки по сегодняшней дате. */
    fun refreshToday() {
        today.value = DateUtils.todayUtcMillis()
    }
}
