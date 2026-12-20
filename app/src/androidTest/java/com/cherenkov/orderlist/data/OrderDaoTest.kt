package com.cherenkov.orderlist.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class OrderDaoTest {

    private lateinit var database: OrderDatabase
    private lateinit var repository: OrderRepository

    private fun order(
        date: LocalDate = LocalDate.of(2026, 10, 9),
        name: String = "Иванов Иван",
        phone: String = "+7 999 111-22-33",
        product: String = "Шкаф-купе",
        amount: Double? = 15000.0,
        note: String? = null,
        createdAt: Long = 1_760_000_000_000L,
    ) = Order(
        orderDate = DateUtils.fromLocalDate(date),
        customerName = name,
        customerPhone = phone,
        productInfo = product,
        amount = amount,
        note = note,
        createdAt = createdAt,
    )

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            OrderDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = OrderRepository(database.orderDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun сохранение_и_чтение_заказа() = runTest {
        val id = repository.save(order())
        assertTrue(id > 0)

        val loaded = repository.byId(id)
        assertNotNull(loaded)
        assertEquals("Иванов Иван", loaded!!.customerName)
        assertEquals("Шкаф-купе", loaded.productInfo)
        assertEquals(15000.0, loaded.amount!!, 0.0)
        assertEquals(DateUtils.fromLocalDate(LocalDate.of(2026, 10, 9)), loaded.orderDate)
    }

    @Test
    fun кириллица_сохраняется_без_искажений() = runTest {
        val value = "Пётр Ильич Чайковский — ул. Ёлочная, д. 5"
        val id = repository.save(order(name = value, note = value))
        val loaded = repository.byId(id)!!
        assertEquals(value, loaded.customerName)
        assertEquals(value, loaded.note)
    }

    @Test
    fun необязательные_поля_сохраняются_как_null() = runTest {
        val id = repository.save(order(amount = null, note = null))
        val loaded = repository.byId(id)!!
        assertNull(loaded.amount)
        assertNull(loaded.note)
    }

    @Test
    fun обновление_не_создаёт_новую_запись() = runTest {
        val id = repository.save(order())
        repository.save(repository.byId(id)!!.copy(customerName = "Петров Пётр"))

        val all = repository.observeOrders().first()
        assertEquals(1, all.size)
        assertEquals("Петров Пётр", all.single().customerName)
        assertEquals(id, all.single().id)
    }

    @Test
    fun заказы_отсортированы_новыми_сверху() = runTest {
        repository.save(order(date = LocalDate.of(2026, 10, 1), name = "Первый"))
        repository.save(order(date = LocalDate.of(2026, 10, 20), name = "Третий"))
        repository.save(order(date = LocalDate.of(2026, 10, 10), name = "Второй"))

        val names = repository.observeOrders().first().map { it.customerName }
        assertEquals(listOf("Третий", "Второй", "Первый"), names)
    }

    @Test
    fun заказы_с_одной_датой_сортируются_по_времени_создания() = runTest {
        val date = LocalDate.of(2026, 10, 9)
        repository.save(order(date = date, name = "Раньше", createdAt = 1_000L))
        repository.save(order(date = date, name = "Позже", createdAt = 2_000L))

        val names = repository.observeOrders().first().map { it.customerName }
        assertEquals(listOf("Позже", "Раньше"), names)
    }

    @Test
    fun удаление_убирает_заказ() = runTest {
        val id = repository.save(order())
        repository.delete(id)

        assertNull(repository.byId(id))
        assertTrue(repository.observeOrders().first().isEmpty())
    }

    @Test
    fun отмена_удаления_возвращает_заказ_с_прежним_id() = runTest {
        val id = repository.save(order())
        val deleted = repository.byId(id)!!
        repository.delete(id)
        repository.restore(deleted)

        val restored = repository.byId(id)
        assertNotNull(restored)
        assertEquals(deleted, restored)
    }

    @Test
    fun поиск_по_кириллице_работает_без_учёта_регистра() = runTest {
        repository.save(order(name = "Иванов Иван", product = "Шкаф-купе"))
        repository.save(order(name = "John Smith", product = "Office desk"))

        val all = repository.observeOrders().first()
        assertEquals(1, OrderFilter.filter(all, "ИВАНОВ").size)
        assertEquals(1, OrderFilter.filter(all, "шкаф").size)
        assertEquals(1, OrderFilter.filter(all, "SMITH").size)
        assertEquals(2, OrderFilter.filter(all, "").size)
    }
}
