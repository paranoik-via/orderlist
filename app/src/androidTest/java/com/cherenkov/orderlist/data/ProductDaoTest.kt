package com.cherenkov.orderlist.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cherenkov.orderlist.domain.Product
import com.cherenkov.orderlist.domain.ProductFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProductDaoTest {

    private lateinit var database: OrderDatabase
    private lateinit var repository: ProductRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            OrderDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = ProductRepository(database.productDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun сохранение_и_чтение_товара() = runTest {
        val id = repository.save(Product(name = "Шкаф-купе", price = 15000.5))
        assertTrue(id > 0)

        val loaded = repository.observeProducts().first().single()
        assertEquals(id, loaded.id)
        assertEquals("Шкаф-купе", loaded.name)
        assertEquals(15000.5, loaded.price!!, 0.0)
    }

    @Test
    fun кириллица_сохраняется_без_искажений() = runTest {
        val name = "Шкаф-купе «Венера» — ёлочка, д. 5"
        repository.save(Product(name = name))

        assertEquals(name, repository.observeProducts().first().single().name)
    }

    @Test
    fun цена_необязательна_и_сохраняется_как_null() = runTest {
        repository.save(Product(name = "Стол"))

        assertNull(repository.observeProducts().first().single().price)
    }

    @Test
    fun обновление_не_создаёт_новую_запись() = runTest {
        val id = repository.save(Product(name = "Стол", price = 5000.0))
        repository.save(repository.observeProducts().first().single().copy(price = 6000.0))

        val all = repository.observeProducts().first()
        assertEquals(1, all.size)
        assertEquals(id, all.single().id)
        assertEquals(6000.0, all.single().price!!, 0.0)
    }

    @Test
    fun удаление_убирает_товар() = runTest {
        val id = repository.save(Product(name = "Стол"))
        repository.delete(id)

        assertTrue(repository.observeProducts().first().isEmpty())
    }

    @Test
    fun отмена_удаления_возвращает_товар_с_прежним_id() = runTest {
        val id = repository.save(Product(name = "Стол", price = 5000.0))
        val deleted = repository.observeProducts().first().single()
        repository.delete(id)
        repository.restore(deleted)

        assertEquals(deleted, repository.observeProducts().first().single())
        assertEquals(id, repository.observeProducts().first().single().id)
    }

    @Test
    fun товары_отсортированы_по_алфавиту_без_учёта_регистра() = runTest {
        repository.save(Product(name = "Ящик"))
        repository.save(Product(name = "шкаф-купе"))
        repository.save(Product(name = "Стол"))
        repository.save(Product(name = "Antresol"))

        val names = repository.observeProducts().first().map { it.name }
        assertEquals(listOf("Antresol", "Стол", "шкаф-купе", "Ящик"), names)
    }

    @Test
    fun поиск_по_названию_работает_без_учёта_регистра() = runTest {
        repository.save(Product(name = "Шкаф-купе"))
        repository.save(Product(name = "Office desk"))

        val all = repository.observeProducts().first()
        assertEquals(1, ProductFilter.filter(all, "КУПЕ").size)
        assertEquals(1, ProductFilter.filter(all, "office").size)
        assertEquals(2, ProductFilter.filter(all, "").size)
    }
}
