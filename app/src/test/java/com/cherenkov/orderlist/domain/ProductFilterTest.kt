package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductFilterTest {

    private val wardrobe = Product(id = 1, name = "Шкаф-купе", price = 15000.0)
    private val table = Product(id = 2, name = "Стол обеденный")
    private val desk = Product(id = 3, name = "Office desk", price = 500.0)

    private val products = listOf(wardrobe, table, desk)

    // --- Поиск ---

    @Test
    fun `пустой запрос не фильтрует`() {
        assertEquals(products, ProductFilter.filter(products, ""))
        assertEquals(products, ProductFilter.filter(products, "   "))
    }

    @Test
    fun `кириллица ищется без учёта регистра`() {
        assertTrue(ProductFilter.matches(wardrobe, "купе"))
        assertTrue(ProductFilter.matches(wardrobe, "КУПЕ"))
        assertTrue(ProductFilter.matches(wardrobe, "КуПе"))
    }

    @Test
    fun `ё и е при поиске не различаются`() {
        // На русской клавиатуре «ё» обычно набирают как «е».
        val beads = Product(id = 4, name = "Чётки", price = 300.0)
        assertTrue(ProductFilter.matches(beads, "четки"))
        assertTrue(ProductFilter.matches(beads, "ЧЁТКИ"))
    }

    @Test
    fun `латиница ищется без учёта регистра`() {
        assertTrue(ProductFilter.matches(desk, "DESK"))
        assertTrue(ProductFilter.matches(desk, "desk"))
    }

    @Test
    fun `поиск идёт только по названию`() {
        // Цена числом в поле не встречается: «15000» не должен находить товар с такой ценой.
        assertFalse(ProductFilter.matches(wardrobe, "15000"))
    }

    @Test
    fun `фильтр возвращает только подходящие товары`() {
        assertEquals(listOf(wardrobe), ProductFilter.filter(products, "КУПЕ"))
        assertEquals(listOf(desk), ProductFilter.filter(products, "office"))
        assertEquals(emptyList<Product>(), ProductFilter.filter(products, "диван"))
    }

    @Test
    fun `пробелы вокруг запроса обрезаются`() {
        assertEquals(listOf(wardrobe), ProductFilter.filter(products, "  Шкаф  "))
    }

    // --- Сортировка ---

    @Test
    fun `сортировка алфавитная без учёта регистра`() {
        // SQLite ORDER BY name расставил бы по кодам символов: «Ящик» раньше «шкаф-купе».
        val sorted = ProductFilter.sort(
            listOf(Product(name = "Ящик"), Product(name = "шкаф-купе"), Product(name = "Стол")),
        )
        assertEquals(listOf("Стол", "шкаф-купе", "Ящик"), sorted.map { it.name })
    }

    @Test
    fun `латиница в сортировке идёт перед кириллицей`() {
        val sorted = ProductFilter.sort(listOf(Product(name = "Ящик"), Product(name = "Antresol")))
        assertEquals(listOf("Antresol", "Ящик"), sorted.map { it.name })
    }

    @Test
    fun `сортировка устойчива при одинаковых названиях`() {
        val first = Product(id = 1, name = "Стол")
        val second = Product(id = 2, name = "стол")
        assertEquals(listOf(first, second), ProductFilter.sort(listOf(first, second)))
        assertEquals(listOf(second, first), ProductFilter.sort(listOf(second, first)))
    }
}
