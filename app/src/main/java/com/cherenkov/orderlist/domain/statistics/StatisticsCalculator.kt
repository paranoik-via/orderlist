package com.cherenkov.orderlist.domain.statistics

import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderItem
import com.cherenkov.orderlist.domain.OrderStatus
import com.cherenkov.orderlist.domain.OrderValidator

/** По какой дате заказ относится к периоду. */
enum class DateBasis { ORDER_DATE, DELIVERY_DATE }

data class StatisticsQuery(val period: Period, val basis: DateBasis)

/** Одна колонка графика. */
data class Bucket(val startUtc: Long, val orderCount: Int, val sum: Double)

/** Сумма по одному товару за период. Товары с одинаковыми названиями (без учёта регистра) слиты. */
data class ProductStat(val name: String, val quantity: Double, val sum: Double, val orderCount: Int)

/** Сумма по одному заказчику за период. */
data class CustomerStat(val name: String, val contact: String?, val orderCount: Int, val sum: Double)

data class StatisticsTotals(
    val orderCount: Int,
    val sum: Double,
    /** Отменённые заказы за период по дате заказа — в суммы не входят. */
    val cancelledCount: Int,
    /** Заказы без даты доставки, которые не попали в график «по дате доставки». */
    val undatedCount: Int,
)

data class OrderStatistics(
    val totals: StatisticsTotals,
    val buckets: List<Bucket>,
    val byProduct: List<ProductStat>,
    val byCustomer: List<CustomerStat>,
) {
    val averageCheck: Double
        get() = if (totals.orderCount == 0) 0.0 else OrderValidator.roundAmount(totals.sum / totals.orderCount)
}

/** Что и для кого везти: один заказ внутри дня доставки. */
data class DeliveryEntry(
    val orderId: Long,
    val customerName: String,
    val customerContact: String?,
    val items: List<OrderItem>,
)

/**
 * Заказы на одну дату доставки.
 *
 * @property dateUtc дата доставки (полночь UTC) или `null` для заказов без даты.
 * @property assembledCount сколько заказов уже собраны (включая «Ожидает доставку»).
 */
data class DeliveryDay(
    val dateUtc: Long?,
    val orderCount: Int,
    val assembledCount: Int,
    val sum: Double,
    /** Что и в каком количестве нужно на эту дату. */
    val items: List<ProductStat>,
    val entries: List<DeliveryEntry>,
) {
    val notAssembledCount: Int
        get() = orderCount - assembledCount
}

data class DeliveryPlan(
    val days: List<DeliveryDay>,
    /** Активные заказы, у которых дата доставки ещё не указана. */
    val undated: DeliveryDay?,
)

/**
 * Расчёт статистики. Чистые функции без Android-зависимостей: «сегодня» не нужно,
 * статус «Ожидает доставку» уже подставлен в заказах.
 */
object StatisticsCalculator {

    /**
     * Итоги за период. Отменённые заказы в суммы и количества не входят.
     * Для разбора «по дате доставки» берутся только заказы, у которых эта дата есть.
     */
    fun calculate(orders: List<Order>, query: StatisticsQuery): OrderStatistics {
        val selected = orders.filter { order ->
            order.status != OrderStatus.CANCELLED && query.period.contains(basisDate(order, query.basis))
        }
        val cancelled = orders.count {
            it.status == OrderStatus.CANCELLED && query.period.contains(it.orderDate)
        }
        val undated = if (query.basis == DateBasis.DELIVERY_DATE) {
            orders.count {
                it.status != OrderStatus.CANCELLED &&
                    it.deliveryDate == null &&
                    query.period.contains(it.orderDate)
            }
        } else {
            0
        }
        return OrderStatistics(
            totals = StatisticsTotals(
                orderCount = selected.size,
                sum = round(selected.sumOf { it.total }),
                cancelledCount = cancelled,
                undatedCount = undated,
            ),
            buckets = buckets(selected, query),
            byProduct = productStats(selected),
            byCustomer = customerStats(selected),
        )
    }

    /**
     * Что и когда доставлять: активные заказы (не доставленные и не отменённые),
     * сгруппированные по дате доставки, от ранних дат к поздним.
     */
    fun deliveryPlan(orders: List<Order>): DeliveryPlan {
        val active = orders.filter { it.status.isActive }
        val days = active
            .filter { it.deliveryDate != null }
            .groupBy { it.deliveryDate!! }
            .entries
            .sortedBy { it.key }
            .map { (date, dayOrders) -> day(date, dayOrders) }
        val undatedOrders = active.filter { it.deliveryDate == null }
        return DeliveryPlan(
            days = days,
            undated = if (undatedOrders.isEmpty()) null else day(null, undatedOrders),
        )
    }

    private fun day(date: Long?, orders: List<Order>): DeliveryDay = DeliveryDay(
        dateUtc = date,
        orderCount = orders.size,
        assembledCount = orders.count {
            it.status == OrderStatus.ASSEMBLED || it.status == OrderStatus.AWAITING_DELIVERY
        },
        sum = round(orders.sumOf { it.total }),
        items = productStats(orders),
        entries = orders
            .sortedBy { it.customerName.lowercase() }
            .map { DeliveryEntry(it.id, it.customerName, it.customerContact, it.items) },
    )

    private fun basisDate(order: Order, basis: DateBasis): Long? = when (basis) {
        DateBasis.ORDER_DATE -> order.orderDate
        DateBasis.DELIVERY_DATE -> order.deliveryDate
    }

    /** Колонки графика на каждый шаг периода, включая пустые — от выровненного начала до конца. */
    private fun buckets(selected: List<Order>, query: StatisticsQuery): List<Bucket> {
        val start = query.period.firstDay ?: return emptyList()
        val end = query.period.lastDay ?: return emptyList()
        val step = query.period.step()
        val counts = HashMap<Long, Int>()
        val sums = HashMap<Long, Double>()
        for (order in selected) {
            val date = basisDate(order, query.basis) ?: continue
            val key = DateUtils.fromLocalDate(DateUtils.toLocalDate(date).bucketStart(step))
            counts[key] = (counts[key] ?: 0) + 1
            sums[key] = (sums[key] ?: 0.0) + order.total
        }
        val result = mutableListOf<Bucket>()
        var cursor = start.bucketStart(step)
        while (!cursor.isAfter(end)) {
            val key = DateUtils.fromLocalDate(cursor)
            result += Bucket(key, counts[key] ?: 0, round(sums[key] ?: 0.0))
            cursor = when (step) {
                ChartStep.DAY -> cursor.plusDays(1)
                ChartStep.WEEK -> cursor.plusWeeks(1)
                ChartStep.MONTH -> cursor.plusMonths(1)
            }
        }
        return result
    }

    /** Товары по убыванию суммы; при равных суммах — по алфавиту. */
    private fun productStats(orders: List<Order>): List<ProductStat> {
        val stats = linkedMapOf<String, ProductStat>()
        for (order in orders) {
            val counted = HashSet<String>()
            for (item in order.items) {
                val key = item.name.trim().lowercase()
                val previous = stats[key]
                stats[key] = if (previous == null) {
                    ProductStat(item.name.trim(), item.quantity, round(item.sum), 1)
                } else {
                    previous.copy(
                        quantity = previous.quantity + item.quantity,
                        sum = round(previous.sum + item.sum),
                        orderCount = previous.orderCount + if (key in counted) 0 else 1,
                    )
                }
                counted += key
            }
        }
        return stats.values.sortedWith(compareByDescending<ProductStat> { it.sum }.thenBy { it.name.lowercase() })
    }

    /** Заказчики по убыванию суммы; при равных суммах — по алфавиту. */
    private fun customerStats(orders: List<Order>): List<CustomerStat> {
        val accumulators = linkedMapOf<String, CustomerAccumulator>()
        for (order in orders) {
            val key = order.customerName.trim().lowercase()
            val accumulator = accumulators[key]
            if (accumulator == null) {
                accumulators[key] = CustomerAccumulator(
                    name = order.customerName.trim(),
                    contact = order.customerContact,
                    latestCreatedAt = order.createdAt,
                    count = 1,
                    sum = order.total,
                )
                continue
            }
            // Имя и контакт — из самого свежего заказа, чтобы показывать актуальное написание.
            if (order.createdAt >= accumulator.latestCreatedAt) {
                accumulator.latestCreatedAt = order.createdAt
                accumulator.name = order.customerName.trim()
                if (order.customerContact != null) accumulator.contact = order.customerContact
            } else if (accumulator.contact == null) {
                accumulator.contact = order.customerContact
            }
            accumulator.count++
            accumulator.sum += order.total
        }
        return accumulators.values
            .map { CustomerStat(it.name, it.contact, it.count, round(it.sum)) }
            .sortedWith(compareByDescending<CustomerStat> { it.sum }.thenBy { it.name.lowercase() })
    }

    private fun round(value: Double): Double = OrderValidator.roundAmount(value)

    private class CustomerAccumulator(
        var name: String,
        var contact: String?,
        var latestCreatedAt: Long,
        var count: Int,
        var sum: Double,
    )
}
