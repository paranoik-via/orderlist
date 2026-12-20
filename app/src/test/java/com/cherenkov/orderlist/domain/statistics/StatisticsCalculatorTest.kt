package com.cherenkov.orderlist.domain.statistics

import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderItem
import com.cherenkov.orderlist.domain.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatisticsCalculatorTest {

    private fun utc(year: Int = 2026, month: Int, day: Int): Long =
        DateUtils.fromLocalDate(LocalDate.of(year, month, day))

    private fun item(name: String, quantity: Double = 1.0, price: Double) =
        OrderItem(name = name, quantity = quantity, price = price)

    private fun order(
        id: Long,
        ordered: Long,
        delivery: Long? = null,
        customer: String = "Иванов",
        contact: String? = null,
        status: OrderStatus = OrderStatus.NEW,
        items: List<OrderItem> = listOf(item("Шкаф-купе", price = 10_000.0)),
        createdAt: Long = ordered,
    ) = Order(
        id = id,
        orderDate = ordered,
        deliveryDate = delivery,
        customerName = customer,
        customerContact = contact,
        status = status,
        note = null,
        createdAt = createdAt,
        items = items,
    )

    private val december = StatisticsQuery(Period.Month(2026, 12), DateBasis.ORDER_DATE)

    private fun byDeliveryDate() = december.copy(basis = DateBasis.DELIVERY_DATE)

    // --- Итоги ---

    @Test
    fun `пустой список - нули, пустые разбивки и пустые колонки на каждый день месяца`() {
        val statistics = StatisticsCalculator.calculate(emptyList(), december)

        assertEquals(StatisticsTotals(0, 0.0, 0, 0), statistics.totals)
        assertEquals(0.0, statistics.averageCheck, 0.0)
        assertTrue(statistics.byProduct.isEmpty())
        assertTrue(statistics.byCustomer.isEmpty())
        assertEquals(31, statistics.buckets.size)
        assertTrue(statistics.buckets.all { it.orderCount == 0 && it.sum == 0.0 })
    }

    @Test
    fun `итоги за месяц по дате заказа - только заказы этого месяца`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 5)),
            order(
                2,
                ordered = utc(month = 12, day = 20),
                items = listOf(item("Полка", quantity = 2.0, price = 1_500.0), item("Стол", price = 5_000.0)),
            ),
            order(3, ordered = utc(month = 11, day = 20)),
            order(4, ordered = utc(2027, month = 1, day = 5)),
        )

        val statistics = StatisticsCalculator.calculate(orders, december)

        assertEquals(2, statistics.totals.orderCount)
        assertEquals(18_000.0, statistics.totals.sum, 0.0)
        assertEquals(9_000.0, statistics.averageCheck, 0.0)
        assertEquals(0, statistics.totals.cancelledCount)
        assertEquals(0, statistics.totals.undatedCount)
    }

    @Test
    fun `отменённые не входят в суммы, но считаются отдельно`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 5)),
            order(2, ordered = utc(month = 12, day = 6), status = OrderStatus.CANCELLED),
            order(3, ordered = utc(month = 12, day = 7), status = OrderStatus.CANCELLED),
        )

        val statistics = StatisticsCalculator.calculate(orders, december)

        assertEquals(1, statistics.totals.orderCount)
        assertEquals(10_000.0, statistics.totals.sum, 0.0)
        assertEquals(2, statistics.totals.cancelledCount)
        assertEquals(1, statistics.byCustomer.single().orderCount)
        assertEquals(1, statistics.byProduct.single().orderCount)
    }

    @Test
    fun `отменённые считаются по дате заказа при любом разборе`() {
        val orders = listOf(
            // Доставка в декабре, а заказ — в ноябре.
            order(1, ordered = utc(month = 11, day = 20), delivery = utc(month = 12, day = 8), status = OrderStatus.CANCELLED),
            order(2, ordered = utc(month = 12, day = 5), status = OrderStatus.CANCELLED),
        )

        val byOrderDate = StatisticsCalculator.calculate(orders, december)
        val byDelivery = StatisticsCalculator.calculate(orders, byDeliveryDate())

        assertEquals(1, byOrderDate.totals.cancelledCount)
        assertEquals(1, byDelivery.totals.cancelledCount)
        assertEquals(0, byDelivery.totals.orderCount)
    }

    @Test
    fun `средний чек - сумма на число заказов, округлённый до копеек`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1), items = listOf(item("Полка", price = 10_000.0))),
            order(2, ordered = utc(month = 12, day = 2), items = listOf(item("Стол", price = 10_000.0))),
            order(3, ordered = utc(month = 12, day = 3), items = listOf(item("Стул", price = 5_000.0))),
        )

        assertEquals(8_333.33, StatisticsCalculator.calculate(orders, december).averageCheck, 0.0)
    }

    @Test
    fun `сумма округляется до копеек`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1), items = List(3) { item("Полка", price = 0.1) }),
        )

        // 0,1 + 0,1 + 0,1 в double даёт 0,30000000000000004.
        assertEquals(0.3, StatisticsCalculator.calculate(orders, december).totals.sum, 0.0)
    }

    // --- По какой дате ---

    @Test
    fun `по дате доставки берётся дата доставки, а не дата заказа`() {
        val orders = listOf(
            order(1, ordered = utc(month = 11, day = 20), delivery = utc(month = 12, day = 10), customer = "Алексей"),
            order(2, ordered = utc(month = 12, day = 5), delivery = utc(2027, month = 1, day = 10), customer = "Борис"),
        )

        val byOrderDate = StatisticsCalculator.calculate(orders, december)
        val byDelivery = StatisticsCalculator.calculate(orders, byDeliveryDate())

        assertEquals(listOf("Борис"), byOrderDate.byCustomer.map { it.name })
        assertEquals(listOf("Алексей"), byDelivery.byCustomer.map { it.name })
    }

    @Test
    fun `по дате доставки заказы без даты не считаются, но их число показывается`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 5), delivery = utc(month = 12, day = 10)),
            order(2, ordered = utc(month = 12, day = 3)), // без даты доставки
            order(3, ordered = utc(month = 11, day = 1)), // без даты и вне периода
            order(4, ordered = utc(month = 12, day = 4), status = OrderStatus.CANCELLED), // отменённый без даты
        )

        val byOrderDate = StatisticsCalculator.calculate(orders, december)
        val byDelivery = StatisticsCalculator.calculate(orders, byDeliveryDate())

        assertEquals(2, byOrderDate.totals.orderCount)
        assertEquals(0, byOrderDate.totals.undatedCount)
        assertEquals(1, byDelivery.totals.orderCount)
        assertEquals(1, byDelivery.totals.undatedCount)
    }

    @Test
    fun `всё время даёт итоги без графика`() {
        // В статистике этот период не выбирается, но считать его нужно осмысленно.
        val orders = listOf(order(1, ordered = utc(2001, month = 3, day = 1)), order(2, ordered = utc(2050, month = 3, day = 1)))

        val statistics = StatisticsCalculator.calculate(orders, StatisticsQuery(Period.All, DateBasis.ORDER_DATE))

        assertEquals(2, statistics.totals.orderCount)
        assertTrue(statistics.buckets.isEmpty())
        assertEquals(2, statistics.byCustomer.single().orderCount)
        assertEquals(20_000.0, statistics.totals.sum, 0.0)
    }

    // --- Колонки графика ---

    @Test
    fun `месяц - по одной колонке на каждый день, включая пустые`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 5)),
            order(2, ordered = utc(month = 12, day = 20)),
            order(3, ordered = utc(month = 12, day = 5), items = listOf(item("Полка", price = 1_000.0))),
        )

        val buckets = StatisticsCalculator.calculate(orders, december).buckets

        assertEquals(31, buckets.size)
        assertEquals(utc(month = 12, day = 1), buckets.first().startUtc)
        assertEquals(utc(month = 12, day = 31), buckets.last().startUtc)
        buckets.single { it.startUtc == utc(month = 12, day = 5) }.let {
            assertEquals(2, it.orderCount)
            assertEquals(11_000.0, it.sum, 0.0)
        }
        buckets.single { it.startUtc == utc(month = 12, day = 20) }.let {
            assertEquals(1, it.orderCount)
            assertEquals(10_000.0, it.sum, 0.0)
        }
        assertEquals(29, buckets.count { it.orderCount == 0 })
    }

    @Test
    fun `в феврале двадцать восемь колонок`() {
        val statistics = StatisticsCalculator.calculate(
            emptyList(),
            StatisticsQuery(Period.Month(2027, 2), DateBasis.ORDER_DATE),
        )

        assertEquals(28, statistics.buckets.size)
    }

    @Test
    fun `квартал - колонки по неделям с понедельника`() {
        // 1 октября 2026 - четверг: первая колонка начинается 28 сентября и захватывает 1–4 октября.
        val orders = listOf(
            order(1, ordered = utc(month = 10, day = 1)),
            order(2, ordered = utc(month = 10, day = 5)),
            order(3, ordered = utc(month = 12, day = 31)),
        )

        val buckets = StatisticsCalculator.calculate(orders, StatisticsQuery(Period.Quarter(2026, 4), DateBasis.ORDER_DATE)).buckets

        assertEquals(14, buckets.size)
        assertEquals(utc(month = 9, day = 28), buckets[0].startUtc)
        assertEquals(utc(month = 10, day = 5), buckets[1].startUtc)
        assertEquals(utc(month = 12, day = 28), buckets.last().startUtc)
        assertEquals(1, buckets[0].orderCount)
        assertEquals(1, buckets[1].orderCount)
        assertEquals(1, buckets.last().orderCount)
        assertEquals(0, buckets[2].orderCount)
    }

    @Test
    fun `год - двенадцать колонок по месяцам`() {
        val orders = listOf(
            order(1, ordered = utc(month = 1, day = 15)),
            order(2, ordered = utc(month = 1, day = 20)),
            order(3, ordered = utc(month = 12, day = 1)),
        )

        val buckets = StatisticsCalculator.calculate(orders, StatisticsQuery(Period.Year(2026), DateBasis.ORDER_DATE)).buckets

        assertEquals(12, buckets.size)
        assertEquals(utc(month = 1, day = 1), buckets[0].startUtc)
        assertEquals(utc(month = 12, day = 1), buckets.last().startUtc)
        assertEquals(2, buckets[0].orderCount)
        assertEquals(1, buckets.last().orderCount)
    }

    @Test
    fun `произвольный диапазон - по дню на каждый день`() {
        val period = Period.Range(utc(month = 12, day = 1), utc(month = 12, day = 10))

        val buckets = StatisticsCalculator.calculate(listOf(order(1, ordered = utc(month = 12, day = 3))), StatisticsQuery(period, DateBasis.ORDER_DATE)).buckets

        assertEquals(10, buckets.size)
        assertEquals(0, buckets[1].orderCount)
        assertEquals(1, buckets[2].orderCount)
        assertEquals(0, buckets[3].orderCount)
    }

    @Test
    fun `при разборе по дате доставки колонки строятся по дате доставки`() {
        val orders = listOf(order(1, ordered = utc(month = 12, day = 1), delivery = utc(month = 12, day = 24)))

        val buckets = StatisticsCalculator.calculate(orders, byDeliveryDate()).buckets

        assertEquals(0, buckets[0].orderCount)
        assertEquals(1, buckets.single { it.startUtc == utc(month = 12, day = 24) }.orderCount)
    }

    // --- По товарам ---

    @Test
    fun `по товарам - количество, сумма и число заказов, одинаковые названия сливаются`() {
        val orders = listOf(
            order(
                1,
                ordered = utc(month = 12, day = 1),
                items = listOf(item("Шкаф-купе", quantity = 2.0, price = 10_000.0), item("Полка", price = 1_000.0)),
            ),
            order(2, ordered = utc(month = 12, day = 2), items = listOf(item("шкаф-купе", price = 10_000.0), item("Стол", price = 5_000.0))),
            order(3, ordered = utc(month = 11, day = 1), items = listOf(item("Диван", price = 30_000.0))), // вне периода
            order(4, ordered = utc(month = 12, day = 3), status = OrderStatus.CANCELLED, items = listOf(item("Кровать", price = 30_000.0))), // отменён
        )

        assertEquals(
            listOf(
                ProductStat("Шкаф-купе", 3.0, 30_000.0, 2),
                ProductStat("Стол", 1.0, 5_000.0, 1),
                ProductStat("Полка", 1.0, 1_000.0, 1),
            ),
            StatisticsCalculator.calculate(orders, december).byProduct,
        )
    }

    @Test
    fun `одинаковые позиции в одном заказе считаются одним заказом у товара`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1), items = listOf(item("Полка", price = 1_000.0), item(" Полка ", price = 1_500.0))),
        )

        assertEquals(listOf(ProductStat("Полка", 2.0, 2_500.0, 1)), StatisticsCalculator.calculate(orders, december).byProduct)
    }

    @Test
    fun `при равных суммах товары идут по алфавиту`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1), items = listOf(item("стол", price = 5_000.0), item("Диван", price = 5_000.0))),
        )

        assertEquals(listOf("Диван", "стол"), StatisticsCalculator.calculate(orders, december).byProduct.map { it.name })
    }

    // --- По заказчикам ---

    @Test
    fun `по заказчикам - число заказов и сумма, одно имя в разном регистре сливается`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1), customer = "Петрова", items = listOf(item("Стол", price = 12_000.0))),
            order(2, ordered = utc(month = 12, day = 2), customer = "Иванов", items = listOf(item("Стол", price = 10_000.0))),
            order(3, ordered = utc(month = 12, day = 3), customer = " ИВАНОВ ", items = listOf(item("Стол", price = 2_000.0))),
        )

        assertEquals(
            listOf(CustomerStat("ИВАНОВ", null, 2, 12_000.0), CustomerStat("Петрова", null, 1, 12_000.0)),
            StatisticsCalculator.calculate(orders, december).byCustomer,
        )
    }

    @Test
    fun `имя и контакт заказчика берутся из самого свежего заказа`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1), customer = "Иванов", contact = "+7 111", createdAt = 1L),
            order(2, ordered = utc(month = 12, day = 2), customer = "иванов", contact = null, createdAt = 2L),
            order(3, ordered = utc(month = 12, day = 3), customer = "ИВАНОВ", contact = null, createdAt = 3L),
        )

        val statistic = StatisticsCalculator.calculate(orders, december).byCustomer.single()

        assertEquals("ИВАНОВ", statistic.name)
        // В свежих заказах контакта не было — остаётся тот, что был раньше.
        assertEquals("+7 111", statistic.contact)
        assertEquals(3, statistic.orderCount)
        assertEquals(30_000.0, statistic.sum, 0.0)
    }

    @Test
    fun `контакт из более свежего заказа заменяет прежний`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1), customer = "Иванов", contact = "+7 111", createdAt = 1L),
            order(2, ordered = utc(month = 12, day = 2), customer = "Иванов", contact = "+7 222", createdAt = 2L),
        )

        assertEquals("+7 222", StatisticsCalculator.calculate(orders, december).byCustomer.single().contact)
    }

    @Test
    fun `контакт подставляется из более раннего заказа, если встреченном первым его не было`() {
        // Порядок заказов в списке не обязан совпадать с порядком создания.
        val orders = listOf(
            order(2, ordered = utc(month = 12, day = 2), customer = "Иванов", contact = null, createdAt = 2L),
            order(1, ordered = utc(month = 12, day = 1), customer = "Иванов", contact = "+7 111", createdAt = 1L),
        )

        assertEquals("+7 111", StatisticsCalculator.calculate(orders, december).byCustomer.single().contact)
    }

    // --- К доставке ---

    @Test
    fun `к доставке - активные заказы по датам доставки по возрастанию`() {
        val orders = listOf(
            order(
                1,
                ordered = utc(month = 12, day = 1),
                delivery = utc(month = 12, day = 24),
                customer = "Петрова",
                status = OrderStatus.ASSEMBLED,
                items = listOf(item("Шкаф-купе", price = 10_000.0), item("Полка", price = 1_000.0)),
            ),
            order(2, ordered = utc(month = 12, day = 2), delivery = utc(month = 12, day = 10), customer = "Сидоров", status = OrderStatus.AWAITING_DELIVERY),
            order(
                3,
                ordered = utc(month = 12, day = 3),
                delivery = utc(month = 12, day = 24),
                customer = "Иванов",
                items = listOf(item("Шкаф-купе", quantity = 2.0, price = 10_000.0)),
            ),
        )

        val plan = StatisticsCalculator.deliveryPlan(orders)

        assertNull(plan.undated)
        assertEquals(listOf(utc(month = 12, day = 10), utc(month = 12, day = 24)), plan.days.map { it.dateUtc })
        plan.days[0].let { day ->
            assertEquals(1, day.orderCount)
            // «Ожидает доставку» — уже собран.
            assertEquals(1, day.assembledCount)
            assertEquals(0, day.notAssembledCount)
        }
        plan.days[1].let { day ->
            assertEquals(2, day.orderCount)
            assertEquals(1, day.assembledCount)
            assertEquals(1, day.notAssembledCount)
            assertEquals(31_000.0, day.sum, 0.0)
            assertEquals(
                listOf(ProductStat("Шкаф-купе", 3.0, 30_000.0, 2), ProductStat("Полка", 1.0, 1_000.0, 1)),
                day.items,
            )
            assertEquals(listOf("Иванов", "Петрова"), day.entries.map { it.customerName })
        }
    }

    @Test
    fun `в плане доставки видно, кто и что заказал`() {
        val orders = listOf(
            order(
                1,
                ordered = utc(month = 12, day = 1),
                delivery = utc(month = 12, day = 24),
                customer = "Иванов",
                contact = "+7 111",
                items = listOf(item("Шкаф-купе", quantity = 2.5, price = 10_000.0)),
            ),
        )

        val entry = StatisticsCalculator.deliveryPlan(orders).days.single().entries.single()

        assertEquals(DeliveryEntry(1, "Иванов", "+7 111", orders[0].items), entry)
    }

    @Test
    fun `заказы без даты доставки идут отдельной группой`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1)),
            order(2, ordered = utc(month = 12, day = 2), delivery = utc(month = 12, day = 24)),
            order(3, ordered = utc(month = 12, day = 3)),
        )

        val plan = StatisticsCalculator.deliveryPlan(orders)

        assertEquals(1, plan.days.size)
        val undated = requireNotNull(plan.undated)
        assertNull(undated.dateUtc)
        assertEquals(2, undated.orderCount)
        assertEquals(0, undated.assembledCount)
        assertEquals(20_000.0, undated.sum, 0.0)
    }

    @Test
    fun `доставленные и отменённые в план доставки не попадают`() {
        val orders = listOf(
            order(1, ordered = utc(month = 12, day = 1), delivery = utc(month = 12, day = 24), status = OrderStatus.DELIVERED),
            order(2, ordered = utc(month = 12, day = 2), status = OrderStatus.CANCELLED),
        )

        val plan = StatisticsCalculator.deliveryPlan(orders)

        assertTrue(plan.days.isEmpty())
        assertNull(plan.undated)
    }
}
